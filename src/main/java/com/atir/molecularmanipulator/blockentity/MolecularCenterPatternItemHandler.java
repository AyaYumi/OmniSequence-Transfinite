package com.atir.molecularmanipulator.blockentity;

import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.ResourceHandler;
import com.atir.molecularmanipulator.config.ModConfig;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** External automation sees only the configured main pattern library. */
final class MolecularCenterPatternItemHandler implements ResourceHandler<ItemResource> {
    private final MolecularCenterBlockEntity controller;
    private ItemResource[] snapshot = new ItemResource[0];
    private int snapshotRevision = Integer.MIN_VALUE;

    MolecularCenterPatternItemHandler(MolecularCenterBlockEntity controller) {
        this.controller = controller;
    }

    @Override
    public int size() {
        return Math.min(ModConfig.activePatternSlots(), controller.getLogic().getFullPatternInventory().size());
    }

    /**
     * Storage buses poll every exposed slot repeatedly. Keep one immutable view
     * of the pattern library and rebuild it only after the inventory revision
     * changes; this avoids copying/reading every pattern NBT on every poll.
     */
    private void refreshSnapshotIfNeeded() {
        int slots = size();
        int revision = controller.getLogic().getPatternRevision();
        if (snapshot.length == slots && snapshotRevision == revision) return;
        var next = new ItemResource[slots];
        var inventory = controller.getLogic().getFullPatternInventory();
        for (int slot = 0; slot < slots; slot++) {
            var stack = inventory.getStackInSlot(slot);
            next[slot] = ItemResource.of(stack);
        }
        snapshot = next;
        snapshotRevision = revision;
    }

    private boolean available(int slot) {
        return slot >= 0 && slot < size() && controller.canAccessExternalPatterns();
    }

    @Override
    public ItemResource getResource(int slot) {
        if (!available(slot)) return ItemResource.EMPTY;
        // A transaction can see uncommitted changes before the inventory revision advances.
        if (Transaction.getLifecycle() != Transaction.Lifecycle.NONE) {
            return controller.getLogic().getFullPatternInventory().toResourceHandler().getResource(slot);
        }
        refreshSnapshotIfNeeded();
        return snapshot[slot];
    }

    @Override
    public long getAmountAsLong(int slot) {
        return getResource(slot).isEmpty() ? 0 : 1;
    }

    @Override
    public int insert(int slot, ItemResource resource, int amount, TransactionContext tx) {
        if (amount <= 0 || resource.isEmpty() || !MolecularCenterLogic.isSupportedPattern(resource.toStack())) return 0;
        if (!available(slot)) return 0;
        var inventory = controller.getLogic().getFullPatternInventory();
        if (!inventory.getStackInSlot(slot).isEmpty()) return 0;
        if (!controller.isSupportedExternalPattern(resource.toStack()) || !controller.canMutateExternalPatterns()) return 0;
        return inventory.toResourceHandler().insert(slot, resource, 1, tx);
    }

    @Override
    public int extract(int slot, ItemResource resource, int amount, TransactionContext tx) {
        if (!available(slot) || amount <= 0 || !controller.canMutateExternalPatterns()) return 0;
        return controller.getLogic().getFullPatternInventory().toResourceHandler().extract(slot, resource, amount, tx);
    }

    @Override
    public long getCapacityAsLong(int slot, ItemResource resource) {
        return slot >= 0 && slot < size() ? 1 : 0;
    }

    @Override
    public boolean isValid(int slot, ItemResource resource) {
        return !resource.isEmpty() && MolecularCenterLogic.isSupportedPattern(resource.toStack())
                && available(slot) && controller.isSupportedExternalPattern(resource.toStack());
    }
}
