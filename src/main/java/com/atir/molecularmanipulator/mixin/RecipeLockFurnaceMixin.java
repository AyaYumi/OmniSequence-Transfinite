package com.atir.molecularmanipulator.mixin;

import com.atir.molecularmanipulator.recipelock.RecipeExecutionContext;
import com.atir.molecularmanipulator.recipelock.RecipeLocks;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Optional;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

/** Shared by furnaces, blast furnaces, and smokers; denied recipes cannot ignite or consume input. */
@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class RecipeLockFurnaceMixin {
    @WrapMethod(method = "serverTick")
    private static void recipeLock$tickAsFurnace(ServerLevel level, BlockPos pos, BlockState state,
            AbstractFurnaceBlockEntity furnace, Operation<Void> original) {
        try (var scope = RecipeExecutionContext.open(furnace)) {
            original.call(level, pos, state, furnace);
        }
    }

    @WrapMethod(method = "getTotalCookTime")
    private static int recipeLock$timeAsFurnace(ServerLevel level, AbstractFurnaceBlockEntity furnace,
            Operation<Integer> original) {
        // setItem also queries this outside serverTick; do not let its CachedCheck escape ownership.
        try (var scope = RecipeExecutionContext.open(furnace)) {
            return original.call(level, furnace);
        }
    }

    // 26.1 resolves the output before canBurn; check the holder while it is still available.
    @WrapOperation(method = "serverTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/crafting/RecipeManager$CachedCheck;getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/server/level/ServerLevel;)Ljava/util/Optional;"))
    private static Optional<RecipeHolder<?>> recipeLock$checkBeforeFuelOrInput(RecipeManager.CachedCheck<?, ?> check,
            RecipeInput input, ServerLevel level, Operation<Optional<RecipeHolder<?>>> original,
            ServerLevel serverLevel, BlockPos pos, BlockState state, AbstractFurnaceBlockEntity furnace) {
        var recipe = original.call(check, input, level);
        return RecipeLocks.hasRules(level) ? recipe.filter(holder -> RecipeLocks.allowed(furnace, holder)) : recipe;
    }
}
