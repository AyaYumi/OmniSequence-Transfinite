package com.atir.molecularmanipulator.mixin;

import appeng.api.stacks.GenericStack;
import com.atir.molecularmanipulator.integration.jei.JeiAeStackAmounts;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.List;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Restores native AE ingredient quantities before JEI fills a processing pattern. */
@Mixin(targets = "appeng.client.integrations.jei.GenericEntryStackHelper", remap = false)
public abstract class JeiAeStackAmountMixin {
    @ModifyReturnValue(method = "ofSlot", at = @At("RETURN"))
    private static List<GenericStack> molecularmanipulator$restoreAeStackAmounts(
            List<GenericStack> original, IRecipeSlotView slot) {
        return JeiAeStackAmounts.restore(slot, original);
    }
}
