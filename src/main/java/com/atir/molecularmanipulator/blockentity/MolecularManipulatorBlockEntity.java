package com.atir.molecularmanipulator.blockentity;

import net.minecraft.nbt.LongTag;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import com.atir.molecularmanipulator.util.TagIo;
import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.util.AECableType;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.crafting.CraftingEvent;
import appeng.helpers.patternprovider.PatternContainer;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.me.helpers.MachineSource;
import appeng.menu.ISubMenu;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuHostLocator;
import com.atir.molecularmanipulator.crafting.MolecularBatchCancellationData;
import com.atir.molecularmanipulator.crafting.MolecularBatchDispatchContext;
import com.atir.molecularmanipulator.crafting.MolecularReusableBatchPlan;
import com.atir.molecularmanipulator.diagnostics.RateLimitedLog;
import com.atir.molecularmanipulator.starcomputation.StarComputationNetwork;
import com.atir.molecularmanipulator.integration.ae2.AEKeyTransferScheduler;
import com.atir.molecularmanipulator.integration.ae2.MolecularBatchCraftingProvider.ReusableValidation;
import com.atir.molecularmanipulator.integration.ae2.SequenceWirelessHost;
import com.atir.molecularmanipulator.integration.ae2.SequenceWirelessLink;
import com.atir.molecularmanipulator.integration.ae2.SegmentedPatternContainerHost;
import com.atir.molecularmanipulator.integration.ae2.SegmentedPatternContainers;
import com.atir.molecularmanipulator.menu.BuildingMenu;
import com.atir.molecularmanipulator.menu.MolecularManipulatorMenu;
import com.atir.molecularmanipulator.registry.ModContent;
import com.atir.molecularmanipulator.recipelock.RecipeLocks;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.UUID;

public final class MolecularManipulatorBlockEntity extends PatternProviderBlockEntity
        implements SegmentedPatternContainerHost, SequenceWirelessHost {
    public static final int PATTERN_SLOTS = 360;
    public static final int PATTERNS_PER_PAGE = 36;
    public static final long VIRTUAL_PARALLEL_LIMIT = Long.MAX_VALUE;
    private static final int MAX_BUFFERED_TYPES = 256;
    private static final String OUTPUT_BUFFER_TAG = "output_buffer";
    private static final String OUTPUT_READY_TICK_TAG = "output_ready_tick";
    private static final String ACTIVE_REUSABLE_BATCH_TAG =
            "active_reusable_batch";

    private final SequenceWirelessLink wirelessLink = new SequenceWirelessLink(this, () -> 8.0);
    private final MachineSource actionSource = new MachineSource(this);
    private final SegmentedPatternContainers terminalPatternContainers =
            new SegmentedPatternContainers(this);
    private final MolecularCraftingBatcher craftingBatcher = new MolecularCraftingBatcher();
    private final MolecularAssemblerTickBudget assemblerBudget = new MolecularAssemblerTickBudget();
    private final Object2LongOpenHashMap<AEKey> bufferedOutputs = new Object2LongOpenHashMap<>();
    private final AEKeyTransferScheduler outputTransferScheduler = new AEKeyTransferScheduler();
    private final ReferenceOpenHashSet<IPatternDetails> craftingEventsThisTick = new ReferenceOpenHashSet<>();
    private boolean assembling;
    private long craftingEventTick = Long.MIN_VALUE;
    private long bufferDirtyTick = Long.MIN_VALUE;
    private long outputReadyTick = Long.MIN_VALUE;
    private MolecularReusableBatchJob activeReusableBatch;
    private CompoundTag quarantinedReusableBatchTag;

    public MolecularManipulatorBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModContent.MOLECULAR_MANIPULATOR_BLOCK_ENTITY.get(), pos, blockState);
        getMainNode().setIdlePowerUsage(8.0);
    }

    @Override public SequenceWirelessLink getWirelessLink() { return wirelessLink; }
    @Override public void refreshRemoteConnection() {
        wirelessLink.update(MolecularCenterBlockEntity.QuantumLinkState.CONNECTED);
    }
    @Override public void onReady() { super.onReady(); refreshRemoteConnection(); }
    @Override public void onChunkUnloaded() { wirelessLink.disconnect(); super.onChunkUnloaded(); }
    @Override public void setRemoved() { wirelessLink.disconnect(); super.setRemoved(); }

    @Override
    protected PatternProviderLogic createLogic() {
        return new MolecularManipulatorLogic(getMainNode(), this);
    }

    public int getPatternRevision() {
        return ((MolecularManipulatorLogic) getLogic()).getPatternRevision();
    }

    @Override
    public List<PatternContainer> molecularmanipulator$getTerminalPatternContainers() {
        return terminalPatternContainers.getContainers();
    }

    boolean hasActiveReusableBatch() {
        return activeReusableBatch != null
                || quarantinedReusableBatchTag != null;
    }

    public boolean hasRemovalRecovery() {
        return wirelessLink.isBound() || hasActiveReusableBatch() || !bufferedOutputs.isEmpty()
                || RetainedBlockContents.hasPatternContents(this);
    }

    @Override
    public void addAdditionalDrops(Level level, BlockPos pos,
            List<ItemStack> drops) {
        if (hasRemovalRecovery()) {
            drops.add(createRemovalRecovery(level.registryAccess()));
        }
    }

    @Override
    public void clearContent() {
        wirelessLink.clear();
        super.clearContent();
        bufferedOutputs.clear();
        activeReusableBatch = null;
        quarantinedReusableBatchTag = null;
        outputReadyTick = Long.MIN_VALUE;
    }

    private ItemStack createRemovalRecovery(
            HolderLookup.Provider registries) {
        var payload = new CompoundTag();
        wirelessLink.save(payload);
        payload.merge(MachineData.write(registries, getLogic()::writeToNBT));
        var outputList = new ListTag();
        for (var entry : bufferedOutputs.object2LongEntrySet()) {
            if (entry.getKey() != null && entry.getLongValue() > 0) {
                outputList.add(TagIo.writeStack(registries,
                        new GenericStack(entry.getKey(),
                                entry.getLongValue())));
            }
        }
        payload.put(OUTPUT_BUFFER_TAG, outputList);
        writeReusableBatchRecovery(payload, registries);
        return RetainedBlockContents.createDrop(this, payload);
    }

    private void writeReusableBatchRecovery(CompoundTag tag,
            HolderLookup.Provider registries) {
        if (activeReusableBatch != null) {
            tag.put(ACTIVE_REUSABLE_BATCH_TAG,
                    activeReusableBatch.writeToTag(registries));
        } else if (quarantinedReusableBatchTag != null) {
            tag.put(ACTIVE_REUSABLE_BATCH_TAG,
                    quarantinedReusableBatchTag.copy());
        }
    }

    long getRemainingAssemblerBudget() {
        var level = getLevel();
        return level == null || getMainNode().getGrid() == null ? 0
                : assemblerBudget.remaining(level.getGameTime(),
                        StarComputationNetwork.forGrid(getMainNode().getGrid()).assemblerParallel());
    }

    long getBatchLimit(IPatternDetails patternDetails, KeyCounter unitOutputs) {
        if (!canAcceptPattern(getLevel()) || !(patternDetails instanceof IMolecularAssemblerSupportedPattern)
                || !RecipeLocks.allowedPattern(this, patternDetails)) {
            return 0;
        }
        return MolecularCraftingBatcher.outputCapacity(getRemainingAssemblerBudget(), MAX_BUFFERED_TYPES,
                unitOutputs, bufferedOutputs, null);
    }

    ReusableValidation validateReusableBatch(IPatternDetails pattern, MolecularReusableBatchPlan plan, UUID jobId) {
        return canAcceptPattern(getLevel()) && plan.craftCount() <= getRemainingAssemblerBudget()
                ? craftingBatcher.validateReusable(this, pattern, plan, jobId) : ReusableValidation.PENDING;
    }

    private boolean canAcceptPattern(Level level) {
        return !assembling && !hasActiveReusableBatch() && level != null && !level.isClientSide()
                && getMainNode().getGrid() != null && getLogic().getReturnInv().isEmpty();
    }

    private boolean consumeAssemblerBudget(long crafts) {
        var level = getLevel();
        return level != null && getMainNode().getGrid() != null
                && assemblerBudget.tryConsume(level.getGameTime(),
                        StarComputationNetwork.forGrid(getMainNode().getGrid()).assemblerParallel(), crafts);
    }

    boolean acceptPattern(IPatternDetails patternDetails, KeyCounter[] inputs) {
        var level = getLevel();
        if (!canAcceptPattern(level) || !(patternDetails instanceof IMolecularAssemblerSupportedPattern pattern)) {
            return false;
        }

        assembling = true;
        try {
            var batchContext = MolecularBatchDispatchContext.current(
                    patternDetails, inputs);
            if (batchContext != null
                    && batchContext.reusablePlan() != null) {
                return acceptReusablePattern(patternDetails, pattern, inputs,
                        batchContext);
            }
            long remainingBudget = getRemainingAssemblerBudget();
            if (remainingBudget <= 0) {
                return false;
            }
            if (!craftingBatcher.prepareDispatch(this, patternDetails, inputs, remainingBudget, batchContext)) {
                return false;
            }
            var outputAmounts = craftingBatcher.getOutputAmounts();
            if (!canQueueOutputs(outputAmounts)
                    || !consumeAssemblerBudget(craftingBatcher.getCraftCount())) {
                return false;
            }

            for (var entry : outputAmounts.object2LongEntrySet()) {
                bufferedOutputs.put(entry.getKey(),
                        bufferedOutputs.getLong(entry.getKey()) + entry.getLongValue());
            }
            // The output buffer now owns the complete batch. No post-commit
            // hook may escape and make AE2 schedule the same work again.
            try {
                craftingBatcher.consumeInputs(inputs);
            } catch (RuntimeException exception) {
                logPostCommitFailure("input holder clear", exception);
            }
            try {
                fireCraftingEventOncePerTick(level, patternDetails, pattern);
            } catch (RuntimeException exception) {
                logPostCommitFailure("crafting event", exception);
            }
            scheduleOutputFlush(level.getGameTime());
            try {
                markOutputBufferChanged(level.getGameTime());
            } catch (RuntimeException exception) {
                logPostCommitFailure("dirty-state update", exception);
            }
            return true;
        } finally {
            assembling = false;
        }
    }

    private boolean acceptReusablePattern(IPatternDetails patternDetails,
            IMolecularAssemblerSupportedPattern pattern, KeyCounter[] inputs,
            MolecularBatchDispatchContext.Context context) {
        var level = getLevel();
        if (level == null || activeReusableBatch != null
                || context.craftCount() > getRemainingAssemblerBudget()) {
            return false;
        }

        var job = craftingBatcher.prepareReusable(this, patternDetails, inputs,
                context.craftingId(), context.reusablePlan());
        if (job == null
                || !canQueueOutputs(job.projectedPrimaryOutputs(),
                        job.projectedFinalRemainders())
                || !canQueueOutputs(job.cancellationRefunds())) {
            return false;
        }

        // Commit point: once the holders are cleared, this persisted job owns
        // every extracted input until completion or cancellation refund.
        activeReusableBatch = job;
        try {
            craftingBatcher.consumeInputs(inputs);
        } catch (RuntimeException exception) {
            logPostCommitFailure("reusable input holder clear", exception);
        }
        try {
            saveChanges();
        } catch (RuntimeException exception) {
            logPostCommitFailure("reusable dirty-state update", exception);
        }
        try {
            fireCraftingEventOncePerTick(level, patternDetails, pattern);
        } catch (RuntimeException exception) {
            logPostCommitFailure("reusable crafting event", exception);
        }
        return true;
    }

    private void logPostCommitFailure(String stage,
            RuntimeException exception) {
        RateLimitedLog.warn(
                "Molecular manipulator {} failed after batch ownership committed at {}",
                stage, getBlockPos(), exception);
    }

    private void fireCraftingEventOncePerTick(Level level, IPatternDetails patternDetails,
            IMolecularAssemblerSupportedPattern pattern) {
        long gameTime = level.getGameTime();
        if (craftingEventTick != gameTime) {
            craftingEventTick = gameTime;
            craftingEventsThisTick.clear();
        }
        if (craftingEventsThisTick.add(patternDetails)) {
            CraftingEvent.fireAutoCraftingEvent(level, pattern, craftingBatcher.getCraftedOutput().copy(),
                    craftingBatcher.getCraftingGrid());
        }
    }

    @SafeVarargs
    private final boolean canQueueOutputs(
            Object2LongOpenHashMap<AEKey>... outputGroups) {
        int outputTypes = bufferedOutputs.size();
        var totals = new Object2LongOpenHashMap<AEKey>();
        totals.putAll(bufferedOutputs);
        try {
            for (var outputAmounts : outputGroups) {
                for (var entry : outputAmounts.object2LongEntrySet()) {
                    if (!totals.containsKey(entry.getKey())) {
                        outputTypes++;
                        if (outputTypes > MAX_BUFFERED_TYPES) {
                            return false;
                        }
                    }
                    totals.put(entry.getKey(), Math.addExact(
                            totals.getLong(entry.getKey()),
                            entry.getLongValue()));
                }
            }
        } catch (ArithmeticException exception) {
            return false;
        }
        return true;
    }

    private void markOutputBufferChanged(long gameTime) {
        if (bufferDirtyTick != gameTime) {
            bufferDirtyTick = gameTime;
            saveChanges();
        }
    }

    @Override
    public void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        var registries = level == null ? net.minecraft.core.RegistryAccess.EMPTY : level.registryAccess();
        var tag = new CompoundTag();
        wirelessLink.save(tag);
        var outputList = new ListTag();
        for (var entry : bufferedOutputs.object2LongEntrySet()) {
            if (entry.getKey() != null && entry.getLongValue() > 0) {
                outputList.add(TagIo.writeStack(registries,
                        new GenericStack(entry.getKey(), entry.getLongValue())));
            }
        }
        tag.put(OUTPUT_BUFFER_TAG, outputList);
        tag.putLong(OUTPUT_READY_TICK_TAG, outputReadyTick);
        if (activeReusableBatch != null) {
            tag.put(ACTIVE_REUSABLE_BATCH_TAG,
                    activeReusableBatch.writeToTag(registries));
        } else if (quarantinedReusableBatchTag != null) {
            tag.put(ACTIVE_REUSABLE_BATCH_TAG,
                    quarantinedReusableBatchTag.copy());
        }
        output.store(tag);
    }

    @Override
    public void loadTag(ValueInput input) {
        var registries = input.lookup();
        var tag = MachineData.read(input);
        tag = RetainedBlockContents.unpack(tag);
        wirelessLink.load(tag);
        super.loadTag(TagIo.input(registries, tag));
        bufferedOutputs.clear();
        var outputList = tag.getListOrEmpty(OUTPUT_BUFFER_TAG);
        for (var entryTag : outputList) {
            var stack = GenericStack.readTag(TagIo.input(registries, (CompoundTag) entryTag));
            if (stack != null && stack.amount() > 0) {
                bufferedOutputs.addTo(stack.what(), stack.amount());
            }
        }
        outputReadyTick = tag.get(OUTPUT_READY_TICK_TAG) instanceof LongTag
                ? tag.getLongOr(OUTPUT_READY_TICK_TAG, 0L)
                : Long.MIN_VALUE;
        activeReusableBatch = null;
        quarantinedReusableBatchTag = null;
        if (tag.get(ACTIVE_REUSABLE_BATCH_TAG) instanceof CompoundTag) {
            var jobTag = tag.getCompoundOrEmpty(ACTIVE_REUSABLE_BATCH_TAG);
            activeReusableBatch = MolecularReusableBatchJob.readFromTag(
                    jobTag, registries);
            if (activeReusableBatch == null) {
                quarantinedReusableBatchTag = jobTag.copy();
                com.atir.molecularmanipulator.diagnostics.RateLimitedLog.error(
                        "Invalid molecular-manipulator reusable batch at {}; preserving its NBT and locking the machine",
                        getBlockPos());
            }
        }
    }

    public void serverTick() {
        var level = getLevel();
        if (level == null || level.isClientSide()) {
            return;
        }
        if (level.getGameTime() % 20 == 0) refreshRemoteConnection();
        processReusableBatch(level);
        flushBufferedOutputs(level);
    }

    private void processReusableBatch(Level level) {
        var job = activeReusableBatch;
        if (job == null || assembling) {
            return;
        }

        if (MolecularBatchCancellationData.isCanceled(
                level, job.craftingId())) {
            var refunds = job.cancellationRefunds();
            if (!canQueueOutputs(refunds)) {
                return;
            }
            addOutputs(bufferedOutputs, refunds);
            activeReusableBatch = null;
            scheduleOutputFlush(level.getGameTime());
            saveChanges();
            return;
        }

        if (!getMainNode().isActive()) {
            return;
        }

        // Persisted jobs may predate the current engine level. Retain every
        // input while advancing only this tick's remaining recipe allowance.
        long step = job.nextStep(getRemainingAssemblerBudget());
        if (step <= 0) {
            return;
        }
        var primary = job.primaryOutputsFor(step);
        boolean completes =
                step == job.totalCrafts() - job.completedCrafts();
        var remainders = completes
                ? job.projectedFinalRemainders()
                : new Object2LongOpenHashMap<AEKey>();
        if (!canQueueOutputs(primary, remainders)
                || !consumeAssemblerBudget(step)) {
            return;
        }

        job.advance(step);
        addOutputs(bufferedOutputs, primary);
        if (job.isComplete()) {
            addOutputs(bufferedOutputs, job.completedRemainders());
            activeReusableBatch = null;
        }
        scheduleOutputFlush(level.getGameTime());
        saveChanges();
    }

    private void scheduleOutputFlush(long gameTime) {
        outputReadyTick = MolecularOutputScheduling.scheduleNextTick(
                outputReadyTick, gameTime);
    }

    void flushOutputsAfterCpuAccounting() {
        var level = getLevel();
        if (level != null && !level.isClientSide()) {
            flushBufferedOutputs(level, true);
        }
    }

    private static void addOutputs(
            Object2LongOpenHashMap<AEKey> destination,
            Object2LongOpenHashMap<AEKey> outputs) {
        for (var entry : outputs.object2LongEntrySet()) {
            destination.put(entry.getKey(), Math.addExact(
                    destination.getLong(entry.getKey()),
                    entry.getLongValue()));
        }
    }

    private void flushBufferedOutputs(Level level) {
        flushBufferedOutputs(level, false);
    }

    private void flushBufferedOutputs(Level level,
            boolean cpuAccountingComplete) {
        if (assembling || bufferedOutputs.isEmpty()
                || !cpuAccountingComplete
                        && level.getGameTime() < outputReadyTick) {
            return;
        }
        var grid = getMainNode().getGrid();
        if (grid == null) {
            return;
        }

        assembling = true;
        try {
            var storage = grid.getStorageService().getInventory();
            var result = outputTransferScheduler.flush(bufferedOutputs,
                    AEKeyTransferScheduler.defaultBudget(),
                    (key, amount) -> storage.insert(key, amount, Actionable.MODULATE, actionSource));
            outputReadyTick = bufferedOutputs.isEmpty()
                    ? Long.MIN_VALUE
                    : level.getGameTime() + (result.transferred() > 0 ? 1 : 5);
            if (result.changed()) {
                saveChanges();
            }
        } finally {
            assembling = false;
        }
    }

    public static <T extends MolecularManipulatorBlockEntity> BlockEntityTicker<T> ticker() {
        return (level, pos, state, blockEntity) -> blockEntity.serverTick();
    }

    @Override
    public AECableType getCableConnectionType(Direction direction) {
        return AECableType.SMART;
    }

    @Override
    public void openMenu(Player player, MenuHostLocator locator) {
        if (BuildingMenu.isAlreadyOpen(player, MolecularManipulatorMenu.TYPE, this, locator)) return;
        MenuOpener.open(MolecularManipulatorMenu.TYPE, player, locator);
    }

    @Override
    public void returnToMainMenu(Player player, ISubMenu subMenu) {
        MenuOpener.returnTo(MolecularManipulatorMenu.TYPE, player, subMenu.getLocator());
    }

    @Override
    public AEItemKey getTerminalIcon() {
        return AEItemKey.of(ModContent.MOLECULAR_MANIPULATOR_ITEM.get());
    }

    boolean schedulePatternRebuild(Runnable rebuild) {
        Level level = getLevel();
        if (level != null && !level.isClientSide() && level.getServer() != null) {
            level.getServer().execute(rebuild);
            return true;
        }
        return false;
    }
}
