package com.atir.molecularmanipulator.mixin;

import appeng.api.networking.ticking.TickRateModulation;
import com.atir.molecularmanipulator.recipelock.RecipeExecutionContext;
import com.atir.molecularmanipulator.recipelock.RecipeLocks;
import com.glodblock.github.extendedae.api.IRecipeMachine;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** ExtendedAE: Pulverizer, Circuit Cutter, Crystal Assembler and Crystal Fixer share this real executor. */
@Mixin(targets = "com.glodblock.github.extendedae.util.RecipeExecutor", remap = false)
public abstract class RecipeLockExtendedRecipeExecutorMixin {
    @Shadow @Final private IRecipeMachine<?, ?> machine;

    @WrapMethod(method = "execute")
    private TickRateModulation recipeLock$beforeProgressAndConsumption(int speed,
            Operation<TickRateModulation> original) {
        // All four verified EAE hosts are real block entities. Do not invent an ME identity for others.
        if (!(this.machine instanceof BlockEntity blockEntity)) {
            return original.call(speed);
        }
        var level = blockEntity.getLevel();
        if (level == null || level.isClientSide()) {
            return TickRateModulation.SLEEP;
        }
        if (!RecipeLocks.hasRules(level)) {
            return original.call(speed);
        }
        try (var scope = RecipeExecutionContext.open(blockEntity)) {
            var context = this.machine.getContext();
            // execute reads currentRecipe directly, including loaded and lastRecipe-derived caches.
            if (context.currentRecipe != null && !RecipeLocks.allowed(blockEntity, context.currentRecipe)) {
                this.machine.setWorking(false);
                this.machine.setProgress(0);
                context.currentRecipe = null;
                context.lastRecipe = null;
            }
            // Glodium otherwise remembers "no matching recipe" forever, even after a team unlocks.
            if (context.currentRecipe == null) {
                context.stuck = false;
            }
            var rate = original.call(speed);
            return context.currentRecipe == null && rate == TickRateModulation.FASTER
                    ? TickRateModulation.SLOWER : rate;
        }
    }
}
