package com.atir.molecularmanipulator.mixin;

import com.atir.molecularmanipulator.recipelock.RecipeExecutionContext;
import com.atir.molecularmanipulator.recipelock.RecipeLocks;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.recipebook.ServerPlaceRecipe;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.StackedItemContents;
import net.minecraft.world.inventory.RecipeBookMenu.PostPlaceAction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;

/** Reject recipe-book autofill before clearing the grid or moving anything out of inventory. */
@Mixin(ServerPlaceRecipe.class)
public abstract class RecipeLockServerPlaceRecipeMixin {
    @Shadow @Final private Inventory inventory;

    @WrapMethod(method = "tryPlaceRecipe")
    private PostPlaceAction recipeLock$checkAutofill(RecipeHolder<?> recipe, StackedItemContents availableItems,
            Operation<PostPlaceAction> original) {
        var player = this.inventory.player;
        if (recipe != null && RecipeLocks.hasRules(player.level()) && !RecipeLocks.allowedForPlayer(player, recipe)) {
            return PostPlaceAction.NOTHING;
        }
        try (var scope = RecipeExecutionContext.open(player)) {
            return original.call(recipe, availableItems);
        }
    }
}
