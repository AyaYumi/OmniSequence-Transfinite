package com.atir.molecularmanipulator.integration.ae2;

import appeng.api.config.FuzzyMode;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import cn.dancingsnow.neoecoae.grid.crafting.display.terminal.TerminalInventorySnapshot;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

public final class LiveStorageListing {
    private LiveStorageListing() {}

    /** Pass the item when its variant order determines which physical stack will be taken. */
    public static KeyCounter read(MEStorage storage, long gameTime, @Nullable AEItemKey orderedItem) {
        if (ModList.get().isLoaded("neoecoae")) return Eco.read(storage, gameTime, orderedItem);
        return storage.getAvailableStacks();
    }

    private static final class Eco {
        static KeyCounter read(MEStorage storage, long gameTime, @Nullable AEItemKey orderedItem) {
            if (!(storage instanceof TerminalInventorySnapshot.Source)) return storage.getAvailableStacks();
            // Force refresh even within one tick. ECO applies mount deltas and re-lists unversioned mounts.
            var listing = TerminalInventorySnapshot.sample(storage, gameTime, true, true,
                    storage::getAvailableStacks).inventory();
            // Incremental and freshly built listings can iterate component variants in different orders.
            if (orderedItem != null && listing.findFuzzy(orderedItem, FuzzyMode.IGNORE_ALL).size() > 1) {
                return storage.getAvailableStacks();
            }
            return listing;
        }
    }
}
