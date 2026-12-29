package com.atir.molecularmanipulator.blockentity;

import net.minecraft.nbt.CompoundTag;
import com.atir.molecularmanipulator.util.TagIo;
import net.minecraft.core.UUIDUtil;
import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.*;
import appeng.me.helpers.MachineSource;
import com.atir.molecularmanipulator.crafting.MatterCraftingJobContext;
import com.atir.molecularmanipulator.crafting.MatterFabricationRecipe;
import com.atir.molecularmanipulator.crafting.MatterRecipeIndex;
import com.atir.molecularmanipulator.crafting.MolecularBatchCancellationData;
import com.atir.molecularmanipulator.integration.ae2.AEKeyTransferScheduler;
import com.atir.molecularmanipulator.research.MatterResearchApi;
import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.RecipeHolder;

/** Job- and pattern-isolated input queues and an independent, long-valued output cache. */
public final class MatterPatternBuffer {
    private static final int VERSION = 2;
    private static final int MAX_CHECKS = 16;
    private final Map<AEItemKey, Map<AEKey, Long>> patternOutputs = new HashMap<>();
    private MatterRecipeIndex outputIndex;
    private Object cancellationRevision;
    private long catalystRevision;
    private int cursor;
    private int passEnd;
    private long retryAt = Long.MIN_VALUE;
    private MatterFabricationBatch.Update blocked;
    private final MatterFabricationPatternAssemblyBlockEntity assembly;
    private final List<QueuedWork> queued = new ArrayList<>();
    // Derived from the queued recipes, never persisted as a second copy of their materials.
    private final Object2LongLinkedOpenHashMap<AEKey> inputs = new Object2LongLinkedOpenHashMap<>();
    private final Object2LongLinkedOpenHashMap<AEKey> refunds = new Object2LongLinkedOpenHashMap<>();
    private final Object2LongLinkedOpenHashMap<AEKey> outputs = new Object2LongLinkedOpenHashMap<>();
    private final MatterOutputStaging stagedOutputs = new MatterOutputStaging();
    private boolean flushing;
    private final MatterFabricationBatch active = new MatterFabricationBatch();
    private UUID activeCraftingId;
    private final AEKeyTransferScheduler outputTransfer = new AEKeyTransferScheduler();
    private final AEKeyTransferScheduler refundTransfer = new AEKeyTransferScheduler();
    private CompoundTag unavailable;
    private boolean reconcilePatterns = true;
    private boolean refundFirst;

    MatterPatternBuffer(MatterFabricationPatternAssemblyBlockEntity assembly) { this.assembly = assembly; }

    public boolean hasContents() { return !queued.isEmpty() || !refunds.isEmpty() || !outputs.isEmpty() || !stagedOutputs.isEmpty() || active.hasWork() || unavailable != null; }
    public boolean hasQueuedInputs() { return !queued.isEmpty() || !refunds.isEmpty(); }
    public boolean isProcessing() { return active.hasWork(); }
    public boolean isUnavailable() { return unavailable != null || active.unavailable(); }
    public int queuedPatterns() { return queued.size(); }
    void patternsChanged() {
        reconcilePatterns = true;
        resetSearch();
    }

    private void resetSearch() {
        cursor = 0;
        blocked = null;
        outputIndex = null;
        patternOutputs.clear();
        retryAt = Long.MIN_VALUE;
    }

    long capacity(IPatternDetails pattern, Map<AEKey, Long> unitInputs) {
        if (isUnavailable() || !assembly.isOperational() || unitInputs.isEmpty()) return 0;
        var controller = assembly.getController();
        var recipe = MatterFabricationBatch.match(controller, pattern, unitInputs, 1);
        if (recipe == null || !controller.hasCatalysts(recipe.value())) return 0;
        long limit = Long.MAX_VALUE;
        for (var entry : unitInputs.entrySet()) {
            if (entry.getKey() == null || entry.getValue() <= 0) return 0;
            long stored = Math.addExact(Math.addExact(inputs.getLong(entry.getKey()), refunds.getLong(entry.getKey())), active.storedInputAmount(entry.getKey()));
            limit = Math.min(limit, (Long.MAX_VALUE - stored) / entry.getValue());
        }
        limit = Math.min(limit, MatterFabricationBatch.inputCapacity(recipe.value()));
        // A single AE delivery must also be representable by GenericStack's long amount.
        for (var entry : MatterFabricationBatch.patternOutputs(pattern).entrySet()) {
            if (entry.getKey() == null || entry.getValue() <= 0) return 0;
            limit = Math.min(limit, Long.MAX_VALUE / entry.getValue());
        }
        return limit;
    }

    boolean enqueue(IPatternDetails pattern, Map<AEKey, Long> supplied, long crafts) {
        return enqueue(pattern, supplied, crafts, MatterCraftingJobContext.currentJobId());
    }

    boolean enqueue(IPatternDetails pattern, Map<AEKey, Long> supplied, long crafts, UUID craftingId) {
        QueuedWork merge = null;
        AEItemKey definition;
        Identifier recipeId;
        try {
            if (crafts <= 0 || isUnavailable() || !assembly.isOperational() || supplied.isEmpty()) return false;
            if (MolecularBatchCancellationData.isCanceled(assembly.getLevel(), craftingId)) return false;
            var controller = assembly.getController();
            var candidates = MatterFabricationBatch.candidates(controller, pattern);
            var recipe = MatterFabricationBatch.match(controller, candidates, supplied, crafts);
            if (recipe == null || !controller.hasCatalysts(recipe.value())) return false;
            for (var entry : supplied.entrySet()) {
                if (entry.getKey() == null || entry.getValue() <= 0) return false;
                long stored = Math.addExact(Math.addExact(inputs.getLong(entry.getKey()), refunds.getLong(entry.getKey())), active.storedInputAmount(entry.getKey()));
                if (entry.getValue() > Long.MAX_VALUE - stored) return false;
            }
            definition = pattern.getDefinition();
            recipeId = recipe.id().identifier();
            for (var work : queued) {
                if (!work.canMerge(definition, recipeId, craftingId, crafts)) continue;
                var existing = MatterFabricationBatch.match(controller, candidates, work.inputs, work.crafts);
                if (existing == null || !existing.id().identifier().equals(work.recipe)) continue;
                long total = crafts + work.crafts;
                if (total > MatterFabricationBatch.inputCapacity(recipe.value())) continue;
                merge = work; break;
            }
        } catch (ArithmeticException error) { return false; }
        // Validation and all overflow checks finish before the queue acquires these materials.
        if (merge == null) queued.add(new QueuedWork(definition, recipeId, crafts, supplied, craftingId));
        else { merge.crafts += crafts; merge(merge.inputs, supplied); }
        supplied.forEach(inputs::addTo);
        retryAt = Long.MIN_VALUE;
        try {
            changed();
        } catch (RuntimeException error) {
            com.atir.molecularmanipulator.diagnostics.RateLimitedLog.warn(
                    "Matter pattern buffer dirty-state update failed after ownership committed at {}",
                    assembly.getBlockPos(), error);
        }
        return true;
    }

    /** Called by one controller, at most once per controller tick. */
    MatterFabricationBatch.Update process(MatterFabricationBlockEntity controller) {
        if (queued.isEmpty() && !active.hasWork()) return null;
        reconcileCancellations();
        if (isUnavailable() || !assembly.isOperational() || assembly.getController() != controller) return null;
        reconcile();
        MatterFabricationBatch.Update waiting = null;
        if (!active.hasWork()) {
            if (queued.isEmpty()) return null;
            var index = MatterRecipeIndex.get(controller.getLevel());
            if (outputIndex != index) {
                resetSearch();
                outputIndex = index;
            }
            long now = controller.getLevel().getGameTime();
            if (now < retryAt && retryAt - now <= 5 && catalystRevision == controller.catalystRevision()) return blocked;
            if (cursor == 0) {
                blocked = null;
                // New arrivals must not keep extending a pass and starving its earlier jobs.
                passEnd = queued.size();
            }
            int end = Math.min(cursor + MAX_CHECKS, passEnd);
            while (cursor < end) {
                var work = queued.get(cursor++);
                var unitOutputs = patternOutputs.computeIfAbsent(work.pattern, key -> {
                    var pattern = PatternDetailsHelper.decodePattern(key.toStack(), controller.getLevel());
                    return pattern == null ? null : MatterFabricationBatch.patternOutputs(pattern);
                });
                if (unitOutputs == null) continue;
                var recipe = index.fabrication(work.recipe);
                // The original branch keeps its admission even if a shared grant has expired.
                boolean valid = recipe != null && MatterFabricationBatch.outputs(recipe.value()).equals(unitOutputs)
                        && MatterFabricationBatch.validInputs(recipe.value(), work.inputs, work.crafts);
                long count = valid ? Math.min(work.crafts, active.capacity(controller, recipe, Map.of())) : 0;
                if (count == 0) {
                    var alternative = runnableAlternative(controller, unitOutputs, work);
                    if (alternative != null) {
                        recipe = alternative;
                        count = Math.min(work.crafts, active.capacity(controller, recipe, Map.of()));
                    } else if (!valid) {
                        continue;
                    }
                }
                if (!controller.hasCatalysts(recipe.value())) {
                    waiting = new MatterFabricationBatch.Update(MatterFabricationBlockEntity.ProcessingState.WAITING_CATALYST, 0, 0, 0, false);
                    continue;
                }
                if (count <= 0) { waiting = new MatterFabricationBatch.Update(MatterFabricationBlockEntity.ProcessingState.WAITING_POWER, 0, 0, 0, false); continue; }
                for (var output : unitOutputs.entrySet()) count = Math.min(count, (Long.MAX_VALUE - stagedOutputs.storedAmount(outputs, output.getKey())) / output.getValue());
                if (count <= 0) { waiting = new MatterFabricationBatch.Update(MatterFabricationBlockEntity.ProcessingState.OUTPUT_BLOCKED, 0, 0, 0, false); continue; }
                var supplied = MatterFabricationBatch.takeInputs(recipe.value(), work.inputs, work.crafts, count);
                if (supplied == null) continue;
                if (!active.acceptAdmitted(controller, recipe, supplied, count, scaled(unitOutputs, count))) continue;
                activeCraftingId = work.craftingId;
                queued.remove(cursor - 1);
                cursor = 0;
                work.crafts -= count;
                supplied.forEach((item, amount) -> {
                    long left = work.inputs.get(item) - amount;
                    if (left == 0) work.inputs.remove(item); else work.inputs.put(item, left);
                });
                if (work.crafts > 0) queued.add(work);
                if (queued.isEmpty()) resetSearch();
                supplied.forEach((item, amount) -> subtract(inputs, item, amount));
                changed();
                break;
            }
            if (!active.hasWork()) {
                if (waiting != null) blocked = waiting;
                if (cursor >= passEnd) {
                    cursor = 0;
                    // A full unsuccessful pass may sleep; new jobs and catalyst changes wake it up.
                    catalystRevision = controller.catalystRevision();
                    retryAt = queued.size() == passEnd ? now + 5 : Long.MIN_VALUE;
                }
                return blocked;
            }
            blocked = null;
            retryAt = Long.MIN_VALUE;
        }
        var update = active.tick(controller, this::storeOutput);
        if (!active.hasWork()) activeCraftingId = null;
        changed();
        flushToNetwork();
        return update;
    }

    // Only an unstarted slice may switch. A different ID needs its own live permission,
    // and must consume the entire reservation for exactly the same number of crafts.
    static RecipeHolder<MatterFabricationRecipe> runnableAlternative(MatterFabricationBlockEntity controller,
            Map<AEKey, Long> unitOutputs, QueuedWork work) {
        for (var candidate : MatterRecipeIndex.get(controller.getLevel()).candidates(unitOutputs)) {
            if (candidate.id().identifier().equals(work.recipe)) continue;
            var recipe = candidate.value();
            if (MatterFabricationBatch.validInputs(recipe, work.inputs, work.crafts)
                    && MatterResearchApi.canUseRecipe(controller, candidate) && controller.hasCatalysts(recipe)
                    && MatterFabricationBatch.powerCapacity(controller, recipe.aePerTick(), 1) > 0) return candidate;
        }
        return null;
    }

    private long storeOutput(AEKey key, long amount) {
        return stagedOutputs.store(outputs, key, amount, assembly.getLevel().getGameTime());
    }

    void serverTick() { reconcileCancellations(); reconcile(); flushToNetwork(); }

    private void reconcileCancellations() {
        if (queued.isEmpty() && activeCraftingId == null) return;
        var revision = MolecularBatchCancellationData.revision(assembly.getLevel());
        if (revision != null && cancellationRevision == revision) return;
        refundCanceledInputs(id -> MolecularBatchCancellationData.isCanceled(assembly.getLevel(), id));
        cancellationRevision = revision;
    }

    /** Transfer only this job's remaining ownership, never another job with the same pattern/key. */
    boolean refundCanceledInputs(java.util.function.Predicate<UUID> canceled) {
        if (isUnavailable()) return false;
        boolean refunded = false;
        for (var iterator = queued.iterator(); iterator.hasNext();) {
            var work = iterator.next();
            if (work.craftingId == null || !canceled.test(work.craftingId)) continue;
            work.inputs.forEach((key, amount) -> {
                subtract(inputs, key, amount);
                refunds.put(key, Math.addExact(refunds.getLong(key), amount));
            });
            iterator.remove();
            refunded = true;
        }
        if (activeCraftingId != null && canceled.test(activeCraftingId)) {
            // Progress spends energy, but material consumption happens only at batch completion.
            // Completed products/output debt are not inputs and must never be refunded twice.
            active.cancelInputs().forEach((key, amount) ->
                    refunds.put(key, Math.addExact(refunds.getLong(key), amount)));
            activeCraftingId = null;
            refunded = true;
        }
        if (refunded) { resetSearch(); changed(); }
        return refunded;
    }

    public boolean waitingForCatalyst() {
        if (queued.isEmpty() && !active.hasWork()) return false;
        var controller = assembly.getController();
        if (controller == null) return false;
        if (active.waitingForCatalyst(controller)) return true;
        if (queued.isEmpty()) return false;
        var index = MatterRecipeIndex.get(controller.getLevel());
        for (var work : queued) {
            var recipe = index.fabrication(work.recipe);
            if (recipe != null && !controller.hasCatalysts(recipe.value())) return true;
        }
        return false;
    }

    private void reconcile() {
        if (!reconcilePatterns || isUnavailable()) return;
        reconcilePatterns = false;
        var definitions = assembly.getLogic().patternDefinitions();
        for (var iterator = queued.iterator(); iterator.hasNext();) {
            var work = iterator.next();
            if (!definitions.contains(work.pattern)) {
                work.inputs.forEach((key, amount) -> {
                    subtract(inputs, key, amount);
                    refunds.addTo(key, amount);
                });
                iterator.remove();
                changed();
            }
        }
    }

    /** Unstarted inputs only; active work retains ownership of already consumed materials. */
    public void refundQueuedInputs() {
        if (isUnavailable()) return;
        inputs.forEach(refunds::addTo);
        queued.clear(); inputs.clear(); resetSearch(); changed(); flushToNetwork();
    }

    private void flushToNetwork() {
        if (refunds.isEmpty() && outputs.isEmpty() && stagedOutputs.isEmpty()) return;
        var node = assembly.getMainNode();
        if (flushing || !node.isActive() || isUnavailable()) return;
        flushing = true;
        try {
            stagedOutputs.release(outputs, assembly.getLevel().getGameTime());
            if (refunds.isEmpty() && outputs.isEmpty()) return;
            flushToNetwork(node.getGrid().getStorageService().getInventory());
        } finally {
            flushing = false;
        }
    }

    private void flushToNetwork(appeng.api.storage.MEStorage storage) {
        var source = new MachineSource(assembly);
        var budget = AEKeyTransferScheduler.defaultBudget();
        AEKeyTransferScheduler.Inserter insert = (key, amount) -> storage.insert(key, amount, Actionable.MODULATE, source);
        boolean changed;
        // Neither refunds nor finished products can permanently starve the other.
        if (refundFirst) {
            changed = refundTransfer.flush(refunds, budget, insert).changed();
            changed |= outputTransfer.flush(outputs, budget, insert).changed();
        } else {
            changed = outputTransfer.flush(outputs, budget, insert).changed();
            changed |= refundTransfer.flush(refunds, budget, insert).changed();
        }
        refundFirst = !refundFirst;
        if (changed) changed();
    }

    public List<GenericStack> contents(boolean output) {
        var view = new LinkedHashMap<AEKey, Long>();
        if (output) { outputs.forEach(view::put); stagedOutputs.addTo(view); merge(view, active.storedOutputs()); }
        else { inputs.forEach(view::put); merge(view, refunds); merge(view, active.storedInputs()); }
        return view.entrySet().stream().map(e -> new GenericStack(e.getKey(), e.getValue())).toList();
    }

    void save(CompoundTag parent, HolderLookup.Provider registries) {
        if (unavailable != null) { parent.put("fabrication_pattern_buffer", unavailable.copy()); return; }
        var tag = new CompoundTag(); tag.putInt("version", VERSION);
        var jobs = new ListTag();
        queued.forEach(work -> {
            var job = new CompoundTag(); job.put("pattern", TagIo.writeStack(registries, new GenericStack(work.pattern, 1)));
            job.putString("recipe", work.recipe.toString());
            if (work.craftingId != null) job.store("crafting_id", UUIDUtil.CODEC, work.craftingId);
            job.putLong("crafts", work.crafts); job.put("inputs", writeAmounts(work.inputs, registries)); jobs.add(job);
        });
        tag.put("queued", jobs); tag.put("refunds", writeAmounts(refunds, registries)); tag.put("outputs", writeAmounts(storedOutputs(), registries));
        if (active.hasWork()) tag.put("active", active.save(registries));
        if (active.hasWork() && activeCraftingId != null) tag.store("active_crafting_id", UUIDUtil.CODEC, activeCraftingId);
        parent.put("fabrication_pattern_buffer", tag);
    }

    void load(CompoundTag parent, HolderLookup.Provider registries) {
        clear();
        if (!(parent.get("fabrication_pattern_buffer") instanceof CompoundTag)) return;
        var tag = parent.getCompoundOrEmpty("fabrication_pattern_buffer");
        try {
            int version = tag.getIntOr("version", 0);
            if (version != 1 && version != VERSION) throw new IllegalArgumentException("Unsupported buffer version");
            for (var value : tag.getListOrEmpty("queued")) {
                var job = (CompoundTag) value; var definition = GenericStack.readTag(TagIo.input(registries, job.getCompoundOrEmpty("pattern")));
                if (definition == null || !(definition.what() instanceof AEItemKey pattern)) throw new IllegalArgumentException("Missing buffered pattern");
                long crafts = job.getLongOr("crafts", 0L); var supplied = readAmounts(job.getListOrEmpty("inputs"), registries);
                var recipe = Identifier.tryParse(job.getStringOr("recipe", ""));
                if (crafts <= 0 || supplied.isEmpty() || recipe == null || recipe.getPath().isEmpty()) throw new IllegalArgumentException("Invalid buffered inputs");
                // Version 1 had no job IDs. Preserve those inputs; never guess ownership from a pattern.
                queued.add(new QueuedWork(pattern, recipe, crafts, supplied, readCraftingId(job, "crafting_id")));
                supplied.forEach((item, amount) -> inputs.put(item, Math.addExact(inputs.getLong(item), amount)));
            }
            refunds.putAll(readAmounts(tag.getListOrEmpty("refunds"), registries));
            stagedOutputs.restore(readAmounts(tag.getListOrEmpty("outputs"), registries));
            active.load(tag.getCompoundOrEmpty("active"), registries);
            activeCraftingId = readCraftingId(tag, "active_crafting_id");
            contents(false); contents(true); // Validate totals across queued, refunded and active ownership.
        } catch (RuntimeException error) {
            clear(); unavailable = tag.copy();
            com.atir.molecularmanipulator.diagnostics.RateLimitedLog.warn("Preserving unavailable pattern buffer at {}: {}", assembly.getBlockPos(), error.getMessage());
        }
        reconcilePatterns = true;
    }

    private Map<AEKey, Long> storedOutputs() {
        var amounts = new LinkedHashMap<AEKey, Long>();
        outputs.forEach(amounts::put);
        stagedOutputs.addTo(amounts);
        return amounts;
    }

    void clear() {
        queued.clear(); inputs.clear(); refunds.clear(); outputs.clear(); stagedOutputs.clear(); active.clear();
        activeCraftingId = null; unavailable = null; cancellationRevision = null;
        patternsChanged();
    }
    private void changed() { assembly.saveChanges(); }
    private static void subtract(Object2LongLinkedOpenHashMap<AEKey> map, AEKey key, long amount) {
        long left = map.getLong(key) - amount;
        if (left == 0) map.removeLong(key); else if (left > 0) map.put(key, left); else throw new IllegalStateException("Buffered input underflow");
    }
    static Map<AEKey, Long> scaled(Map<AEKey, Long> values, long count) {
        var result = new LinkedHashMap<AEKey, Long>(); values.forEach((key, amount) -> result.put(key, Math.multiplyExact(amount, count))); return result;
    }
    private static void merge(Map<AEKey, Long> target, Map<AEKey, Long> source) { source.forEach((key, amount) -> target.merge(key, amount, Math::addExact)); }
    private static ListTag writeAmounts(Map<AEKey, Long> values, HolderLookup.Provider registries) {
        var list = new ListTag(); values.forEach((key, amount) -> list.add(TagIo.writeStack(registries, new GenericStack(key, amount)))); return list;
    }
    private static Map<AEKey, Long> readAmounts(ListTag values, HolderLookup.Provider registries) {
        var result = new LinkedHashMap<AEKey, Long>();
        for (var value : values) {
            var stack = GenericStack.readTag(TagIo.input(registries, (CompoundTag) value));
            if (stack == null || stack.amount() <= 0) throw new IllegalArgumentException("Invalid buffered resource");
            result.merge(stack.what(), stack.amount(), Math::addExact);
        }
        return result;
    }
    private static UUID readCraftingId(CompoundTag tag, String key) {
        if (!tag.contains(key)) return null;
        return tag.read(key, UUIDUtil.CODEC).orElseThrow(() -> new IllegalArgumentException("Invalid buffered crafting job ID"));
    }

    static final class QueuedWork {
        private final AEItemKey pattern;
        private final Identifier recipe;
        private final Map<AEKey, Long> inputs;
        private final UUID craftingId;
        private long crafts;
        QueuedWork(AEItemKey pattern, Identifier recipe, long crafts, Map<AEKey, Long> inputs, UUID craftingId) {
            this.pattern = pattern; this.recipe = recipe; this.crafts = crafts; this.inputs = new LinkedHashMap<>(inputs);
            this.craftingId = craftingId;
        }
        boolean canMerge(AEItemKey pattern, Identifier recipe, UUID craftingId, long crafts) {
            return this.pattern.equals(pattern) && this.recipe.equals(recipe)
                    && Objects.equals(this.craftingId, craftingId) && crafts <= Long.MAX_VALUE - this.crafts;
        }
    }
}
