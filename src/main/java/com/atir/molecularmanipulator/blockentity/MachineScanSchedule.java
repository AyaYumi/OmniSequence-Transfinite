package com.atir.molecularmanipulator.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

/** Spread periodic work even when an entire chunk of machines loads at once. */
final class MachineScanSchedule {
    private MachineScanSchedule() {}

    static boolean due(BlockPos pos, long now, int interval) {
        return Math.floorMod(now - Mth.getSeed(pos), interval) == 0;
    }

    static long next(BlockPos pos, long now, int interval) {
        return now + interval - Math.floorMod(now - Mth.getSeed(pos), interval);
    }
}
