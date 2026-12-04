package com.atir.molecularmanipulator.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "cn.howxu.mmcr.internal.tile.MachineControllerBlockEntity", remap = false)
abstract class MmcrPatternReservationMixin {
    @Shadow public abstract List<?> recipesForMachine();

    @WrapOperation(method = "reserveSelectedPatternStart", at = {
            @At(value = "INVOKE", target = "Lcn/howxu/mmcr/internal/recipe/MachineRecipeThread;cachedPatternRecipe(Lnet/minecraft/resources/ResourceLocation;)Lcn/howxu/mmcr/api/recipe/MachineRecipe;"),
            @At(value = "INVOKE", target = "Lcn/howxu/mmcr/internal/runtime/FactoryRuntime;cachedPatternRecipe(Lnet/minecraft/resources/ResourceLocation;)Lcn/howxu/mmcr/api/recipe/MachineRecipe;")
    })
    @Coerce
    private Object molecularmanipulator$currentCachedRecipe(@Coerce Object source, ResourceLocation id,
            Operation<Object> original) {
        Object recipe = original.call(source, id);
        // A restored in-flight recipe may outlive its catalog instance. MMCR's effective
        // recipe check requires membership in this list. A cache miss performs its own
        // lookup by ID and validates the inputs and promised outputs before reservation.
        return recipe != null && recipesForMachine().contains(recipe) ? recipe : null;
    }
}
