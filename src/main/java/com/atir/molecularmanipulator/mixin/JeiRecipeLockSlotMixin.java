package com.atir.molecularmanipulator.mixin;

import com.atir.molecularmanipulator.client.RecipeLockTooltips;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Include rich/custom item, fluid and AE-key output tooltips, which can skip ItemTooltipEvent. */
@Mixin(targets = "mezz.jei.library.gui.ingredients.RecipeSlot", remap = false)
public abstract class JeiRecipeLockSlotMixin {
    @Inject(method = "addTooltip(Lmezz/jei/api/gui/builder/ITooltipBuilder;)V",
            at = @At("TAIL"))
    private void molecularmanipulator$researchRequirementsAfterCallbacks(ITooltipBuilder tooltip,
                                                                         CallbackInfo callback) {
        if (((IRecipeSlotView) this).getRole() == RecipeIngredientRole.OUTPUT) {
            RecipeLockTooltips.appendCurrentRecipe(tooltip::add);
        }
    }
}
