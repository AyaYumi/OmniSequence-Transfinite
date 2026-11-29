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
enum AeStackJeiIngredient implements IIngredientHelper<GenericStack>, IIngredientRenderer<GenericStack>,
        IngredientConverter<GenericStack> {
    INSTANCE;

    static final IIngredientType<GenericStack> TYPE = () -> GenericStack.class;

    static void register(IModIngredientRegistration registration) {
        registration.register(TYPE, List.of(), INSTANCE, INSTANCE);
    }

    @Override public IIngredientType<GenericStack> getIngredientType() {
        return TYPE;
    }

    @Override public String getDisplayName(GenericStack ingredient) {
        return ingredient.what().getDisplayName().getString();
    }

    @Override public String getUniqueId(GenericStack ingredient, UidContext context) {
        return ingredient.what().toTagGeneric().toString();
    }

    @Override public ResourceLocation getResourceLocation(GenericStack ingredient) {
        return ingredient.what().getId();
    }

    @Override public GenericStack copyIngredient(GenericStack ingredient) {
        return ingredient;
    }

    @Override public String getErrorInfo(GenericStack ingredient) {
        return ingredient == null ? "null" : ingredient.what().toTagGeneric().toString();
    }

    @Override public GenericStack getIngredientFromStack(GenericStack stack) {
        return stack;
    }

    @Override public GenericStack getStackFromIngredient(GenericStack ingredient) {
        return ingredient;
    }

    @Override public void render(GuiGraphics graphics, GenericStack ingredient) {
        if (MatterFabricationJeiIngredients.hasKeyRenderer(ingredient)) {
            AEStackIcon.draw(graphics, ingredient, 0, 0);
        } else {
            var font = Minecraft.getInstance().font;
            graphics.drawString(font, font.plainSubstrByWidth(getDisplayName(ingredient), 16),
                    0, 0, OmniUiTheme.PRIMARY_TEXT, true);
            AEStackIcon.drawAmount(graphics, ingredient.amount(), 0, 0);
        }
    }

    @Override public List<Component> getTooltip(GenericStack ingredient, TooltipFlag flag) {
        return MatterFabricationJeiIngredients.tooltip(ingredient);
    }
}
