package com.atir.molecularmanipulator.blockentity;

import com.atir.molecularmanipulator.TestRecipes;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import org.junit.jupiter.api.Test;

/** Guards the actual 1.21.1 recipe-view identity used by the hot-path cache. */
class MolecularAutoCraftRecipeReloadTest {
    static {
        net.neoforged.testframework.junit.EphemeralTestServerProvider.grabServer();
    }

    @Test
    void recipeManagerReusesTheViewUntilSameIdRecipesAreReplaced() {
        var manager = new RecipeManager(RegistryAccess.EMPTY);
        var id = Identifier.fromNamespaceAndPath("molecularmanipulator", "cache_reload_test");
        var oldRecipe = recipe(id, new ItemStack(Items.OAK_PLANKS, 4));
        TestRecipes.replace(manager, List.of(oldRecipe));
        var source = manager.getRecipes();
        var cache = new MolecularAutoCraftPatternCache<String, RecipeHolder<?>>();
        var level = new Object();
        var decodes = new AtomicInteger();

        for (int read = 0; read < 100; read++) {
            assertSame(source, manager.getRecipes(), "getRecipes must not rebuild a collection on each read");
            assertSame(oldRecipe, cache.get(0, "same_pattern", level, manager.getRecipes(), () -> {
                decodes.incrementAndGet();
                return manager.byKey(TestRecipes.key(id)).orElseThrow();
            }));
        }
        assertEquals(1, decodes.get());

        var newRecipe = recipe(id, new ItemStack(Items.OAK_PLANKS, 8));
        TestRecipes.replace(manager, List.of(newRecipe));
        assertEquals(source.size(), manager.getRecipes().size());
        assertNotSame(source, manager.getRecipes(), "Same IDs/counts must still invalidate on replacement");
        assertSame(newRecipe, cache.get(0, "same_pattern", level, manager.getRecipes(), () -> {
            decodes.incrementAndGet();
            return manager.byKey(TestRecipes.key(id)).orElseThrow();
        }));
        assertEquals(2, decodes.get());

        TestRecipes.replace(manager, List.of());
        assertNull(cache.get(0, "same_pattern", level, manager.getRecipes(),
                () -> manager.byKey(TestRecipes.key(id)).orElse(null)), "Removed recipes must not keep crafting from stale details");

        TestRecipes.replace(manager, List.of(newRecipe));
        assertSame(newRecipe, cache.get(0, "same_pattern", level, manager.getRecipes(),
                () -> manager.byKey(TestRecipes.key(id)).orElseThrow()), "Restored recipes must retry a cached invalid pattern");
    }

    private static RecipeHolder<ShapelessRecipe> recipe(Identifier id, ItemStack output) {
        return new RecipeHolder<>(TestRecipes.key(id), new ShapelessRecipe(new net.minecraft.world.item.crafting.Recipe.CommonInfo(true),
                new net.minecraft.world.item.crafting.CraftingRecipe.CraftingBookInfo(CraftingBookCategory.MISC, ""),
                net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(output), List.of(Ingredient.of(Items.OAK_LOG))));
    }
}
