package com.atir.molecularmanipulator.blockentity;

import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import com.atir.molecularmanipulator.registry.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class MolecularCenterCrystalBlockEntity extends BlockEntity {
    private ListTag patterns = new ListTag();
    private long patternRevision;

    public MolecularCenterCrystalBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.MOLECULAR_CENTER_CRYSTAL_BE.get(), pos, state);
    }

    public ListTag patterns() {
        return patterns;
    }

    public void setPatterns(ListTag patterns) {
        if (this.patterns.equals(patterns) || patterns == null && this.patterns.isEmpty()) return;
        this.patterns = patterns == null ? new ListTag() : patterns.copy();
        patternRevision++;
        setChanged();
    }

    public long patternRevision() {
        return patternRevision;
    }

    /** Update only the changed slot, before a same-tick save or crystal drop. */
    public void setPattern(int slot, ItemStack stack, HolderLookup.Provider registries) {
        CompoundTag saved = null;
        if (!stack.isEmpty()) {
            saved = MachineData.saveStack(registries, stack);
            saved.putInt("Slot", slot);
        }
        for (int i = 0; i < patterns.size(); i++) {
            if (patterns.getCompoundOrEmpty(i).getIntOr("Slot", 0) != slot) continue;
            if (saved == null) patterns.remove(i);
            else {
                if (saved.equals(patterns.getCompoundOrEmpty(i))) return;
                patterns.set(i, saved);
            }
            patternRevision++;
            setChanged();
            return;
        }
        if (saved != null) {
            patterns.add(saved);
            patternRevision++;
            setChanged();
        }
    }

    public ItemStack createDrop() {
        var stack = new ItemStack(ModContent.MOLECULAR_CENTER_COIL_ITEM.get());
        if (patterns.isEmpty()) return stack;
        var tag = com.atir.molecularmanipulator.util.TagIo.output(level != null ? level.registryAccess() : net.minecraft.core.RegistryAccess.EMPTY);
        saveAdditional(tag);
        BlockItem.setBlockEntityData(stack, getType(), tag);
        return stack;
    }

    public static ListTag patternsFromItem(ItemStack stack) {
        var data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (data == null) return new ListTag();
        var tag = data.copyTagWithoutId();
        return tag.get(MolecularCenterPatternShards.PATTERNS_TAG) instanceof ListTag
                ? tag.getListOrEmpty(MolecularCenterPatternShards.PATTERNS_TAG).copy()
                : new ListTag();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        var tag = new CompoundTag();
        if (!patterns.isEmpty()) tag.put(MolecularCenterPatternShards.PATTERNS_TAG, patterns.copy());
        output.store(tag);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        var tag = MachineData.read(input);
        super.loadAdditional(input);
        patterns = tag.get(MolecularCenterPatternShards.PATTERNS_TAG) instanceof ListTag
                ? tag.getListOrEmpty(MolecularCenterPatternShards.PATTERNS_TAG).copy()
                : new ListTag();
        patternRevision++;
    }
}
