package com.atir.molecularmanipulator.mixin;

import appeng.api.networking.crafting.ICraftingPlan;
import appeng.helpers.MultiCraftingTracker;
import java.util.concurrent.Future;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads and clears the temporary calculation slot created through AE2's standard auto-crafting tracker. */
@Mixin(value = MultiCraftingTracker.class, remap = false)
public interface MultiCraftingTrackerAccessor {
    @Accessor("jobs")
    Future<ICraftingPlan>[] molecularmanipulator$getJobs();

    @Accessor("jobs")
    void molecularmanipulator$setJobs(Future<ICraftingPlan>[] jobs);
}
