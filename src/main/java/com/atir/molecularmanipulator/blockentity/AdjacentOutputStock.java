package com.atir.molecularmanipulator.blockentity;

import appeng.api.stacks.AEItemKey;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.items.IItemHandler;

/** One read-only pass. Track only configured outputs, never an entire foreign inventory. */
final class AdjacentOutputStock {
    private final List<IItemHandler> targets;
    private final IdentityHashMap<Item, List<Counter>> byItem = new IdentityHashMap<>();
    private int target, slot;
    private boolean failed;

    AdjacentOutputStock(List<IItemHandler> targets) { this.targets = targets; }

    private static final class Counter {
        final AEItemKey key;
        long amount;
        Counter(AEItemKey key) { this.key = key; }
    }

    void track(AEItemKey key) {
        if (!tracks(key)) byItem.computeIfAbsent(key.getItem(), ignored -> new ArrayList<>()).add(new Counter(key));
    }

    boolean tracks(AEItemKey key) { return counter(key) != null; }

    private Counter counter(AEItemKey key) {
        var variants = byItem.get(key.getItem());
        if (variants != null) for (var variant : variants) if (variant.key.equals(key)) return variant;
        return null;
    }

    long count(AEItemKey key, long limit) {
        var requested = counter(key);
        if (failed || requested == null || requested.amount >= limit) return limit;
        try {
            while (target < targets.size()) {
                var handler = targets.get(target);
                int size = handler.getSlots();
                while (slot < size) {
                    var stack = handler.getStackInSlot(slot++);
                    if (stack.isEmpty()) continue;
                    var variants = byItem.get(stack.getItem());
                    if (variants == null) continue;
                    for (int i = 0; i < variants.size(); i++) {
                        var variant = variants.get(i);
                        if (!variant.key.matches(stack)) continue;
                        variant.amount = MolecularAutoCraftMath.saturatedAdd(variant.amount, stack.getCount());
                        if (variant == requested && variant.amount >= limit) return limit;
                        break;
                    }
                }
                target++;
                slot = 0;
            }
            return requested.amount;
        } catch (RuntimeException exception) {
            failed = true;
            return limit;
        }
    }
}
