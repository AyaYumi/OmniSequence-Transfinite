package com.atir.molecularmanipulator.integration.jei;

import appeng.api.client.AEKeyRendering;
import appeng.api.integrations.jei.IngredientConverter;
import appeng.api.integrations.jei.IngredientConverters;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import com.atir.molecularmanipulator.client.AEStackIcon;
import com.atir.molecularmanipulator.client.DisplayNumbers;
import java.util.List;
import java.util.Set;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.forge.ForgeTypes;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.ingredients.IIngredientRenderer;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.runtime.IIngredientManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.TooltipFlag;

/** Uses native JEI ingredient identities and keeps recipe quantities separate from their storage limits. */
final class MatterFabricationJeiIngredients {
    private final IIngredientManager manager;
    private final Set<IIngredientType<?>> registeredTypes;

    MatterFabricationJeiIngredients(IIngredientManager manager) {
        this.manager = manager;
        registeredTypes = Set.copyOf(manager.getRegisteredIngredientTypes());
    }

    void add(IRecipeSlotBuilder slot, GenericStack stack) {
        slot.setSlotName(JeiAeStackAmounts.slotName(stack.amount()));
        int visibleAmount = (int) Math.min(Integer.MAX_VALUE, stack.amount());
        if (stack.what() instanceof AEItemKey item) {
            addNative(slot, stack, VanillaTypes.ITEM_STACK, item.toStack(visibleAmount));
            return;
        }
        if (stack.what() instanceof AEFluidKey fluid) {
            addNative(slot, stack, ForgeTypes.FLUID_STACK, fluid.toStack(visibleAmount));
            return;
        }
        for (var converter : IngredientConverters.getConverters()) {
            if (converter != AeStackJeiIngredient.INSTANCE && addWithConverter(slot, stack, converter)) return;
        }
        var key = stack.what();
        var nativeType = manager.getIngredientTypeChecked(key).orElse(null);
        if (nativeType != null) {
            addNative(slot, stack, nativeType, key);
        } else {
            slot.addIngredient(AeStackJeiIngredient.TYPE,
                    AeStackJeiIngredient.INSTANCE.getIngredientFromStack(stack));
        }
    }

    private <T> boolean addWithConverter(IRecipeSlotBuilder slot, GenericStack stack, IngredientConverter<T> converter) {
        var type = converter.getIngredientType();
        if (!registeredTypes.contains(type)) return false;
        T ingredient = converter.getIngredientFromStack(stack);
        if (ingredient == null) return false;
        addNative(slot, stack, type, ingredient);
        return true;
    }

    private <T> void addNative(IRecipeSlotBuilder slot, GenericStack stack, IIngredientType<T> type, T ingredient) {
        slot.addIngredient(type, ingredient);
        var nativeRenderer = hasKeyRenderer(stack) ? null : manager.getIngredientRenderer(type);
        slot.setCustomRenderer(type, new KeyRenderer<>(stack, nativeRenderer));
    }

    static boolean hasKeyRenderer(GenericStack stack) {
        return AEKeyRendering.get(stack.what().getType()) != null;
    }

    static List<Component> tooltip(GenericStack stack) {
        var key = stack.what();
        String amount = DisplayNumbers.exact(stack.amount());
        if (key instanceof AEFluidKey) amount += " mB";
        var quantity = Component.translatable("gui.molecularmanipulator.fabrication.jei.amount", amount);
        if (!hasKeyRenderer(stack)) return List.of(key.getDisplayName(), quantity);
        var lines = new java.util.ArrayList<>(AEKeyRendering.getTooltip(key));
        lines.add(quantity);
        return lines;
    }

    private record KeyRenderer<T>(GenericStack stack, IIngredientRenderer<T> nativeRenderer)
            implements IIngredientRenderer<T>, SelfDecoratedJeiRenderer {
        @Override public void render(GuiGraphics graphics, T ingredient) {
            if (nativeRenderer == null) {
                AEStackIcon.draw(graphics, stack, 0, 0);
            } else {
                nativeRenderer.render(graphics, ingredient);
                AEStackIcon.drawAmount(graphics, stack.amount(), 0, 0);
            }
        }

        @Override public List<Component> getTooltip(T ingredient, TooltipFlag flag) {
            return tooltip(stack);
        }
    }
}
