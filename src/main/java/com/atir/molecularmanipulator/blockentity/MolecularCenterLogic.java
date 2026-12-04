package com.atir.molecularmanipulator.blockentity;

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

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class MolecularCenterLogic extends PatternProviderLogic implements MolecularBatchCraftingProvider {
    static final List<ItemDefinition<Item>> PATTERN_TYPES = List.of(
            AEItems.CRAFTING_PATTERN, AEItems.SMITHING_TABLE_PATTERN, AEItems.STONECUTTING_PATTERN);
    private final MolecularCenterBlockEntity machine;
    private final IManagedGridNode node;
    private final AppEngInternalInventory fullPatternInventory;
    private final List<IPatternDetails> availablePatterns = new ArrayList<>();
    private final Set<IPatternDetails> availablePatternSet = new HashSet<>();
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
        if (!machine.isOperational() || !availablePatternSet.contains(patternDetails)) {
            return false;
        }
        var context = MolecularBatchDispatchContext.current(patternDetails, inputHolder);
        if (context != null && context.requiresReusableProof() && (rebuildScheduled || isBlocking())) return false;
        return machine.acceptPattern(patternDetails, inputHolder);
    }

    @Override
    public boolean isBusy() {
        return machine.hasActiveReusableBatch()
                || machine.getRemainingAssemblerBudget() <= 0 || super.isBusy();
    }

    @Override
    public boolean molecularmanipulator$supportsBatching(IPatternDetails patternDetails) {
        return machine.isOperational() && !machine.hasActiveReusableBatch()
                && machine.getRemainingAssemblerBudget() > 0
                && availablePatternSet.contains(patternDetails)
                && patternDetails instanceof IMolecularAssemblerSupportedPattern;
    }

    @Override
    public long molecularmanipulator$getBatchLimit(IPatternDetails patternDetails) {
        return machine.getRemainingAssemblerBudget();
    }

    @Override
    public long molecularmanipulator$getBatchLimit(IPatternDetails patternDetails, KeyCounter unitOutputs) {
        return availablePatternSet.contains(patternDetails)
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
        availablePatterns.clear();
        availablePatternSet.clear();
        if (!machine.isFormed()) {
            ICraftingProvider.requestUpdate(node);
            return;
        }
        Level level = machine.getLevel();
        if (level != null) {
            int activeSlots = Math.min(ModConfig.activePatternSlots(), fullPatternInventory.size());
            for (int slot = 0; slot < activeSlots; slot++) {
                var stack = fullPatternInventory.getStackInSlot(slot);
                if (!isSupportedPattern(stack)) {
                    continue;
                }
                var details = PatternDetailsHelper.decodePattern(stack, level);
                if (details instanceof IMolecularAssemblerSupportedPattern) {
                    availablePatterns.add(details);
                    availablePatternSet.add(details);
                }
            }
        }
        ICraftingProvider.requestUpdate(node);
    }

    @Override
    public List<IPatternDetails> getAvailablePatterns() {
        return Collections.unmodifiableList(availablePatterns);
    }

    @Override
    public void onChangeInventory(AppEngInternalInventory inventory, int slot) {
        if (inventory == fullPatternInventory) {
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
                updatePatterns();
            }
        })) {
            rebuildScheduled = false;
        }
    }
}
