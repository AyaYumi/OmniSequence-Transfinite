package com.atir.molecularmanipulator.crafting;

import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;

/** Machine definitions never participate in vanilla recipe-book placement. */
public interface MachineRecipe extends Recipe<MatterFabricationRecipeInput> {
    @Override default boolean showNotification() { return false; }
    @Override default String group() { return ""; }
    @Override default PlacementInfo placementInfo() { return PlacementInfo.NOT_PLACEABLE; }
    @Override default RecipeBookCategory recipeBookCategory() { return RecipeBookCategories.CRAFTING_MISC; }
}
