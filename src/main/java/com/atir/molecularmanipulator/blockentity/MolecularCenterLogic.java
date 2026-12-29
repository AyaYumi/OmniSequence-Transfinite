package com.atir.molecularmanipulator.blockentity;

import com.atir.molecularmanipulator.crafting.PatternRecipeReloads;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.ItemDefinition;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.filter.IAEItemFilter;
import com.atir.molecularmanipulator.config.ModConfig;
import com.atir.molecularmanipulator.crafting.MolecularBatchDispatchContext;
import com.atir.molecularmanipulator.crafting.MolecularReusableBatchPlan;
import com.atir.molecularmanipulator.crafting.PatternUploadIndex;
import com.atir.molecularmanipulator.integration.ae2.MolecularBatchCraftingProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.UUID;

public final class MolecularCenterLogic extends PatternProviderLogic implements MolecularBatchCraftingProvider {
    static final List<ItemDefinition<Item>> PATTERN_TYPES = List.of(
            AEItems.CRAFTING_PATTERN, AEItems.SMITHING_TABLE_PATTERN, AEItems.STONECUTTING_PATTERN);
    private final MolecularCenterBlockEntity machine;
    private final IManagedGridNode node;
    private final AppEngInternalInventory fullPatternInventory;
    private final PatternSlotIndex<IPatternDetails> patterns = new PatternSlotIndex<>();
    private boolean rebuildScheduled;
    private int patternRevision;
    private final PatternUploadIndex uploadIndex = new PatternUploadIndex();

    MolecularCenterLogic(MolecularCenterBlockEntity machine) {
        super(machine.getMainNode(), machine, MolecularCenterBlockEntity.MAX_PATTERN_SLOTS);
        this.machine = machine;
        this.node = machine.getMainNode();
        this.fullPatternInventory = (AppEngInternalInventory) super.getPatternInv();
        this.fullPatternInventory.setFilter(new IAEItemFilter() {
            @Override
            public boolean allowInsert(appeng.api.inventories.InternalInventory inventory, int slot,
                    ItemStack stack) {
                return isSupportedPattern(stack);
            }
        });
    }

    public AppEngInternalInventory getFullPatternInventory() {
        return fullPatternInventory;
    }

    public boolean containsUploadPattern(ItemStack pattern) {
        return uploadIndex.contains(fullPatternInventory, ModConfig.activePatternSlots(), pattern);
    }

    public int firstUploadSlot() {
        return uploadIndex.firstEmptySlot(fullPatternInventory, ModConfig.activePatternSlots());
    }

    public void invalidateUploadIndex() {
        uploadIndex.invalidate();
        patterns.invalidate();
    }

    /**
     * Monotonically changing client hint used to invalidate the lightweight
     * pattern-search index. It is intentionally not persisted.
     */
    public int getPatternRevision() {
        return patternRevision;
    }

    public static boolean isSupportedPattern(ItemStack stack) {
        for (var type : PATTERN_TYPES) if (type.is(stack)) return PatternDetailsHelper.isEncodedPattern(stack);
        return false;
    }

    @Override
    public boolean pushPattern(IPatternDetails patternDetails, KeyCounter[] inputHolder) {
        if (!machine.isOperational() || !patterns.contains(patternDetails)) {
            return false;
        }
        var context = MolecularBatchDispatchContext.current(patternDetails, inputHolder);
        if (context != null && context.requiresReusableProof() && (rebuildScheduled || isBlocking())) return false;
        return machine.acceptPattern(patternDetails, inputHolder);
    }

    @Override
    public boolean isBusy() {
        return machine.hasActiveBatch()
                || machine.getRemainingAssemblerBudget() <= 0 || super.isBusy();
    }

    @Override
    public boolean molecularmanipulator$supportsBatching(IPatternDetails patternDetails) {
        return machine.isOperational() && !machine.hasActiveBatch()
                && machine.getRemainingAssemblerBudget() > 0
                && patterns.contains(patternDetails)
                && patternDetails instanceof IMolecularAssemblerSupportedPattern;
    }

    @Override
    public long molecularmanipulator$getBatchLimit(IPatternDetails patternDetails) {
        return machine.getDispatchBatchLimit(patternDetails);
    }

    @Override
    public long molecularmanipulator$getBatchLimit(IPatternDetails patternDetails, KeyCounter unitOutputs) {
        return patterns.contains(patternDetails)
                ? machine.getBatchLimit(patternDetails, unitOutputs) : 0;
    }

    @Override
    public boolean molecularmanipulator$supportsReusableBatching(
            IPatternDetails patternDetails) {
        return molecularmanipulator$supportsBatching(patternDetails);
    }

    @Override
    public ReusableValidation molecularmanipulator$validateReusableBatch(
            IPatternDetails pattern, MolecularReusableBatchPlan plan, UUID jobId) {
        if (rebuildScheduled) return ReusableValidation.PENDING;
        return !isBlocking() && molecularmanipulator$supportsReusableBatching(pattern)
                ? machine.validateReusableBatch(pattern, plan, jobId) : ReusableValidation.REJECTED;
    }

    @Override
    public boolean molecularmanipulator$canBufferRefund(IPatternDetails pattern, KeyCounter refund) {
        return machine.canQueueRefunds(refund);
    }

    @Override
    public void molecularmanipulator$flushOutputsAfterCpuAccounting() {
        machine.flushOutputsAfterCpuAccounting();
    }

    @Override
    public void updatePatterns() {
        patterns.invalidate();
        refreshPatterns();
    }

    private void refreshPatterns() {
        Level level = machine.isFormed() ? machine.getLevel() : null;
        int size = level == null ? 0 : Math.min(ModConfig.activePatternSlots(), fullPatternInventory.size());
        patterns.refresh(size, level == null ? null : PatternRecipeReloads.recipes(level), slot -> {
            var stack = fullPatternInventory.getStackInSlot(slot);
            if (!isSupportedPattern(stack)) return null;
            var details = PatternDetailsHelper.decodePattern(stack, level);
            return details instanceof IMolecularAssemblerSupportedPattern ? details : null;
        });
        ICraftingProvider.requestUpdate(node);
    }

    @Override
    public List<IPatternDetails> getAvailablePatterns() {
        return patterns.values();
    }

    @Override
    public void onChangeInventory(AppEngInternalInventory inventory, int slot) {
        if (inventory == fullPatternInventory) {
            patterns.changed(slot);
            uploadIndex.slotChanged(inventory, slot);
            machine.onPatternInventoryChanged(slot);
        }
        patternRevision++;
        saveChanges();
        if (isClientSide() || rebuildScheduled) {
            return;
        }
        rebuildScheduled = true;
        if (!machine.schedulePatternRebuild(() -> {
            rebuildScheduled = false;
            if (!machine.isRemoved()) {
                refreshPatterns();
            }
        })) {
            rebuildScheduled = false;
        }
    }
}
