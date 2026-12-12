package com.atir.molecularmanipulator.blockentity;

import appeng.api.config.Actionable;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import com.atir.molecularmanipulator.starcomputation.StarComputationNetwork;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Host contract shared by the multiblock controller and the portable auto-crafter. */
public interface MolecularAutoCrafterHost {
    /** Captured output route for one passive dispatch, including rollback. */
    interface OutputDestination {
        long insert(AEKey key, long amount, Actionable mode);

        long extract(AEKey key, long amount);
    }

    IManagedGridNode getMainNode();

    Level getLevel();

    BlockPos getBlockPos();

    boolean isClientSide();

    void saveChanges();

    boolean canRunAutoCrafting();

    /** Remaining recipe allowance; hosts with other dispatch paths share their counter here. */
    default long getAutoCraftingBudget() {
        return StarComputationNetwork.forGrid(getMainNode().getGrid()).assemblerParallel();
    }

    default long getAutoCraftingBudget(long itemsPerCraft) {
        return getAutoCraftingBudget();
    }

    boolean hasAutoCraftRecovery();

    IActionSource autoCraftActionSource();

    boolean canQueueAutoCraftOutputs(Object2LongOpenHashMap<AEKey> primary,
            Object2LongOpenHashMap<AEKey> remainders);

    MolecularAutoCrafterHost.OutputDestination autoCraftOutputDestination();

    /** Returns false only when all inserted outputs were recovered and inputs may be refunded. */
    boolean deliverAutoCraftOutputs(Object2LongOpenHashMap<AEKey> primary,
            Object2LongOpenHashMap<AEKey> remainders, long gameTime, long craftCount,
            MolecularAutoCrafterHost.OutputDestination destination);

    void queueAutoCraftRefund(AEKey key, long amount);

    long getBufferedAutoCraftAmount(AEKey key);

    long getAutoCraftOutputStock(AEKey key, long limit,
            MolecularAutoCrafter.OutputLimitMode mode);

    /**
     * Flushes already completed passive-crafting outputs after a slot is stopped
     * or its pattern is removed. This is a delivery operation only; it never
     * starts another craft or takes another input from the network.
     */
    void flushAutoCraftOutputsAfterControlChange();
}
