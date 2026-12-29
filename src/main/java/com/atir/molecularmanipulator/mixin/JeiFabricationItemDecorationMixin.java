package com.atir.molecularmanipulator.mixin;

import com.atir.molecularmanipulator.integration.jei.SelfDecoratedJeiRenderer;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import mezz.jei.api.ingredients.IIngredientRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** JEI's newer renderer wraps slot overrides and adds its own vanilla count on top. */
@Pseudo
@Mixin(targets = "mezz.jei.common.ingredients.DecoratingIngredientRenderer", remap = false)
public abstract class JeiFabricationItemDecorationMixin {
    @Shadow @Final private IIngredientRenderer<?> delegate;

    @WrapWithCondition(method = "renderDecoration", at = @At(value = "INVOKE", target =
            "Lmezz/jei/api/ingredients/rendering/IIngredientDecorator;render(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Ljava/lang/Object;IILmezz/jei/api/ingredients/rendering/IIngredientRenderContext;)V"))
    private boolean molecularmanipulator$needsVanillaItemDecoration(@Coerce Object decorator, GuiGraphicsExtractor graphics,
            Object ingredient, int x, int y, @Coerce Object context) {
        return !(delegate instanceof SelfDecoratedJeiRenderer)
                || !decorator.getClass().getName().equals("mezz.jei.library.render.ItemStackDecorator");
    }
}
