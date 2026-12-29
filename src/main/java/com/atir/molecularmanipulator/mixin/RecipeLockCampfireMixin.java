package com.atir.molecularmanipulator.mixin;

import com.atir.molecularmanipulator.recipelock.RecipeExecutionContext;
import com.atir.molecularmanipulator.recipelock.RecipeLocks;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CampfireBlockEntity.class)
public abstract class RecipeLockCampfireMixin {
    @WrapOperation(method = "placeFood", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/crafting/RecipeManager;getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;"))
    private Optional<RecipeHolder<CampfireCookingRecipe>> recipeLock$checkBeforePlacement(RecipeManager manager,
            RecipeType<?> type, RecipeInput input, Level level, Operation<Optional<RecipeHolder<CampfireCookingRecipe>>> original,
            ServerLevel serverLevel, LivingEntity entity, ItemStack food) {
        var campfire = (CampfireBlockEntity) (Object) this;
        try (var scope = RecipeExecutionContext.open(campfire)) {
            var selected = original.call(manager, type, input, level);
            if (!RecipeLocks.hasRules(level) || !(entity instanceof Player player)
                    || selected.isEmpty() || RecipeLocks.allowedForPlayer(player, selected.get())) return selected;
            return manager.recipeMap().getRecipesFor(RecipeType.CAMPFIRE_COOKING, (SingleRecipeInput) input, level)
                    .filter(recipe -> RecipeLocks.allowed(campfire, recipe) && RecipeLocks.allowedForPlayer(player, recipe))
                    .findFirst();
        }
    }

    @WrapMethod(method = "cookTick")
    private static void recipeLock$cookAsCampfire(ServerLevel level, BlockPos pos, BlockState state,
            CampfireBlockEntity campfire, RecipeManager.CachedCheck<SingleRecipeInput, CampfireCookingRecipe> cache,
            Operation<Void> original) {
        try (var scope = RecipeExecutionContext.open(campfire)) {
            original.call(level, pos, state, campfire, cache);
        }
    }

    @WrapOperation(method = "cookTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;isEmpty()Z"))
    private static boolean recipeLock$skipLockedFood(ItemStack stack, Operation<Boolean> original,
            ServerLevel level, BlockPos pos, BlockState state, CampfireBlockEntity campfire,
            RecipeManager.CachedCheck<SingleRecipeInput, CampfireCookingRecipe> cache) {
        if (original.call(stack)) {
            return true;
        }
        if (level.isClientSide() || !RecipeLocks.hasRules(level)) {
            return false;
        }
        // A plain Optional.empty at completion is unsafe here: vanilla orElse(rawInput) then
        // drops it and clears the slot. Skip the locked slot BEFORE its progress or items change.
        return cache.getRecipeFor(new SingleRecipeInput(stack), level)
                .filter(recipe -> RecipeLocks.allowed(campfire, recipe))
                .isEmpty();
    }
}
