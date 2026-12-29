package com.atir.molecularmanipulator;

import java.util.Collection;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeMap;

/** Replaces a unit-test server's recipe snapshot without firing a reload event. */
public final class TestRecipes {
    private TestRecipes() {}

    public static net.minecraft.resources.RegistryOps<com.google.gson.JsonElement> jsonOps() {
        return net.neoforged.testframework.junit.EphemeralTestServerProvider.grabServer()
                .registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
    }

    public static ResourceKey<Recipe<?>> key(Identifier id) {
        return ResourceKey.create(Registries.RECIPE, id);
    }

    public static void replace(RecipeManager manager, Collection<? extends RecipeHolder<?>> recipes) {
        try {
            var field = RecipeManager.class.getDeclaredField("recipes");
            field.setAccessible(true);
            field.set(manager, RecipeMap.create(List.copyOf(recipes)));
        } catch (ReflectiveOperationException error) {
            throw new AssertionError("Could not install test recipes", error);
        }
    }
}
