package com.atir.molecularmanipulator.integration.jei;

import appeng.api.integrations.jei.IngredientConverter;
import appeng.api.integrations.jei.IngredientConverters;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyTypes;
import appeng.api.stacks.GenericStack;
import com.atir.molecularmanipulator.diagnostics.RateLimitedLog;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.runtime.IIngredientManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

/** Bridges Soulplied Backport's singleton AE key and its Warden Soul JEI ingredient. */
record SoulJeiConverter<T>(IIngredientType<T> getIngredientType, AEKey soul, Constructor<? extends T> constructor,
        Method getEntityType, Method getAmount) implements IngredientConverter<T> {
    private static final ResourceLocation SOUL_TYPE = new ResourceLocation("industrialforegoingsouls", "soul");
    private static final String SOUL_STACK = "com.buuz135.industrialforegoingsouls.compat.jei.ingredient.SoulStack";

    static void register(IIngredientManager manager) {
        for (var type : AEKeyTypes.getAll()) {
            if (!type.getId().equals(SOUL_TYPE)) continue;
            var key = type.loadKeyFromTag(new CompoundTag());
            if (key == null) return;
            for (var ingredientType : manager.getRegisteredIngredientTypes()) {
                if (ingredientType.getIngredientClass().getName().equals(SOUL_STACK)) {
                    register(ingredientType, key);
                    return;
                }
            }
        }
    }

    private static <T> void register(IIngredientType<T> type, AEKey key) {
        if (IngredientConverters.getConverter(type) != null) return;
        try {
            var stack = type.getIngredientClass();
            IngredientConverters.register(new SoulJeiConverter<>(type, key,
                    stack.getConstructor(EntityType.class, int.class),
                    stack.getMethod("getEntityType"), stack.getMethod("getAmount")));
        } catch (ReflectiveOperationException | LinkageError failure) {
            RateLimitedLog.warn("Could not register the Soulplied JEI converter", failure);
        }
    }

    @Override public T getIngredientFromStack(GenericStack stack) {
        if (!soul.equals(stack.what())) return null;
        try {
            return constructor.newInstance(EntityType.WARDEN, (int) Math.min(Integer.MAX_VALUE, stack.amount()));
        } catch (ReflectiveOperationException failure) {
            RateLimitedLog.warn("Could not create a Soulplied JEI ingredient", failure);
            return null;
        }
    }

    @Override public GenericStack getStackFromIngredient(T ingredient) {
        try {
            if (getEntityType.invoke(ingredient) != EntityType.WARDEN) return null;
            int amount = (Integer) getAmount.invoke(ingredient);
            return amount > 0 ? new GenericStack(soul, amount) : null;
        } catch (ReflectiveOperationException failure) {
            RateLimitedLog.warn("Could not read a Soulplied JEI ingredient", failure);
            return null;
        }
    }
}
