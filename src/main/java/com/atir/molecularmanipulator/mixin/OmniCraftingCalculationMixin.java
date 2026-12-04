package com.atir.molecularmanipulator.mixin;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingSimulationRequester;
import appeng.api.stacks.GenericStack;
import appeng.crafting.CraftingCalculation;
import com.atir.molecularmanipulator.blockentity.OmniComputationCoreBlockEntity;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CraftingCalculation.class, priority = 1100, remap = false)
public abstract class OmniCraftingCalculationMixin {
    @Unique private OmniComputationCoreBlockEntity omnisequence$omniController;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void omnisequence$findOmniController(Level level, IGrid grid,
            ICraftingSimulationRequester requester, GenericStack output,
            CalculationStrategy strategy, CallbackInfo callback) {
        omnisequence$omniController = OmniComputationCoreBlockEntity.findPlanningController(grid);
    }

    @WrapMethod(method = "run")
    private ICraftingPlan omnisequence$trackOmniCalculation(Operation<ICraftingPlan> original) {
        var controller = omnisequence$omniController;
        if (controller == null) return original.call();
        long startedAt = System.nanoTime();
        controller.beginMaterialCalculation();
        try {
            return original.call();
        } finally {
            controller.finishMaterialCalculation(System.nanoTime() - startedAt);
        }
    }
}
