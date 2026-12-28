package com.atir.molecularmanipulator.blockentity;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.core.definitions.AEItems;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.filter.IAEItemFilter;
import com.atir.molecularmanipulator.api.crafting.*;
import com.atir.molecularmanipulator.crafting.MatterFabricationRecipe;
import com.atir.molecularmanipulator.crafting.MatterRecipeIndex;
import com.atir.molecularmanipulator.crafting.MolecularExternalScaledPattern;
import com.atir.molecularmanipulator.crafting.MolecularScaledPattern;
import com.atir.molecularmanipulator.research.MatterResearchApi;
import com.appliedenhancements.api.AelisSmartDoublingApi;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public final class MatterFabricationPatternLogic extends PatternProviderLogic
        implements OmniBatchCraftingProvider {
    private final MatterFabricationPatternAssemblyBlockEntity assembly;
    private final AppEngInternalInventory patternInventory;
    private final List<IPatternDetails> patterns = new ArrayList<>();
    private final Set<IPatternDetails> patternSet = new HashSet<>();
    private final Set<AEItemKey> definitions = new HashSet<>();
    private final Map<IPatternDetails, List<RecipeHolder<MatterFabricationRecipe>>> matches = new LinkedHashMap<>();
    private MatterRecipeIndex matchedIndex;
    private List<IPatternDetails> availablePatterns = List.of();
    private long permissionRevision = Long.MIN_VALUE;

    MatterFabricationPatternLogic(MatterFabricationPatternAssemblyBlockEntity assembly) {
        super(assembly.getMainNode(), assembly,
                MatterFabricationPatternAssemblyBlockEntity.PATTERN_SLOTS);
        this.assembly = assembly;
        this.patternInventory = (AppEngInternalInventory) super.getPatternInv();
        this.patternInventory.setFilter(new IAEItemFilter() {
            @Override
            public boolean allowInsert(appeng.api.inventories.InternalInventory inventory, int slot,
                    ItemStack stack) {
                return isSupportedPattern(stack);
            }
        });
    }

    public static boolean isSupportedPattern(ItemStack stack) {
        return AEItems.PROCESSING_PATTERN.is(stack) && PatternDetailsHelper.isEncodedPattern(stack);
    }

    @Override
    public void updatePatterns() {
        patterns.clear();
        patternSet.clear();
        definitions.clear();
        var level = assembly.getLevel();
        if (level != null) {
            for (var stack : patternInventory) {
                if (!isSupportedPattern(stack)) {
                    continue;
                }
                var details = PatternDetailsHelper.decodePattern(stack, level);
                if (details != null && patternSet.add(details)) {
                    patterns.add(details);
                    definitions.add(details.getDefinition());
                }
            }
        }
        refreshAvailablePatterns(true);
        assembly.patternsChanged();
    }

    // Installed definitions own queued inputs. Only executable patterns belong in AE's planner.
    void refreshAvailablePatterns(boolean inventoryChanged) {
        if (!inventoryChanged && patterns.isEmpty()) return;
        var controller = assembly.getController();
        long revision = controller == null ? Long.MIN_VALUE : controller.getResearch().permissionRevision();
        // Shared grants and catalysts can change independently of local research.
        if (!inventoryChanged && revision == permissionRevision && (controller == null
                || Math.floorMod(assembly.getLevel().getGameTime() + assembly.getBlockPos().hashCode(), 20) != 0)) return;
        permissionRevision = revision;
        var index = controller == null || patterns.isEmpty() ? null : MatterRecipeIndex.get(controller.getLevel());
        if (inventoryChanged || index != matchedIndex) {
            matchedIndex = index;
            matches.clear();
            if (index != null) {
                for (var pattern : patterns) matches.put(pattern, matchingRecipes(index, pattern));
            }
        }
        var next = new ArrayList<IPatternDetails>();
        matches.forEach((pattern, recipes) -> {
            for (var recipe : recipes) {
                if (MatterResearchApi.canUseRecipe(controller, recipe) && controller.hasCatalysts(recipe.value())) {
                    next.add(pattern);
                    break;
                }
            }
        });
        if (inventoryChanged || !next.equals(availablePatterns)) {
            availablePatterns = List.copyOf(next);
            ICraftingProvider.requestUpdate(assembly.getMainNode());
        }
    }

    private static List<RecipeHolder<MatterFabricationRecipe>> matchingRecipes(MatterRecipeIndex index, IPatternDetails pattern) {
        try {
            var unit = unitInputs(pattern);
            return index.candidates(MatterFabricationBatch.patternOutputs(pattern)).stream()
                    .filter(holder -> MatterFabricationBatch.validInputs(holder.value(), unit, 1)).toList();
        } catch (ArithmeticException | IllegalArgumentException invalid) {
            return List.of();
        }
    }

    Set<AEItemKey> patternDefinitions() { return definitions; }

    @Override
    public List<IPatternDetails> getAvailablePatterns() {
        return availablePatterns;
    }

    @Override
    public boolean pushPattern(IPatternDetails patternDetails, KeyCounter[] inputHolder) {
        return pushPatternForJob(patternDetails, inputHolder,
                com.atir.molecularmanipulator.crafting.MatterCraftingJobContext.currentJobId());
    }

    public boolean pushPatternForJob(IPatternDetails patternDetails, KeyCounter[] inputHolder, java.util.UUID jobId) {
        SmartPattern normalized;
        try {
            normalized = normalizeSmartPattern(patternDetails);
        } catch (ArithmeticException | IllegalArgumentException | IllegalStateException invalid) {
            return false;
        }
        var basePattern = normalized.pattern();
        var registered = registeredPattern(basePattern);
        if (isBlocking() && assembly.getBuffer().hasContents()) return false;
        if (!assembly.isOperational() || registered == null) return false;
        return acceptSmartPattern(registered, inputHolder, normalized.crafts(), jobId);
    }

    @Override
    public boolean isBusy() {
        return !assembly.isOperational() || super.isBusy();
    }

    private IPatternDetails registeredPattern(IPatternDetails candidate) {
        if (candidate == null) return null;
        if (patternSet.contains(candidate)) return candidate;
        // Smart-doubling wrappers retain the encoded definition but are different
        // runtime objects. Resolve them back to the exact registered details before
        // the durable buffer records the job.
        for (var pattern : patterns) {
            try {
                if (pattern.getDefinition().equals(candidate.getDefinition())) return pattern;
            } catch (RuntimeException ignored) { }
        }
        return null;
    }

    private static SmartPattern normalizeSmartPattern(IPatternDetails pattern) {
        var current = pattern;
        long crafts = 1;
        var visited = new java.util.IdentityHashMap<IPatternDetails, Boolean>();
        while (visited.put(current, Boolean.TRUE) == null) {
            IPatternDetails original;
            long multiplier;
            var appliedScale = AelisSmartDoublingApi.readAppliedScale(current);
            if (appliedScale.isPresent()) {
                original = appliedScale.get().original();
                multiplier = appliedScale.get().multiplier();
            } else if (current instanceof MolecularScaledPattern scaled) {
                original = scaled.base();
                multiplier = scaled.multiplier();
            } else {
                var external = MolecularExternalScaledPattern.unwrapSmartDoubling(current);
                original = external.patternDetails();
                multiplier = external.multiplier();
                if (original == current) return new SmartPattern(current, crafts);
            }
            crafts = Math.multiplyExact(crafts, multiplier);
            current = original;
        }
        throw new IllegalStateException("Cyclic smart pattern");
    }

    private record SmartPattern(IPatternDetails pattern, long crafts) {
        private SmartPattern {
            if (pattern == null || crafts <= 0) throw new IllegalArgumentException("Invalid smart pattern");
        }
    }

    /**
     * Infers the exact craft count from the complete material vector supplied by
     * an ordinary CPU. The buffer still validates the candidate against the
     * recipe, so substitutions and multi-input recipes cannot be partially
     * accepted.
     */
    private boolean acceptSmartPattern(IPatternDetails pattern, KeyCounter[] inputHolder,
            long wrapperCrafts, java.util.UUID jobId) {
        var supplied = new java.util.LinkedHashMap<AEKey, Long>();
        try {
            for (var counter : inputHolder) for (var entry : counter) {
                if (entry.getLongValue() <= 0) return false;
                supplied.merge(entry.getKey(), entry.getLongValue(), Math::addExact);
            }
        } catch (ArithmeticException error) { return false; }
        var candidates = new java.util.TreeSet<Long>(java.util.Comparator.reverseOrder());
        if (wrapperCrafts > 0) candidates.add(wrapperCrafts);
        try {
            for (var entry : supplied.entrySet()) {
                for (var input : pattern.getInputs()) {
                    for (var possible : input.getPossibleInputs()) {
                        if (!entry.getKey().equals(possible.what()) || possible.amount() <= 0) continue;
                        long perCraft = Math.multiplyExact(possible.amount(), input.getMultiplier());
                        if (perCraft > 0 && entry.getValue() % perCraft == 0) {
                            long candidate = entry.getValue() / perCraft;
                            if (candidate > 0) candidates.add(candidate);
                        }
                    }
                }
            }
        } catch (ArithmeticException error) { return false; }
        if (candidates.isEmpty()) candidates.add(1L);
        for (long crafts : candidates) {
            if (assembly.getBuffer().enqueue(pattern, supplied, crafts, jobId)) {
                for (var counter : inputHolder) counter.clear();
                return true;
            }
        }
        return false;
    }

    @Override
    public OmniBatchAdmission prepareOmniBatch(OmniBatchProbe probe) {
        var oneCraft = new LinkedHashMap<AEKey, Long>();
        try {
            for (var input : probe.oneCraftInputs()) {
                oneCraft.merge(input.key(), input.amount(), Math::addExact);
            }
        }
        catch (ArithmeticException error) { return null; }
        var batch = prepareCountedBatch(probe.pattern(), oneCraft, probe.requestedMaxCrafts());
        if (batch == null || batch.maxCrafts() < 2) return null;
        return new OmniBatchAdmission() {
            @Override public long maxCrafts() { return batch.maxCrafts(); }
            @Override public void commit(OmniBatchDelivery delivery) {
                var request = delivery.request();
                var inputs = new LinkedHashMap<AEKey, Long>();
                boolean accepted = false;
                try {
                    for (var input : request.inputs()) {
                        inputs.merge(input.key(), input.amount(), Math::addExact);
                    }
                    accepted = batch.matches(request.pattern())
                            && batch.commit(inputs, batchInputs(request.expectedOutputs()), request.craftCount(), request.craftingJobId());
                } catch (ArithmeticException | IllegalArgumentException ignored) { }
                if (accepted) delivery.accept(new OmniBatchDelivery.Receipt(OmniBatchDelivery.Ownership.PERSISTED_PROVIDER_QUEUE, OmniBatchDelivery.Backpressure.RECHECK_NEXT_TICK));
                else delivery.reject(OmniBatchDelivery.Rejection.reject(OmniBatchDelivery.RejectReason.CAPACITY_CHANGED));
            }
        };
    }

    /** Native CPUs own scaling. Inputs here describe one CPU operation, including any external wrapper. */
    public CountedBatch prepareCountedBatch(IPatternDetails pattern, Map<AEKey, Long> unitInputs,
            long requestedCrafts) {
        if (requestedCrafts <= 0 || !canDispatchBatch()) return null;
        try {
            var normalized = normalizeSmartPattern(pattern);
            var registered = registeredPattern(normalized.pattern());
            if (registered == null || unitInputs == null || unitInputs.isEmpty()) return null;
            var baseInputs = new LinkedHashMap<AEKey, Long>();
            for (var entry : unitInputs.entrySet()) {
                if (entry.getKey() == null || entry.getValue() == null || entry.getValue() <= 0
                        || entry.getValue() % normalized.crafts() != 0) return null;
                baseInputs.put(entry.getKey(), entry.getValue() / normalized.crafts());
            }
            var outputs = MatterPatternBuffer.scaled(MatterFabricationBatch.patternOutputs(registered),
                    normalized.crafts());
            if (outputs.isEmpty() || !outputs.equals(MatterFabricationBatch.patternOutputs(pattern))) return null;
            long capacity = assembly.getBuffer().capacity(registered, baseInputs) / normalized.crafts();
            long limit = Math.min(requestedCrafts, capacity);
            return limit > 0 ? new CountedBatch(registered, normalized.crafts(), Map.copyOf(unitInputs),
                    outputs, limit, assembly.getController()) : null;
        } catch (ArithmeticException | IllegalArgumentException | IllegalStateException error) { return null; }
    }

    private static Map<AEKey, Long> unitInputs(IPatternDetails pattern) {
        var unit = new LinkedHashMap<AEKey, Long>();
        for (var input : pattern.getInputs()) {
            var possible = input.getPossibleInputs();
            if (possible.length == 0) throw new IllegalArgumentException("Missing pattern input");
            unit.merge(possible[0].what(), Math.multiplyExact(possible[0].amount(), input.getMultiplier()), Math::addExact);
        }
        return unit;
    }

    public long countedBatchCapacity(IPatternDetails pattern) {
        try {
            var batch = prepareCountedBatch(pattern, unitInputs(pattern), Long.MAX_VALUE);
            return batch == null ? 0 : batch.maxCrafts();
        } catch (ArithmeticException | IllegalArgumentException error) { return 0; }
    }

    /** Report missing prerequisites even when the CPU still owns the rejected delivery. */
    public boolean hasMissingCatalysts() {
        var controller = assembly.getController();
        if (controller == null) return false;
        for (var pattern : patterns) {
            try {
                var recipe = MatterFabricationBatch.match(controller, pattern, unitInputs(pattern), 1);
                if (recipe != null && !controller.hasCatalysts(recipe.value())) return true;
            } catch (ArithmeticException | IllegalArgumentException ignored) { }
        }
        return false;
    }

    private boolean canDispatchBatch() {
        var level = assembly.getLevel();
        return level != null && !level.isClientSide() && level.getServer() != null
                && level.getServer().isSameThread() && !assembly.isRemoved()
                && assembly.isOperational() && (!isBlocking() || !assembly.getBuffer().hasContents());
    }

    /** Checked snapshots avoid KeyCounter's saturating arithmetic at the admission boundary. */
    public static Map<AEKey, Long> batchInputs(KeyCounter[] counters) {
        if (counters == null) throw new IllegalArgumentException("Missing batch inputs");
        var result = new LinkedHashMap<AEKey, Long>();
        for (var counter : counters) {
            if (counter == null) throw new IllegalArgumentException("Missing input slot");
            for (var entry : counter) {
                if (entry.getKey() == null || entry.getLongValue() <= 0) throw new IllegalArgumentException("Invalid batch input");
                result.merge(entry.getKey(), entry.getLongValue(), Math::addExact);
            }
        }
        return result;
    }

    public static Map<AEKey, Long> batchInputs(List<appeng.api.stacks.GenericStack> stacks) {
        var result = new LinkedHashMap<AEKey, Long>();
        for (var stack : stacks) {
            if (stack == null || stack.what() == null || stack.amount() <= 0) throw new IllegalArgumentException("Invalid batch stack");
            result.merge(stack.what(), stack.amount(), Math::addExact);
        }
        return result;
    }

    public final class CountedBatch {
        private final IPatternDetails pattern;
        private final long multiplier, limit;
        private final Map<AEKey, Long> unitInputs, unitOutputs;
        private final MatterFabricationBlockEntity controller;
        private boolean used;

        private CountedBatch(IPatternDetails pattern, long multiplier, Map<AEKey, Long> unitInputs,
                Map<AEKey, Long> unitOutputs, long limit, MatterFabricationBlockEntity controller) {
            this.pattern = pattern;
            this.multiplier = multiplier;
            this.unitInputs = unitInputs;
            this.unitOutputs = Map.copyOf(unitOutputs);
            this.limit = limit;
            this.controller = controller;
        }

        public long maxCrafts() { return limit; }

        private boolean matches(IPatternDetails candidate) {
            var normalized = normalizeSmartPattern(candidate);
            return normalized.crafts() == multiplier && pattern.equals(registeredPattern(normalized.pattern()));
        }

        /** Accepts the full batch vector; ownership transfers only after durable enqueue succeeds. */
        public boolean commit(Map<AEKey, Long> totalInputs, Map<AEKey, Long> totalOutputs, long crafts) {
            return commit(totalInputs, totalOutputs, crafts,
                    com.atir.molecularmanipulator.crafting.MatterCraftingJobContext.currentJobId());
        }

        public boolean commit(Map<AEKey, Long> totalInputs, Map<AEKey, Long> totalOutputs, long crafts,
                java.util.UUID craftingId) {
            if (used) return false;
            used = true;
            try {
                return crafts > 0 && crafts <= limit && canDispatchBatch()
                        && assembly.getController() == controller && patternSet.contains(pattern)
                        && MatterPatternBuffer.scaled(unitInputs, crafts).equals(totalInputs)
                        && MatterPatternBuffer.scaled(unitOutputs, crafts).equals(totalOutputs)
                        && assembly.getBuffer().enqueue(pattern, totalInputs, Math.multiplyExact(crafts, multiplier), craftingId);
            } catch (ArithmeticException | IllegalArgumentException error) { return false; }
        }

        /**
         * Native exact dispatch has already reserved this preparation's input vector.
         * Materialize that complete vector once; never narrow a caller's BigInteger totals.
         * The durable queue and each expected output amount must fit the advertised long limit.
         */
        public boolean commitReserved(long crafts, java.util.UUID craftingId) {
            try {
                return commit(MatterPatternBuffer.scaled(unitInputs, crafts),
                        MatterPatternBuffer.scaled(unitOutputs, crafts), crafts, craftingId);
            } catch (ArithmeticException | IllegalArgumentException error) { return false; }
        }

        /** Accepts a reusable single-operation template. Never clear that template. */
        public boolean commitPrototype(KeyCounter[] prototype, long crafts) {
            try {
                var actual = batchInputs(prototype);
                if (!actual.equals(unitInputs)) return false;
                return commit(MatterPatternBuffer.scaled(actual, crafts),
                        MatterPatternBuffer.scaled(unitOutputs, crafts), crafts);
            } catch (ArithmeticException | IllegalArgumentException error) { return false; }
        }
    }
}
