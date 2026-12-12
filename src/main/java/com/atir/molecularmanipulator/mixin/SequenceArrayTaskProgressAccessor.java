package com.atir.molecularmanipulator.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = {
        "appeng.crafting.execution.ExecutingCraftingJob$TaskProgress",
        "net.pedroksl.advanced_ae.common.logic.ExecutingCraftingJob$TaskProgress"
}, remap = false)
public interface SequenceArrayTaskProgressAccessor {
    @Accessor("value") long molecularmanipulator$remainingCrafts();
    @Accessor("value") void molecularmanipulator$setRemainingCrafts(long remaining);
}
