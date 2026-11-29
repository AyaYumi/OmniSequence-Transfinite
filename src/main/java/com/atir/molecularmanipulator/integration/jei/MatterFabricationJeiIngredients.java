package com.atir.molecularmanipulator.integration.jei;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.client.gui.StackWithBounds;
import appeng.util.Platform;
import com.atir.molecularmanipulator.ae2.StarSignalKey;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.gui.builder.IClickableIngredientFactory;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.runtime.IClickableIngredient;
import mezz.jei.api.runtime.IIngredientManager;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;
import tamaized.ae2jeiintegration.api.integrations.jei.IngredientConverter;
import tamaized.ae2jeiintegration.api.integrations.jei.IngredientConverters;

/** Keeps addon AE keys in the same JEI ingredient type as their native recipe categories. */
final class MatterFabricationJeiIngredients {
    private MatterFabricationJeiIngredients() {}

    static void registerStarSignalConverter() {
        if (ModList.get().isLoaded("ae2jeiintegration")) Ae2Integration.registerStarSignalConverter();
    }

    static boolean add(IRecipeSlotBuilder slot, GenericStack stack, IIngredientManager manager) {
        if (ModList.get().isLoaded("ae2jeiintegration") && Ae2Integration.add(slot, stack)) return true;
        var type = manager.getIngredientTypeChecked(stack.what()).orElse(null);
        if (type == null) return false;
        addKey(slot, stack, type, stack.what());
        return true;
    }

    private static <T> void addKey(IRecipeSlotBuilder slot, GenericStack stack, IIngredientType<T> type, T ingredient) {
        slot.setSlotName(JeiAeStackAmounts.slotName(stack.amount()))
                .addIngredient(type, ingredient)
                .addRichTooltipCallback((view, tooltip) -> {
                    // AE renderers can supply a legacy mod-name line. Let JEI add its own footer instead.
                    String source = Platform.formatModName(stack.what().getModId());
                    var lines = tooltip.getLines();
                    for (int i = 1; i < lines.size(); i++) {
                        if (lines.get(i).left().orElse(null) instanceof Component line
                                && source.equals(line.getString())) {
                            tooltip.removeAll(List.of(line));
                            break;
                        }
                    }
                });
    }

    static Optional<? extends IClickableIngredient<?>> clickable(IClickableIngredientFactory factory, StackWithBounds stack,
            IIngredientManager manager) {
        var key = stack.stack().what();
        if (key instanceof AEItemKey item) {
            return factory.createBuilder(item.toStack()).buildWithArea(stack.bounds());
        }
        if (key instanceof AEFluidKey fluid) {
            return factory.createBuilder(NeoForgeTypes.FLUID_STACK, fluid.toStack(1000)).buildWithArea(stack.bounds());
        }
        if (ModList.get().isLoaded("ae2jeiintegration")) {
            var converted = Ae2Integration.clickable(factory, stack);
            if (converted.isPresent()) return converted;
        }
        var type = manager.getIngredientTypeChecked(key).orElse(null);
        return type == null ? Optional.empty() : factory.createBuilder(type, key).buildWithArea(stack.bounds());
    }

    /** Keep optional API types out of the class verified when AE2 JEI Integration is absent. */
    static final class Ae2Integration {
        private Ae2Integration() {}

        private static void registerStarSignalConverter() {
            IngredientConverters.register(new IngredientConverter<StarSignalKey>() {
                @Override public IIngredientType<StarSignalKey> getIngredientType() {
                    return StarSignalJeiIngredient.TYPE;
                }

                @Override public StarSignalKey getIngredientFromStack(GenericStack stack) {
                    return stack.what() instanceof StarSignalKey signal ? signal : null;
                }

                @Override public GenericStack getStackFromIngredient(StarSignalKey ingredient) {
                    return new GenericStack(ingredient, 1);
                }
            });
        }

        private static boolean add(IRecipeSlotBuilder slot, GenericStack stack) {
            for (var converter : IngredientConverters.getConverters()) {
                if (addWithConverter(slot, stack, converter)) return true;
            }
            return false;
        }

        static <T> boolean addWithConverter(IRecipeSlotBuilder slot, GenericStack stack, IngredientConverter<T> converter) {
            T ingredient = converter.getIngredientFromStack(stack);
            if (ingredient == null) return false;
            addKey(slot, stack, converter.getIngredientType(), ingredient);
            return true;
        }

        private static Optional<? extends IClickableIngredient<?>> clickable(IClickableIngredientFactory factory,
                StackWithBounds stack) {
            for (var converter : IngredientConverters.getConverters()) {
                var ingredient = clickableWithConverter(factory, stack, converter);
                if (ingredient.isPresent()) return ingredient;
            }
            return Optional.empty();
        }

        private static <T> Optional<? extends IClickableIngredient<?>> clickableWithConverter(
                IClickableIngredientFactory factory, StackWithBounds stack, IngredientConverter<T> converter) {
            T ingredient = converter.getIngredientFromStack(stack.stack());
            return ingredient == null ? Optional.empty() : factory.createBuilder(converter.getIngredientType(), ingredient)
                    .buildWithArea(stack.bounds());
        }
    }
}
