package com.atir.molecularmanipulator.blockentity;

import com.atir.molecularmanipulator.util.TagIo;
import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.util.inv.AppEngInternalInventory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** A retired slot may be saved again before its first server tick, especially during deployment. */
final class LegacyQuantumRecovery {
    private static final String PENDING = "pending_quantum_recovery";

    private LegacyQuantumRecovery() {}

    static ItemStack load(CompoundTag tag, String legacy, HolderLookup.Provider registries) {
        if (tag.contains(PENDING)) return MachineData.loadStack(registries, tag.getCompoundOrEmpty(PENDING));
        if (!tag.contains(legacy)) return ItemStack.EMPTY;
        var inventory = new AppEngInternalInventory(1);
        inventory.readFromNBT(TagIo.input(registries, tag), legacy);
        return inventory.getStackInSlot(0).copy();
    }

    static void save(CompoundTag tag, String legacy, HolderLookup.Provider registries, ItemStack stack) {
        tag.remove(legacy);
        if (stack.isEmpty()) tag.remove(PENDING);
        else tag.put(PENDING, MachineData.saveStack(registries, stack));
    }

    static void deliver(ItemStack stack, @Nullable IGrid grid, IActionSource source, Level level, BlockPos pos) {
        if (stack.isEmpty()) return;
        var key = AEItemKey.of(stack);
        if (grid != null && key != null) {
            long inserted = grid.getStorageService().getInventory().insert(key, stack.getCount(), Actionable.MODULATE, source);
            stack.shrink(Math.clamp(inserted, 0, stack.getCount()));
        }
        if (stack.isEmpty()) return;
        // A cancelled entity spawn leaves the original stack available for retry.
        var drop = new ItemEntity(level, pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5, stack.copy());
        drop.setDefaultPickUpDelay();
        if (level.addFreshEntity(drop)) stack.setCount(0);
    }
}
