package com.atir.molecularmanipulator.mixin;

import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.menu.slot.CraftingTermSlot;
import com.atir.molecularmanipulator.recipelock.RecipeExecutionContext;
import com.atir.molecularmanipulator.recipelock.RecipeLocks;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Covers every doClick mode, including craft-all/shift and the direct carried-item shortcut. */
@Mixin(value = CraftingTermSlot.class, remap = false)
public abstract class RecipeLockAECraftingTermSlotMixin {
    // Invocation-local identity, not an authorization cache. The base slot clears recipeUsed
    // while awarding recipes, before it asks this slot for crafting remainders.
    @Unique private RecipeHolder<CraftingRecipe> recipeLock$executingRecipe;

    @WrapMethod(method = "craftItem")
    private ItemStack recipeLock$manualCraft(Player player, MEStorage inventory, KeyCounter available,
            Operation<ItemStack> original) {
        if (player.level().isClientSide()) {
            return ItemStack.EMPTY;
        }
        var previous = this.recipeLock$executingRecipe;
        this.recipeLock$executingRecipe = null;
        try (var scope = RecipeExecutionContext.open(player)) {
            return original.call(player, inventory, available);
        } finally {
            this.recipeLock$executingRecipe = previous;
        }
    }

    @WrapMethod(method = "findRecipe")
    private RecipeHolder<CraftingRecipe> recipeLock$beforeExtraction(CraftingInput input, ServerLevel level,
            Operation<RecipeHolder<CraftingRecipe>> original) {
        var recipe = original.call(input, level);
        if (level.isClientSide() || !RecipeExecutionContext.active() || !RecipeLocks.hasRules(level)) {
            return recipe;
        }
        // findRecipe may return terminalMenu.currentRecipe without consulting RecipeManager at all.
        // This check happens before extractItemsByRecipe, makeItem, and input/remainder consumption.
        if (recipe != null && !RecipeLocks.allowedInContext(level, recipe)) {
            recipe = com.atir.molecularmanipulator.crafting.PatternRecipeReloads.recipes(level).byType(RecipeType.CRAFTING).stream()
                    .filter(candidate -> candidate.value().matches(input, level))
                    .filter(candidate -> RecipeLocks.allowedInContext(level, candidate)).findFirst().orElse(null);
        }
        this.recipeLock$executingRecipe = recipe;
        if (recipe == null) {
            // End a craft-all loop promptly instead of retrying the same denied, stale output.
            ((CraftingTermSlot) (Object) this).setDisplayedCraftingOutput(ItemStack.EMPTY);
        }
        return recipe;
    }

    @WrapMethod(method = "getRemainingItems")
    private NonNullList<ItemStack> recipeLock$remaindersOfExecutedRecipe(CraftingInput input, ServerLevel level,
            Operation<NonNullList<ItemStack>> original) {
        if (!level.isClientSide() && this.recipeLock$executingRecipe != null) {
            // A permitted alternative must not use a denied terminalMenu.currentRecipe's remainders.
            return this.recipeLock$executingRecipe.value().getRemainingItems(input);
        }
        return original.call(input, level);
    }
}
