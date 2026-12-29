package com.atir.molecularmanipulator.blockentity;

import net.minecraft.nbt.LongTag;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import com.atir.molecularmanipulator.util.TagIo;
import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.IGridNode;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import appeng.crafting.CraftingEvent;
import appeng.me.helpers.MachineSource;
import com.atir.molecularmanipulator.crafting.MolecularBatchCancellationData;
import com.atir.molecularmanipulator.crafting.MolecularBatchDispatchContext;
import com.atir.molecularmanipulator.crafting.MolecularReusableBatchPlan;
import com.atir.molecularmanipulator.diagnostics.RateLimitedLog;
import com.atir.molecularmanipulator.starcomputation.StarComputationNetwork;
import com.atir.molecularmanipulator.integration.ae2.AEKeyTransferScheduler;
import com.atir.molecularmanipulator.integration.ae2.MolecularBatchCraftingProvider.ReusableValidation;
import com.atir.molecularmanipulator.integration.extendedae.MolecularMatrixCluster;
import com.atir.molecularmanipulator.registry.ModContent;
import com.atir.molecularmanipulator.recipelock.RecipeLocks;
import com.glodblock.github.extendedae.common.me.matrix.ClusterAssemblerMatrix;
import com.glodblock.github.extendedae.common.tileentities.matrix.TileAssemblerMatrixFunction;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.UUID;

public final class AssemblerMatrixMolecularCoreBlockEntity extends TileAssemblerMatrixFunction implements IGridTickable {
    public static final long VIRTUAL_PARALLEL_LIMIT = Long.MAX_VALUE;
    private static final int MAX_BUFFERED_TYPES = 256;
    private static final String OUTPUT_BUFFER_TAG = "output_buffer";
    private static final String OUTPUT_READY_TICK_TAG = "output_ready_tick";
    private static final String ACTIVE_REUSABLE_BATCH_TAG =
            "active_reusable_batch";

    private final MachineSource actionSource = new MachineSource(this);
    private final MolecularCraftingBatcher craftingBatcher = new MolecularCraftingBatcher();
    private final MolecularAssemblerTickBudget assemblerBudget = new MolecularAssemblerTickBudget();
    private final Object2LongOpenHashMap<AEKey> bufferedOutputs = new Object2LongOpenHashMap<>();
    private final AEKeyTransferScheduler outputTransferScheduler = new AEKeyTransferScheduler();
    private final ReferenceOpenHashSet<IPatternDetails> craftingEventsThisTick = new ReferenceOpenHashSet<>();
    private boolean assembling;
    private boolean availableThisTick;
    private long availabilityTick = Long.MIN_VALUE;
    private long craftingEventTick = Long.MIN_VALUE;
    private long bufferDirtyTick = Long.MIN_VALUE;
    private long outputReadyTick = Long.MIN_VALUE;
    private MolecularReusableBatchJob activeReusableBatch;
    private CompoundTag quarantinedReusableBatchTag;

    public AssemblerMatrixMolecularCoreBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModContent.ASSEMBLER_MATRIX_MOLECULAR_CORE_BLOCK_ENTITY.get(), pos, blockState);
        getMainNode().setIdlePowerUsage(16.0);
        getMainNode().addService(IGridTickable.class, this);
    }

    @Override
    public void add(ClusterAssemblerMatrix cluster) {
        ((MolecularMatrixCluster) cluster).molecularmanipulator$registerCore(this);
    }

    public boolean canAcceptCrafting() {
        return getAcceptingCraftBudget() > 0;
    }

    private long getAcceptingCraftBudget() {
        if (assembling || activeReusableBatch != null
                || quarantinedReusableBatchTag != null) {
            return 0;
        }
        var level = getLevel();
        if (level == null || level.isClientSide()) {
            return 0;
        }
        long currentTick = level.getGameTime();
        if (availabilityTick != currentTick) {
            availabilityTick = currentTick;
            availableThisTick = isFormed() && getMainNode().isActive();
        }
        return availableThisTick ? getRemainingAssemblerBudget() : 0;
    }

    public long getRemainingAssemblerBudget() {
        var level = getLevel();
        return level == null || getMainNode().getGrid() == null ? 0
                : assemblerBudget.remaining(level.getGameTime(),
                        StarComputationNetwork.forGrid(getMainNode().getGrid()).assemblerParallel());
    }

    public long getBatchLimit(IPatternDetails patternDetails, KeyCounter unitOutputs) {
        long crafts = getAcceptingCraftBudget();
        if (crafts <= 0 || !(patternDetails instanceof IMolecularAssemblerSupportedPattern)
                || !RecipeLocks.allowedPattern(this, patternDetails)) {
            return 0;
        }
        return MolecularCraftingBatcher.outputCapacity(crafts, MAX_BUFFERED_TYPES,
                unitOutputs, bufferedOutputs, null);
    }

    public ReusableValidation validateReusableBatch(IPatternDetails pattern, MolecularReusableBatchPlan plan, UUID jobId) {
        return isFormed() && getMainNode().isActive() && plan.craftCount() <= getAcceptingCraftBudget()
                ? craftingBatcher.validateReusable(this, pattern, plan, jobId) : ReusableValidation.PENDING;
    }

    private boolean consumeAssemblerBudget(long crafts) {
        var level = getLevel();
        return level != null && getMainNode().getGrid() != null
                && assemblerBudget.tryConsume(level.getGameTime(),
                        StarComputationNetwork.forGrid(getMainNode().getGrid()).assemblerParallel(), crafts);
    }

    public boolean hasRemovalRecovery() {
        return activeReusableBatch != null
                || quarantinedReusableBatchTag != null
                || !bufferedOutputs.isEmpty();
    }

    @Override
    public void addAdditionalDrops(Level level, BlockPos pos,
            List<ItemStack> drops) {
        super.addAdditionalDrops(level, pos, drops);
        if (hasRemovalRecovery()) {
            drops.add(createRemovalRecovery(level.registryAccess()));
        }
    }

    @Override
    public void clearContent() {
        super.clearContent();
        bufferedOutputs.clear();
        activeReusableBatch = null;
        quarantinedReusableBatchTag = null;
        outputReadyTick = Long.MIN_VALUE;
    }

    private ItemStack createRemovalRecovery(
            HolderLookup.Provider registries) {
        var payload = new CompoundTag();
        var outputList = new ListTag();
        for (var entry : bufferedOutputs.object2LongEntrySet()) {
            if (entry.getKey() != null && entry.getLongValue() > 0) {
                outputList.add(TagIo.writeStack(registries,
                        new GenericStack(entry.getKey(),
                                entry.getLongValue())));
            }
        }
        payload.put(OUTPUT_BUFFER_TAG, outputList);
        if (activeReusableBatch != null) {
            payload.put(ACTIVE_REUSABLE_BATCH_TAG,
                    activeReusableBatch.writeToTag(registries));
        } else if (quarantinedReusableBatchTag != null) {
            payload.put(ACTIVE_REUSABLE_BATCH_TAG,
                    quarantinedReusableBatchTag.copy());
        }
        return RetainedBlockContents.createDrop(this, payload);
    }

    public boolean acceptCrafting(IPatternDetails patternDetails, KeyCounter[] inputs) {
        if (!canAcceptCrafting() || !(patternDetails instanceof IMolecularAssemblerSupportedPattern pattern)) {
            return false;
        }

        var level = getLevel();
        var grid = getMainNode().getGrid();
        if (level == null || grid == null) {
            return false;
        }

        assembling = true;
        try {
            var batchContext = MolecularBatchDispatchContext.current(
                    patternDetails, inputs);
            if (batchContext != null
                    && batchContext.reusablePlan() != null) {
                return acceptReusableCrafting(patternDetails, pattern, inputs,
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

            boolean wakeDevice = bufferedOutputs.isEmpty();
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
            if (wakeDevice) {
                try {
                    wakeForBufferedOutputs();
                } catch (RuntimeException exception) {
                    logPostCommitFailure("grid wake", exception);
                }
            }
            return true;
        } finally {
            assembling = false;
        }
    }

    private boolean acceptReusableCrafting(IPatternDetails patternDetails,
            IMolecularAssemblerSupportedPattern pattern, KeyCounter[] inputs,
            MolecularBatchDispatchContext.Context context) {
        var level = getLevel();
        if (level == null || activeReusableBatch != null || !isFormed() || !getMainNode().isActive()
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

        // Commit point: after this assignment and holder clear, the machine owns
        // every input. No later event hook may turn acceptance back into rejection.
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
        try {
            wakeForBufferedOutputs();
        } catch (RuntimeException exception) {
            logPostCommitFailure("reusable grid wake", exception);
        }
        return true;
    }

    private void logPostCommitFailure(String stage,
            RuntimeException exception) {
        RateLimitedLog.warn(
                "Assembler-matrix molecular core {} failed after batch ownership committed at {}",
                stage, getBlockPos(), exception);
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

    private void fireCraftingEventOncePerTick(net.minecraft.world.level.Level level, IPatternDetails patternDetails,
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

    private void markOutputBufferChanged(long gameTime) {
        if (bufferDirtyTick != gameTime) {
            bufferDirtyTick = gameTime;
            saveChanges();
        }
    }

    @Override
    public TickingRequest getTickingRequest(IGridNode node) {
        return new TickingRequest(1, 20,
                bufferedOutputs.isEmpty() && activeReusableBatch == null);
    }

    @Override
    public TickRateModulation tickingRequest(IGridNode node, int ticksSinceLastCall) {
        boolean progressed = processReusableBatch();
        var result = flushBufferedOutputs();
        if (bufferedOutputs.isEmpty() && activeReusableBatch == null) {
            return TickRateModulation.SLEEP;
        }
        return progressed || result.transferred() > 0
                ? TickRateModulation.FASTER
                : TickRateModulation.SLOWER;
    }

    @Override
    public void onReady() {
        super.onReady();
        if (!bufferedOutputs.isEmpty() || activeReusableBatch != null) {
            wakeForBufferedOutputs();
        }
    }

    @Override
    public void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        var registries = level == null ? net.minecraft.core.RegistryAccess.EMPTY : level.registryAccess();
        var tag = new CompoundTag();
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
                        "Invalid assembler-matrix reusable batch at {}; preserving its NBT and locking the core",
                        getBlockPos());
            }
        }
    }

    private boolean processReusableBatch() {
        var level = getLevel();
        var job = activeReusableBatch;
        if (level == null || job == null || assembling) {
            return false;
        }

        if (MolecularBatchCancellationData.isCanceled(
                level, job.craftingId())) {
            var refunds = job.cancellationRefunds();
            if (!canQueueOutputs(refunds)) {
                return false;
            }
            addOutputs(bufferedOutputs, refunds);
            activeReusableBatch = null;
            scheduleOutputFlush(level.getGameTime());
            saveChanges();
            return true;
        }

        if (!isFormed() || !getMainNode().isActive()) {
            return false;
        }

        // Loaded jobs retain their inputs and advance within the current allowance.
        long step = job.nextStep(getRemainingAssemblerBudget());
        if (step <= 0) {
            return false;
        }
        var primary = job.primaryOutputsFor(step);
        boolean completes =
                step == job.totalCrafts() - job.completedCrafts();
        var remainders = completes
                ? job.projectedFinalRemainders()
                : new Object2LongOpenHashMap<AEKey>();
        if (!canQueueOutputs(primary, remainders)
                || !consumeAssemblerBudget(step)) {
            return false;
        }

        job.advance(step);
        addOutputs(bufferedOutputs, primary);
        if (job.isComplete()) {
            addOutputs(bufferedOutputs, job.completedRemainders());
            activeReusableBatch = null;
        }
        scheduleOutputFlush(level.getGameTime());
        saveChanges();
        return true;
    }

    private void scheduleOutputFlush(long gameTime) {
        outputReadyTick = MolecularOutputScheduling.scheduleNextTick(
                outputReadyTick, gameTime);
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

    public void flushOutputsAfterCpuAccounting() {
        flushBufferedOutputs(true);
    }

    private AEKeyTransferScheduler.FlushResult flushBufferedOutputs() {
        return flushBufferedOutputs(false);
    }

    private AEKeyTransferScheduler.FlushResult flushBufferedOutputs(
            boolean cpuAccountingComplete) {
        var level = getLevel();
        if (level == null || assembling || bufferedOutputs.isEmpty()
                || !cpuAccountingComplete
                        && level.getGameTime() < outputReadyTick) {
            return AEKeyTransferScheduler.FlushResult.EMPTY;
        }
        var grid = getMainNode().getGrid();
        if (grid == null) {
            return AEKeyTransferScheduler.FlushResult.EMPTY;
        }

        assembling = true;
        try {
            var storage = grid.getStorageService().getInventory();
            var result = outputTransferScheduler.flush(bufferedOutputs,
                    AEKeyTransferScheduler.defaultBudget(),
                    (key, amount) -> storage.insert(key, amount, Actionable.MODULATE, actionSource));
            outputReadyTick = bufferedOutputs.isEmpty() ? Long.MIN_VALUE : level.getGameTime() + 1;
            if (result.changed()) {
                saveChanges();
            }
            return result;
        } finally {
            assembling = false;
        }
    }

    private void wakeForBufferedOutputs() {
        getMainNode().ifPresent((grid, node) -> grid.getTickManager().alertDevice(node));
    }

}
