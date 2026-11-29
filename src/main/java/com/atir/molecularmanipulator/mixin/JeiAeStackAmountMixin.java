package com.atir.molecularmanipulator.mixin;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import com.atir.molecularmanipulator.integration.jei.JeiAeStackAmounts;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.List;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Restores native AE ingredient quantities before JEI fills a processing pattern. */
@Pseudo
@Mixin(targets = "appeng.integration.modules.jei.GenericEntryStackHelper", remap = false)
public abstract class JeiAeStackAmountMixin {
    @ModifyReturnValue(method = "ofSlot", at = @At("RETURN"))
    private static List<GenericStack> molecularmanipulator$restoreAeStackAmounts(
            List<GenericStack> original, IRecipeSlotView slot) {
        if (original.size() == 1) {
            var stack = original.get(0);
            var restored = JeiAeStackAmounts.restore(slot, stack);
            return restored == stack ? original : List.of(restored);
        }
        if (original.isEmpty()) {
            // Some addons expose their AE key directly as a JEI ingredient without a converter.
            long amount = JeiAeStackAmounts.amount(slot, 0);
            var ingredient = amount > 0 ? slot.getDisplayedIngredient().orElse(null) : null;
            if (ingredient != null && ingredient.getIngredient() instanceof AEKey key) {
                return List.of(new GenericStack(key, amount));
            }
        }
        return original;
    }
}
