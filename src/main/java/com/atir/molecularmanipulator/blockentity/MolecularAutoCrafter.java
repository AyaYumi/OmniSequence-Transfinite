package com.atir.molecularmanipulator.blockentity;

import net.minecraft.nbt.IntTag;
import com.atir.molecularmanipulator.crafting.PatternRecipeReloads;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.ResourceHandler;
import com.atir.molecularmanipulator.util.TagIo;
import appeng.api.config.Actionable;
import appeng.api.config.FuzzyMode;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.energy.IEnergyService;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import appeng.crafting.CraftingEvent;
import appeng.crafting.execution.CraftingCpuHelper;
import appeng.crafting.inv.ICraftingInventory;
import appeng.crafting.pattern.AECraftingPattern;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.InternalInventoryHost;
import appeng.util.inv.filter.IAEItemFilter;
import com.atir.molecularmanipulator.crafting.MolecularBatchCraftingExtractor;
import com.atir.molecularmanipulator.crafting.MolecularReusableBatchPlan;
import com.atir.molecularmanipulator.diagnostics.RateLimitedLog;
import com.atir.molecularmanipulator.recipelock.RecipeExecutionContext;
import com.atir.molecularmanipulator.recipelock.RecipeLocks;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Quantum-crafter style passive crafting shared by the sequence-array controller
 * and its standalone single-block host.
 *
 * <p>Every configured pattern is evaluated independently, but all slots share
 * the host's per-tick recipe allowance. Actual-key selection, substitution and
 * reusable-input validation use the same molecular batch helpers as CPU crafting.</p>
 */
public final class MolecularAutoCrafter implements InternalInventoryHost {
    public static final int PATTERN_SLOTS = MolecularAutoCraftSchema.PATTERN_SLOTS;
    public static final int MAX_INPUTS = 9;
    /** Aggregate batches remain bounded by materials, power, output capacity and the host budget. */
    static final long MAX_BATCH_CRAFTS = Long.MAX_VALUE;
    private static final String ROOT_TAG = "molecular_auto_crafter";
    private static final String VERSION_TAG = "version";
    static final int SCHEMA_VERSION = MolecularAutoCraftSchema.VERSION;
    private static final String PATTERN_INVENTORY_TAG = "pattern_inventory";
    private static final String CONFIGS_TAG = "patterns";
    private static final String SLOT_TAG = "slot";
    private static final String DEFINITION_TAG = "definition";
    private static final String ENABLED_TAG = "enabled";
    private static final String OUTPUT_LIMIT_TAG = "output_limit";
    private static final String OUTPUT_LIMIT_MODE_TAG = "output_limit_mode";
    private static final String PROTECTIONS_TAG = "protections";
    private static final String TOTAL_CRAFTS_TAG = "total_crafts";
    private static final double POWER_EPSILON = 0.01;

    private final MolecularAutoCrafterHost host;
    private final AppEngInternalInventory patternInventory;
    private final MolecularCraftingBatcher batcher = new MolecularCraftingBatcher();
    private final Int2ObjectOpenHashMap<PatternConfig> configs = new Int2ObjectOpenHashMap<>();
    private int[] scheduledSlots = new int[0];
    private boolean scheduleDirty = true;
    private int scheduleCursor;
    private boolean suppressInventoryEvents;
    private AdjacentOutputStock adjacentStock;
    private boolean scheduling;
    private final MolecularAutoCraftPatternCache<AEItemKey, IPatternDetails> decodedPatterns =
            new MolecularAutoCraftPatternCache<>();

    public MolecularAutoCrafter(MolecularAutoCrafterHost host) {
        this.host = host;
        this.patternInventory = new AppEngInternalInventory(this,
                PATTERN_SLOTS, 1, new IAEItemFilter() {
                    @Override
                    public boolean allowInsert(
                            appeng.api.inventories.InternalInventory inventory,
                            int slot, ItemStack stack) {
                        return MolecularCenterLogic.isSupportedPattern(stack);
                    }
                });
    }

    /** The nine pattern slots owned exclusively by the automatic crafter. */
    public AppEngInternalInventory getPatternInventory() {
        return patternInventory;
    }

    public PatternView getView(int slot) {
        var decoded = decode(slot);
        var config = decoded == null ? null : matchingConfig(slot, decoded);
        if (decoded == null) {
            return PatternView.EMPTY;
        }
        if (config == null) {
            return new PatternView(false, 0, new long[MAX_INPUTS],
                    AutoCraftState.DISABLED, 0, 0, decoded.getInputs().length,
                    OutputLimitMode.DESTINATION);
        }
        return new PatternView(config.enabled, config.outputLimit,
                Arrays.copyOf(config.protections, config.protections.length),
                config.state, config.lastBatch, config.totalCrafts,
                decoded.getInputs().length, config.outputLimitMode);
    }

    public void setEnabled(int slot, boolean enabled) {
        var decoded = decode(slot);
        if (decoded == null) {
            if (configs.remove(slot) != null) {
                scheduleDirty = true;
            }
            host.saveChanges();
            return;
        }
        var config = ensureConfig(slot, decoded);
        config.enabled = enabled;
        config.resetOutputRetry();
        config.state = enabled ? AutoCraftState.READY : AutoCraftState.DISABLED;
        config.lastBatch = 0;
        host.saveChanges();
        if (!enabled) {
            host.flushAutoCraftOutputsAfterControlChange();
        }
    }

    public void setProtection(int slot, int inputIndex, long amount) {
        var decoded = decode(slot);
        if (decoded == null || inputIndex < 0
                || inputIndex >= Math.min(MAX_INPUTS, decoded.getInputs().length)) {
            return;
        }
        var config = ensureConfig(slot, decoded);
        config.protections[inputIndex] = Math.max(0, amount);
        config.resetOutputRetry();
        if (config.enabled) {
            config.state = AutoCraftState.READY;
        }
        host.saveChanges();
    }

    public void setOutputLimit(int slot, long amount) {
        var decoded = decode(slot);
        if (decoded == null) {
            return;
        }
        var config = ensureConfig(slot, decoded);
        config.outputLimit = Math.max(0, amount);
        config.resetOutputRetry();
        if (config.enabled) {
            config.state = AutoCraftState.READY;
        }
        host.saveChanges();
    }

    public void toggleOutputLimitMode(int slot) {
        var decoded = decode(slot);
        if (decoded == null) {
            return;
        }
        var config = ensureConfig(slot, decoded);
        config.outputLimitMode = config.outputLimitMode == OutputLimitMode.DESTINATION
                ? OutputLimitMode.NETWORK : OutputLimitMode.DESTINATION;
        config.resetOutputRetry();
        if (config.enabled) {
            config.state = AutoCraftState.READY;
        }
        host.saveChanges();
    }

    @Override
    public void onChangeInventory(AppEngInternalInventory inventory, int slot) {
        if (inventory == patternInventory) decodedPatterns.invalidate(slot);
        if (!suppressInventoryEvents && inventory == patternInventory
                && isIndependentSlot(slot)) {
            if (configs.remove(slot) != null) {
                scheduleDirty = true;
                host.flushAutoCraftOutputsAfterControlChange();
            }
        }
    }

    @Override
    public void saveChangedInventory(AppEngInternalInventory inventory) {
        if (!suppressInventoryEvents && inventory == patternInventory) {
            scheduleDirty = true;
            host.saveChanges();
        }
    }

    @Override
    public boolean isClientSide() {
        return host.isClientSide();
    }

    void outputDestinationChanged() {
        adjacentStock = null;
        for (var config : configs.values()) config.resetOutputRetry();
    }

    void clear() {
        decodedPatterns.clear();
        configs.clear();
        scheduledSlots = new int[0];
        scheduleDirty = false;
        scheduleCursor = 0;
        withSuppressedInventoryEvents(patternInventory::clear);
    }

    void tick(long gameTime) {
        scheduling = true;
        try {
            tickPatterns(gameTime);
        } finally {
            scheduling = false;
            adjacentStock = null;
        }
    }

    private void tickPatterns(long gameTime) {
        // Inventory callbacks are not guaranteed while a controller is being
        // dismantled, restored from a carried block, or edited through a
        // client menu. Reconcile persisted configs against the authoritative
        // pattern inventory before selecting any scheduled slot. This prevents
        // an enabled entry from surviving pattern removal and being revived
        // when the same controller is formed again.
        reconcileConfigs();
        if (configs.isEmpty()) {
            return;
        }
        if (!host.canRunAutoCrafting()) {
            for (var config : configs.values()) {
                if (config.enabled) {
                    config.state = host.hasAutoCraftRecovery()
                            ? AutoCraftState.OUTPUT_BLOCKED : AutoCraftState.MACHINE_OFFLINE;
                    config.lastBatch = 0;
                }
            }
            return;
        }

        // Stable slot order and rotation keep every enabled slot progressing fairly.
        // All slots share the host's remaining per-tick recipe allowance.
        int[] slots = scheduledSlots();
        int start = slots.length == 0 ? 0 : Math.floorMod(scheduleCursor, slots.length);
        for (int offset = 0; offset < slots.length; offset++) {
            int slot = slots[(start + offset) % slots.length];
            var config = configs.get(slot);
            if (config == null || !config.enabled || !config.outputRetry.ready(gameTime)) {
                continue;
            }
            runPattern(slot, config, gameTime);
            if (config.state == AutoCraftState.WAITING_MATERIALS
                    || config.state == AutoCraftState.WAITING_POWER
                    || config.state == AutoCraftState.OUTPUT_LIMIT_REACHED) {
                // Coalesce capped adjacent outputs so the next read-only pass can share one scan.
                boolean capped = config.state == AutoCraftState.OUTPUT_LIMIT_REACHED
                        && config.outputLimitMode == OutputLimitMode.DESTINATION && adjacentStock != null;
                config.outputRetry.waiting(gameTime, host.getBlockPos().hashCode() + (capped ? 0 : slot));
            }
        }
        if (slots.length > 0) {
            scheduleCursor = (start + 1) % slots.length;
        }
    }

    public boolean isWorking() {
        for (var config : configs.values()) {
            if (config.enabled && config.state == AutoCraftState.RUNNING) return true;
        }
        return false;
    }

    private void reconcileConfigs() {
        if (configs.isEmpty()) {
            return;
        }
        boolean changed = false;
        var iterator = configs.int2ObjectEntrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            int slot = entry.getIntKey();
            var stack = patternInventory.getStackInSlot(slot);
            var config = entry.getValue();
            if (stack.isEmpty() || !MolecularCenterLogic.isSupportedPattern(stack)) {
                iterator.remove();
                changed = true;
                continue;
            }
            var definition = decode(slot);
            if (definition == null || !config.definition.equals(definition.getDefinition())) {
                iterator.remove();
                changed = true;
            } else if (config.enabled && config.outputLimit > 0 && config.outputLimitMode == OutputLimitMode.DESTINATION) {
                var outputs = definition.getOutputs();
                config.primaryOutput = outputs != null && !outputs.isEmpty() && outputs.getFirst() != null
                        && outputs.getFirst().what() instanceof AEItemKey item ? item : null;
            }
        }
        if (changed) {
            scheduleDirty = true;
            host.saveChanges();
        }
    }

    private int[] scheduledSlots() {
        if (scheduleDirty) {
            scheduledSlots = configs.keySet().toIntArray();
            Arrays.sort(scheduledSlots);
            scheduleCursor = scheduledSlots.length == 0
                    ? 0 : Math.floorMod(scheduleCursor, scheduledSlots.length);
            scheduleDirty = false;
        }
        return scheduledSlots;
    }

    private void runPattern(int slot, PatternConfig config, long gameTime) {
        config.lastBatch = 0;
        // Another slot may have produced exceptional recovery during this pass.
        if (host.hasAutoCraftRecovery()) {
            outputBlocked(config, gameTime);
            return;
        }
        var details = decode(slot);
        if (details == null || !config.definition.equals(details.getDefinition())
                || !(details instanceof IMolecularAssemblerSupportedPattern pattern)) {
            config.enabled = false;
            config.state = AutoCraftState.INVALID_PATTERN;
            host.saveChanges();
            return;
        }

        var grid = host.getMainNode().getGrid();
        Level level = host.getLevel();
        if (grid == null || level == null || level.isClientSide()) {
            config.state = AutoCraftState.MACHINE_OFFLINE;
            return;
        }
        // Decode/plan caches are not permissions. Check the actual host/grid
        // before taking even the first material of every passive batch.
        if (!(host instanceof BlockEntity machine) || !RecipeLocks.allowedPattern(machine, details)) {
            config.state = AutoCraftState.INVALID_PATTERN;
            return;
        }
        var outputs = details.getOutputs();
        if (outputs == null || outputs.isEmpty()
                || outputs.getFirst() == null || outputs.getFirst().what() == null
                || outputs.getFirst().amount() <= 0) {
            config.enabled = false;
            config.state = AutoCraftState.INVALID_PATTERN;
            host.saveChanges();
            return;
        }

        MEStorage storage = grid.getStorageService().getInventory();
        IActionSource source = host.autoCraftActionSource();
        if (host.getBufferedAutoCraftAmount(outputs.getFirst().what()) > 0) {
            outputBlocked(config, gameTime);
            return;
        }
        // Check before extracting even the first input. Other slots and CPU
        // dispatches on this host have already spent part of the same allowance.
        long remainingBudget = host.getAutoCraftingBudget(outputs.getFirst().amount());
        if (remainingBudget <= 0) {
            config.state = AutoCraftState.READY;
            return;
        }
        var outputAllowance = outputAllowance(details, config);
        long maxCrafts = Math.min(remainingBudget,
                Math.min(outputAllowance.maxCrafts(), config.outputBatchLimit));
        if (maxCrafts <= 0) {
            config.state = AutoCraftState.OUTPUT_LIMIT_REACHED;
            return;
        }

        // An adjacent container may also be mounted on ME. Never reuse counts across a take or refund.
        adjacentStock = null;
        var craftingInventory = new ProtectedNetworkCraftingInventory(
                storage, grid.getStorageService()::getCachedInventory, source,
                details.getInputs(), config.protections, level, host::queueAutoCraftRefund);
        var expectedOutputs = new KeyCounter();
        var expectedRemainders = new KeyCounter();
        KeyCounter[] firstInputs;
        try (var scope = RecipeExecutionContext.open(machine)) {
            boolean exactPattern = details instanceof AECraftingPattern patternDetails && !patternDetails.canSubstitute;
            craftingInventory.exactInputsOnly = exactPattern || craftingInventory.canExtractExactInputs();
            firstInputs = CraftingCpuHelper.extractPatternInputs(
                    details, craftingInventory, level, expectedOutputs, expectedRemainders);
            craftingInventory.exactInputsOnly = exactPattern;
        } catch (RuntimeException exception) {
            config.state = AutoCraftState.WAITING_MATERIALS;
            return;
        }
        if (firstInputs == null) {
            config.state = AutoCraftState.WAITING_MATERIALS;
            return;
        }

        MolecularAutoCrafterHost.OutputDestination destination;
        try {
            destination = host.autoCraftOutputDestination();
        } catch (RuntimeException exception) {
            CraftingCpuHelper.reinjectPatternInputs(craftingInventory, firstInputs);
            outputBlocked(config, gameTime);
            return;
        }
        // Select the real, material- and power-bounded batch before probing.
        // A theoretical MAX_BATCH_CRAFTS probe can be extremely expensive for
        // virtual storage, and the final check below already covers every
        // primary output and the actual reusable/container remainders.

        // At most one reduced retry. Never binary-search the entire ME network.
        for (int attempt = 0; attempt < 2; attempt++) {
            var extraction = MolecularBatchCraftingExtractor.expandFromFirst(
                    details, craftingInventory, grid.getEnergyService(), level,
                    firstInputs, expectedOutputs, expectedRemainders, maxCrafts, true);
            KeyCounter[] inputs = extraction == null ? firstInputs : extraction.inputs();
            long craftCount = extraction == null ? 1 : extraction.craftCount();
            MolecularReusableBatchPlan reusablePlan = extraction == null
                    ? null : extraction.reusablePlan();
            if (host.hasAutoCraftRecovery()) {
                CraftingCpuHelper.reinjectPatternInputs(craftingInventory, inputs);
                outputBlocked(config, gameTime);
                return;
            }

            if (!fitsOutputAllowance(outputs.getFirst().what(), inputs,
                    expectedOutputs, expectedRemainders, outputAllowance.room())) {
                if (extraction != null) extraction.rollbackAdditional(craftingInventory,
                        expectedOutputs, expectedRemainders);
                if (host.hasAutoCraftRecovery()) {
                    CraftingCpuHelper.reinjectPatternInputs(craftingInventory, firstInputs);
                    outputBlocked(config, gameTime);
                    return;
                }
                long safeCrafts = outputAllowance.room() / outputs.getFirst().amount();
                if (attempt == 0 && safeCrafts > 0 && safeCrafts < craftCount) {
                    maxCrafts = safeCrafts;
                    continue;
                }
                CraftingCpuHelper.reinjectPatternInputs(craftingInventory, firstInputs);
                config.state = AutoCraftState.OUTPUT_LIMIT_REACHED;
                return;
            }

            if (!prepareOutputs(details, inputs, firstInputs, craftCount, reusablePlan, machine)) {
                if (extraction != null) extraction.rollbackAdditional(craftingInventory,
                        expectedOutputs, expectedRemainders);
                if (host.hasAutoCraftRecovery()) {
                    CraftingCpuHelper.reinjectPatternInputs(craftingInventory, firstInputs);
                    outputBlocked(config, gameTime);
                    return;
                }
                if (attempt == 0 && craftCount > 1) {
                    maxCrafts = 1;
                    continue;
                }
                CraftingCpuHelper.reinjectPatternInputs(craftingInventory, firstInputs);
                config.state = AutoCraftState.INVALID_PATTERN;
                return;
            }

            var primaryOutputs = copyMap(batcher.getPrimaryOutputAmounts());
            var remainderOutputs = copyMap(batcher.getRemainderOutputAmounts());
            if (!countersMatch(expectedOutputs, expectedRemainders, primaryOutputs, remainderOutputs)
                    || !host.canQueueAutoCraftOutputs(primaryOutputs, remainderOutputs)) {
                CraftingCpuHelper.reinjectPatternInputs(craftingInventory, inputs);
                outputBlocked(config, gameTime);
                return;
            }

            long capacity = MolecularAutoCraftOutput.capacity(primaryOutputs, remainderOutputs,
                    craftCount, craftCount, destination);
            if (capacity < craftCount) {
                if (extraction != null) extraction.rollbackAdditional(craftingInventory,
                        expectedOutputs, expectedRemainders);
                if (host.hasAutoCraftRecovery()) {
                    CraftingCpuHelper.reinjectPatternInputs(craftingInventory, firstInputs);
                    outputBlocked(config, gameTime);
                    return;
                }
                if (attempt == 0 && capacity > 0) {
                    maxCrafts = capacity;
                    continue;
                }
                CraftingCpuHelper.reinjectPatternInputs(craftingInventory, firstInputs);
                outputBlocked(config, gameTime);
                return;
            }

            double power = CraftingCpuHelper.calculatePatternPower(inputs);
            if (!consumePower(grid.getEnergyService(), power)) {
                CraftingCpuHelper.reinjectPatternInputs(craftingInventory, inputs);
                config.state = AutoCraftState.WAITING_POWER;
                return;
            }

            if (!host.deliverAutoCraftOutputs(primaryOutputs, remainderOutputs,
                    gameTime, craftCount, destination)) {
                // A shared-capacity collision rolled back every output. Refund
                // ingredients and retry a smaller batch on a later tick.
                try {
                    grid.getEnergyService().injectPower(
                            power * appeng.api.config.PowerMultiplier.CONFIG.multiplier,
                            Actionable.MODULATE);
                } catch (RuntimeException exception) {
                    RateLimitedLog.warn("Auto-crafter could not refund AE power at {}",
                            host.getBlockPos(), exception);
                }
                CraftingCpuHelper.reinjectPatternInputs(craftingInventory, inputs);
                config.outputBatchLimit = Math.max(1, craftCount / 2);
                outputBlocked(config, gameTime);
                return;
            }

            batcher.consumeInputs(inputs);
            try {
                CraftingEvent.fireAutoCraftingEvent(level, pattern,
                        batcher.getCraftedOutput().copy(), batcher.getCraftingGrid());
            } catch (RuntimeException exception) {
                RateLimitedLog.warn("Auto-crafting event failed for slot {} at {}",
                        slot, host.getBlockPos(), exception);
            }
            config.outputRetry.reset();
            config.outputBatchLimit = Math.min(MAX_BATCH_CRAFTS,
                    MolecularAutoCraftMath.saturatedMultiply(config.outputBatchLimit, 2));
            config.state = AutoCraftState.RUNNING;
            config.lastBatch = craftCount;
            config.totalCrafts = MolecularAutoCraftMath.saturatedAdd(config.totalCrafts, craftCount);
            host.saveChanges();
            return;
        }
    }

    private static void outputBlocked(PatternConfig config, long gameTime) {
        config.state = AutoCraftState.OUTPUT_BLOCKED;
        config.outputRetry.blocked(gameTime);
    }

    private boolean prepareOutputs(IPatternDetails details, KeyCounter[] inputs,
            KeyCounter[] firstInputs, long craftCount,
            @Nullable MolecularReusableBatchPlan reusablePlan, BlockEntity machine) {
        if (reusablePlan != null) {
            var job = batcher.prepareReusable(machine, details, inputs,
                    UUID.randomUUID(), reusablePlan);
            if (job == null) {
                return false;
            }
            var primary = job.projectedPrimaryOutputs();
            var remainders = job.projectedFinalRemainders();
            // Reuse the batcher's public result holders so the commit path and event
            // rendering stay identical to ordinary molecular-provider execution.
            return batcher.prepareReusableOutputsForAuto(job, primary, remainders);
        }
        return craftCount > 1
                ? batcher.prepareSelected(machine, details, inputs,
                        Long.MAX_VALUE, firstInputs, craftCount)
                : batcher.prepare(machine, details, inputs, 1);
    }

    long adjacentOutputStock(AEItemKey key, long limit, long gameTime, Supplier<List<ResourceHandler<ItemResource>>> targets) {
        if (adjacentStock != null && adjacentStock.tracks(key)) return adjacentStock.count(key, limit);
        var stock = new AdjacentOutputStock(targets.get());
        stock.track(key);
        if (scheduling) {
            for (int slot : scheduledSlots) {
                var config = configs.get(slot);
                if (config == null || !config.enabled || config.outputLimit == 0
                        || config.outputLimitMode != OutputLimitMode.DESTINATION || !config.outputRetry.ready(gameTime)) continue;
                if (config.primaryOutput != null) stock.track(config.primaryOutput);
            }
            adjacentStock = stock;
        }
        return stock.count(key, limit);
    }

    private OutputAllowance outputAllowance(IPatternDetails details, PatternConfig config) {
        long result = Long.MAX_VALUE;
        for (var output : details.getOutputs()) {
            if (output == null || output.what() == null || output.amount() <= 0) {
                return OutputAllowance.NONE;
            }
            result = Math.min(result, Long.MAX_VALUE / output.amount());
        }
        if (config.outputLimit == 0) {
            return new OutputAllowance(result, Long.MAX_VALUE);
        }

        var primary = details.getOutputs().getFirst();
        long stored = host.getAutoCraftOutputStock(primary.what(),
                config.outputLimit, config.outputLimitMode);
        long buffered = host.getBufferedAutoCraftAmount(primary.what());
        long occupied = MolecularAutoCraftMath.saturatedAdd(stored, buffered);
        if (occupied >= config.outputLimit) {
            return OutputAllowance.NONE;
        }
        long room = config.outputLimit - occupied;
        long recycled = potentialPrimaryConsumption(details, primary.what());
        long netGrowth = MolecularAutoCraftMath.netOutputGrowth(
                primary.amount(), recycled);
        long limitCrafts = netGrowth == 0 ? Long.MAX_VALUE : room / netGrowth;
        return new OutputAllowance(Math.min(result, limitCrafts), room);
    }

    private long potentialPrimaryConsumption(IPatternDetails details, AEKey primary) {
        long result = 0;
        try {
            for (var input : details.getInputs()) {
                if (input == null || input.getPossibleInputs() == null) {
                    continue;
                }
                for (var candidate : input.getPossibleInputs()) {
                    if (candidate == null || candidate.what() == null
                            || !candidate.what().equals(primary)
                            || candidate.amount() <= 0) {
                        continue;
                    }
                    AEKey remainder = input.getRemainingKey(primary);
                    if (primary.equals(remainder)) {
                        break;
                    }
                    long amount = Math.multiplyExact(
                            input.getMultiplier(), candidate.amount());
                    result = MolecularAutoCraftMath.saturatedAdd(result, amount);
                    break;
                }
            }
        } catch (RuntimeException exception) {
            return 0;
        }
        return result;
    }

    private static boolean fitsOutputAllowance(AEKey primary,
            KeyCounter[] inputs, KeyCounter outputs, KeyCounter remainders,
            long room) {
        if (room == Long.MAX_VALUE) {
            return true;
        }
        long extracted = 0;
        for (var holder : inputs) {
            if (holder != null) {
                extracted = MolecularAutoCraftMath.saturatedAdd(
                        extracted, Math.max(0, holder.get(primary)));
            }
        }
        long returned = MolecularAutoCraftMath.saturatedAdd(
                Math.max(0, outputs.get(primary)),
                Math.max(0, remainders.get(primary)));
        long growth = returned <= extracted ? 0 : returned - extracted;
        return growth <= room;
    }

    private static boolean consumePower(IEnergyService energy, double amount) {
        if (energy == null || !Double.isFinite(amount) || amount <= 0) {
            return false;
        }
        try {
            double simulated = energy.extractAEPower(amount, Actionable.SIMULATE,
                    appeng.api.config.PowerMultiplier.CONFIG);
            if (simulated < amount - POWER_EPSILON) {
                return false;
            }
            double consumed = energy.extractAEPower(amount, Actionable.MODULATE,
                    appeng.api.config.PowerMultiplier.CONFIG);
            return consumed >= amount - POWER_EPSILON;
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private boolean countersMatch(KeyCounter expectedPrimary, KeyCounter expectedRemainders,
            Object2LongOpenHashMap<AEKey> actualPrimary,
            Object2LongOpenHashMap<AEKey> actualRemainders) {
        return counterMatches(expectedPrimary, actualPrimary)
                && counterMatches(expectedRemainders, actualRemainders);
    }

    private static boolean counterMatches(KeyCounter expected,
            Object2LongOpenHashMap<AEKey> actual) {
        int count = 0;
        for (var entry : expected) {
            if (entry.getLongValue() <= 0) {
                continue;
            }
            count++;
            if (actual.getLong(entry.getKey()) != entry.getLongValue()) {
                return false;
            }
        }
        return count == actual.size();
    }

    private static Object2LongOpenHashMap<AEKey> copyMap(
            Object2LongOpenHashMap<AEKey> source) {
        var result = new Object2LongOpenHashMap<AEKey>();
        result.putAll(source);
        return result;
    }

    @Nullable
    private IPatternDetails decode(int slot) {
        if (!isIndependentSlot(slot)) return null;
        ItemStack stack = patternInventory.getStackInSlot(slot);
        Level level = host.getLevel();
        if (stack.isEmpty() || level == null || !MolecularCenterLogic.isSupportedPattern(stack)) {
            decodedPatterns.invalidate(slot);
            return null;
        }
        // In 1.21.1 getRecipes() is the cached values view of the immutable
        // byName map: O(1), no full-recipe scan or collection rebuild. Both
        // datapack reload and replaceRecipes/client sync replace that map.
        // Keep decoded patterns across ticks until that view or the slot changes.
        return decodedPatterns.get(slot, AEItemKey.of(stack), level,
                PatternRecipeReloads.recipes(level), () -> {
                    try {
                        return PatternDetailsHelper.decodePattern(stack, level);
                    } catch (RuntimeException exception) {
                        return null;
                    }
                });
    }

    private PatternConfig ensureConfig(int slot, IPatternDetails details) {
        var config = matchingConfig(slot, details);
        if (config != null) {
            return config;
        }
        config = new PatternConfig(details.getDefinition());
        configs.put(slot, config);
        scheduleDirty = true;
        return config;
    }

    @Nullable
    private PatternConfig matchingConfig(int slot, IPatternDetails details) {
        var config = configs.get(slot);
        if (config != null && config.definition.equals(details.getDefinition())) {
            return config;
        }
        if (config != null) {
            configs.remove(slot);
            scheduleDirty = true;
        }
        return null;
    }

    void save(CompoundTag parent, HolderLookup.Provider registries) {
        var root = new CompoundTag();
        root.putInt(VERSION_TAG, SCHEMA_VERSION);
        root.merge(MachineData.write(registries, dataOut -> patternInventory.writeToNBT(dataOut, PATTERN_INVENTORY_TAG)));
        var list = new ListTag();
        for (var entry : configs.int2ObjectEntrySet()) {
            var config = entry.getValue();
            var tag = new CompoundTag();
            tag.putInt(SLOT_TAG, entry.getIntKey());
            tag.put(DEFINITION_TAG, MachineData.write(registries, config.definition::toTag));
            tag.putBoolean(ENABLED_TAG, config.enabled);
            tag.putLong(OUTPUT_LIMIT_TAG, config.outputLimit);
            tag.putString(OUTPUT_LIMIT_MODE_TAG, config.outputLimitMode.name());
            tag.putLongArray(PROTECTIONS_TAG, config.protections);
            tag.putLong(TOTAL_CRAFTS_TAG, config.totalCrafts);
            list.add(tag);
        }
        root.put(CONFIGS_TAG, list);
        parent.put(ROOT_TAG, root);
    }

    void load(CompoundTag parent, HolderLookup.Provider registries) {
        clear();
        scheduleDirty = true;
        if (!(parent.get(ROOT_TAG) instanceof CompoundTag)) {
            return;
        }
        var root = parent.getCompoundOrEmpty(ROOT_TAG);
        int version = root.get(VERSION_TAG) instanceof IntTag
                ? root.getIntOr(VERSION_TAG, 0) : 0;
        if (!shouldLoadConfig(version)) {
            com.atir.molecularmanipulator.diagnostics.RateLimitedLog.warn(
                    "Discarding incompatible auto-crafter schema version {} at {}; "
                            + "independent pattern slots remain empty and disabled",
                    version, host.getBlockPos());
            return;
        }
        withSuppressedInventoryEvents(() -> {
            patternInventory.readFromNBT(TagIo.input(registries, root), PATTERN_INVENTORY_TAG);
            sanitizePatternInventory();
        });
        for (var element : root.getListOrEmpty(CONFIGS_TAG)) {
            try {
                var tag = (CompoundTag) element;
                int slot = tag.getIntOr(SLOT_TAG, 0);
                AEItemKey definition = AEItemKey.fromTag(TagIo.input(registries, tag.getCompoundOrEmpty(DEFINITION_TAG)));
                if (!isIndependentSlot(slot) || definition == null) {
                    continue;
                }
                AEItemKey storedDefinition = AEItemKey.of(
                        patternInventory.getStackInSlot(slot));
                if (!definition.equals(storedDefinition)) {
                    continue;
                }
                var config = new PatternConfig(definition);
                config.enabled = tag.getBooleanOr(ENABLED_TAG, false);
                config.outputLimit = Math.max(0, tag.getLongOr(OUTPUT_LIMIT_TAG, 0L));
                config.outputLimitMode = parseOutputLimitMode(
                        tag.getStringOr(OUTPUT_LIMIT_MODE_TAG, ""));
                long[] storedProtections = tag.getLongArray(PROTECTIONS_TAG).orElseGet(() -> new long[0]);
                for (int index = 0; index < Math.min(MAX_INPUTS, storedProtections.length); index++) {
                    config.protections[index] = Math.max(0, storedProtections[index]);
                }
                config.totalCrafts = Math.max(0, tag.getLongOr(TOTAL_CRAFTS_TAG, 0L));
                config.state = config.enabled ? AutoCraftState.READY : AutoCraftState.DISABLED;
                configs.put(slot, config);
            } catch (RuntimeException exception) {
                com.atir.molecularmanipulator.diagnostics.RateLimitedLog.warn("Skipping invalid auto-crafter pattern configuration at {}",
                        host.getBlockPos(), exception);
            }
        }
    }

    static boolean isIndependentSlot(int slot) {
        return MolecularAutoCraftSchema.isIndependentSlot(slot);
    }

    static boolean shouldLoadConfig(int version) {
        return MolecularAutoCraftSchema.shouldLoadConfig(version);
    }

    static OutputLimitMode parseOutputLimitMode(String value) {
        try {
            return value == null || value.isBlank()
                    ? OutputLimitMode.DESTINATION : OutputLimitMode.valueOf(value);
        } catch (IllegalArgumentException exception) {
            return OutputLimitMode.DESTINATION;
        }
    }

    private void sanitizePatternInventory() {
        for (int slot = 0; slot < PATTERN_SLOTS; slot++) {
            ItemStack stack = patternInventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            if (!MolecularCenterLogic.isSupportedPattern(stack)) {
                patternInventory.setItemDirect(slot, ItemStack.EMPTY);
            } else if (stack.getCount() != 1) {
                patternInventory.setItemDirect(slot, stack.copyWithCount(1));
            }
        }
    }

    private void withSuppressedInventoryEvents(Runnable action) {
        boolean previous = suppressInventoryEvents;
        suppressInventoryEvents = true;
        try {
            action.run();
        } finally {
            suppressInventoryEvents = previous;
        }
    }

    public enum AutoCraftState {
        EMPTY,
        DISABLED,
        READY,
        RUNNING,
        WAITING_MATERIALS,
        WAITING_POWER,
        OUTPUT_LIMIT_REACHED,
        OUTPUT_BLOCKED,
        MACHINE_OFFLINE,
        INVALID_PATTERN
    }

    public enum OutputLimitMode {
        NETWORK,
        DESTINATION
    }

    public record PatternView(boolean enabled, long outputLimit, long[] protections,
            AutoCraftState state, long lastBatch, long totalCrafts, int inputCount,
            OutputLimitMode outputLimitMode) {
        private static final PatternView EMPTY = new PatternView(false, 0,
                new long[MAX_INPUTS], AutoCraftState.EMPTY, 0, 0, 0,
                OutputLimitMode.DESTINATION);

        public PatternView {
            protections = protections == null
                    ? new long[MAX_INPUTS]
                    : Arrays.copyOf(protections, MAX_INPUTS);
        }

        @Override
        public long[] protections() {
            return Arrays.copyOf(protections, protections.length);
        }
    }

    private record OutputAllowance(long maxCrafts, long room) {
        private static final OutputAllowance NONE = new OutputAllowance(0, 0);
    }

    private static final class PatternConfig {
        private final AEItemKey definition;
        private AEItemKey primaryOutput;
        private final long[] protections = new long[MAX_INPUTS];
        private boolean enabled;
        private long outputLimit;
        private OutputLimitMode outputLimitMode = OutputLimitMode.DESTINATION;
        private AutoCraftState state = AutoCraftState.DISABLED;
        private long lastBatch;
        private long totalCrafts;
        private final MolecularAutoCraftRetry outputRetry = new MolecularAutoCraftRetry();
        private long outputBatchLimit = MAX_BATCH_CRAFTS;

        private void resetOutputRetry() {
            outputRetry.reset();
            outputBatchLimit = MAX_BATCH_CRAFTS;
        }

        private PatternConfig(AEItemKey definition) {
            this.definition = definition;
        }
    }

    @FunctionalInterface
    interface RefundSink {
        void accept(AEKey key, long amount);
    }

    /**
     * Presents the ME inventory as AE2's unbounded crafting inventory while
     * enforcing the configured per-input reserve. Failed rollback insertion is
     * transferred to the controller's persistent refund escrow.
     */
    static final class ProtectedNetworkCraftingInventory implements ICraftingInventory {
        private final MEStorage storage;
        private final Supplier<KeyCounter> availableKeys;
        private final IActionSource source;
        private final IPatternDetails.IInput[] inputs;
        private final long[] protections;
        private final Level level;
        private final RefundSink refundSink;
        private boolean exactInputsOnly;

        ProtectedNetworkCraftingInventory(MEStorage storage,
                Supplier<KeyCounter> availableKeys, IActionSource source,
                IPatternDetails.IInput[] inputs, long[] protections, Level level,
                RefundSink refundSink) {
            this.storage = storage;
            this.availableKeys = availableKeys;
            this.source = source;
            this.inputs = inputs;
            this.protections = protections;
            this.level = level;
            this.refundSink = refundSink;
        }

        private boolean canExtractExactInputs() {
            var requiredInputs = new KeyCounter();
            try {
                for (var input : inputs) {
                    var stack = input.getPossibleInputs()[0];
                    if (!input.isValid(stack.what(), level)) {
                        return false;
                    }
                    long amount = Math.multiplyExact(stack.amount(), input.getMultiplier());
                    requiredInputs.set(stack.what(),
                            Math.addExact(requiredInputs.get(stack.what()), amount));
                }
            } catch (ArithmeticException exception) {
                return false;
            }
            for (var entry : requiredInputs) {
                long amount = entry.getLongValue();
                if (amount <= 0 || extract(entry.getKey(), amount, Actionable.SIMULATE) != amount) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public void insert(AEKey what, long amount, Actionable mode) {
            if (what == null || amount <= 0 || mode != Actionable.MODULATE) {
                return;
            }
            long inserted;
            try {
                inserted = storage.insert(what, amount, mode, source);
            } catch (RuntimeException exception) {
                refundSink.accept(what, amount);
                return;
            }
            if (inserted < amount) {
                refundSink.accept(what, amount - inserted);
            }
        }

        @Override
        public long extract(AEKey what, long amount, Actionable mode) {
            if (what == null || amount <= 0) {
                return 0;
            }
            try {
                long reserve = protectedAmount(what);
                if (reserve == 0) {
                    return storage.extract(what, amount, mode, source);
                }
                long probe = MolecularAutoCraftMath.saturatedAdd(amount, reserve);
                long available = storage.extract(what, probe, Actionable.SIMULATE, source);
                if (available <= reserve) return 0;
                long usable = Math.min(amount, available - reserve);
                return mode == Actionable.SIMULATE ? usable : storage.extract(what, usable, mode, source);
            } catch (RuntimeException exception) {
                return 0;
            }
        }

        @Override
        public Iterable<AEKey> findFuzzyTemplates(AEKey input) {
            if (exactInputsOnly) {
                return List.of(input);
            }
            // AE2 maintains the network-wide fuzzy index. Never enumerate every
            // mounted inventory again for each passive pattern. Counts in that
            // index may lag this tick, so use it ONLY for candidate membership;
            // extract() checks the current stock and reserve before every take.
            var result = new ArrayList<AEKey>();
            // Include the requested key even if it was inserted after AE2's last
            // refresh (for example by an earlier passive slot in this tick).
            result.add(input);
            try {
                for (var entry : availableKeys.get().findFuzzy(input, FuzzyMode.IGNORE_ALL)) {
                    if (entry.getLongValue() > 0 && !input.equals(entry.getKey())) {
                        result.add(entry.getKey());
                    }
                }
            } catch (RuntimeException exception) {
                // Exact-key extraction remains live even if listing is unavailable.
            }
            return result;
        }

        private long protectedAmount(AEKey key) {
            long result = 0;
            for (int index = 0; index < Math.min(inputs.length, protections.length); index++) {
                long protection = protections[index];
                if (protection <= result) {
                    continue;
                }
                try {
                    if (inputs[index].isValid(key, level)) {
                        result = protection;
                    }
                } catch (RuntimeException ignored) {
                    // Invalid/contextual candidates are never selected by AE2 either.
                }
            }
            return result;
        }
    }
}
