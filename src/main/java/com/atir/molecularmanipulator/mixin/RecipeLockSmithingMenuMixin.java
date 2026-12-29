package com.atir.molecularmanipulator.mixin;

import com.atir.molecularmanipulator.recipelock.RecipeExecutionContext;
import com.atir.molecularmanipulator.recipelock.RecipeLocks;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(SmithingMenu.class)
public abstract class RecipeLockSmithingMenuMixin extends ItemCombinerMenu {
    @Shadow @Final private Level level;

    protected RecipeLockSmithingMenuMixin(int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(MenuType.SMITHING, containerId, inventory, access, null);
    }

    @WrapMethod(method = "createResult")
    private void recipeLock$calculateForPlayer(Operation<Void> original) {
        try (var scope = RecipeExecutionContext.open(this.player)) {
            original.call();
        }
    }

    @Override
    protected boolean mayPickup(Player player, boolean hasStack) {
        var recipe = this.resultSlots.getRecipeUsed();
        if (!this.level.isClientSide() && RecipeLocks.hasRules(this.level)
                && (recipe == null || !RecipeLocks.allowedForPlayer(player, recipe))) {
            return false;
        }
        return super.mayPickup(player, hasStack);
    }

    @WrapMethod(method = "onTake")
    private void recipeLock$checkBeforeConsume(Player player, ItemStack stack, Operation<Void> original) {
        try (var scope = RecipeExecutionContext.open(player)) {
            if (!mayPickup(player, true)) {
                return;
            }
            original.call(player, stack);
        }
    }
}
