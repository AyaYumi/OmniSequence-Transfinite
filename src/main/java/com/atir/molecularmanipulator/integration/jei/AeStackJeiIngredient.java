package com.atir.molecularmanipulator.integration.jei;

import appeng.api.integrations.jei.IngredientConverter;
import appeng.api.stacks.GenericStack;
import com.atir.molecularmanipulator.client.AEStackIcon;
import com.atir.molecularmanipulator.client.OmniUiTheme;
import java.util.List;
import mezz.jei.api.ingredients.IIngredientHelper;
import mezz.jei.api.ingredients.IIngredientRenderer;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.registration.IModIngredientRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.TooltipFlag;

/** Exposes the original AE resource when an addon has no native JEI conversion. */
enum AeStackJeiIngredient implements IIngredientHelper<AeStackJeiIngredient.GenericStackIngredient>,
        IIngredientRenderer<AeStackJeiIngredient.GenericStackIngredient>,
        IngredientConverter<AeStackJeiIngredient.GenericStackIngredient> {
    INSTANCE;

    record GenericStackIngredient(GenericStack stack) {}

    static final IIngredientType<GenericStackIngredient> TYPE = () -> GenericStackIngredient.class;

    static void register(IModIngredientRegistration registration) {
        registration.register(TYPE, List.of(), INSTANCE, INSTANCE);
    }

    @Override public IIngredientType<GenericStackIngredient> getIngredientType() {
        return TYPE;
    }

    @Override public String getDisplayName(GenericStackIngredient ingredient) {
        return ingredient.stack().what().getDisplayName().getString();
    }

    @Override public String getUniqueId(GenericStackIngredient ingredient, UidContext context) {
        return ingredient.stack().what().toTagGeneric().toString();
    }

    @Override public ResourceLocation getResourceLocation(GenericStackIngredient ingredient) {
        return ingredient.stack().what().getId();
    }

    @Override public GenericStackIngredient copyIngredient(GenericStackIngredient ingredient) {
        return ingredient;
    }

    @Override public String getErrorInfo(GenericStackIngredient ingredient) {
        return ingredient == null ? "null" : ingredient.stack().what().toTagGeneric().toString();
    }

    @Override public GenericStackIngredient getIngredientFromStack(GenericStack stack) {
        return new GenericStackIngredient(stack);
    }

    @Override public GenericStack getStackFromIngredient(GenericStackIngredient ingredient) {
        return ingredient.stack();
    }

    @Override public void render(GuiGraphics graphics, GenericStackIngredient ingredient) {
        var stack = ingredient.stack();
        if (MatterFabricationJeiIngredients.hasKeyRenderer(stack)) {
            AEStackIcon.draw(graphics, stack, 0, 0);
        } else {
            var font = Minecraft.getInstance().font;
            graphics.drawString(font, font.plainSubstrByWidth(getDisplayName(ingredient), 16),
                    0, 0, OmniUiTheme.PRIMARY_TEXT, true);
            AEStackIcon.drawAmount(graphics, stack.amount(), 0, 0);
        }
    }

    @Override public List<Component> getTooltip(GenericStackIngredient ingredient, TooltipFlag flag) {
        return MatterFabricationJeiIngredients.tooltip(ingredient.stack());
    }
}
