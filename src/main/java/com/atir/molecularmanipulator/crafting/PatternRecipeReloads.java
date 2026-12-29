package com.atir.molecularmanipulator.crafting;

import com.atir.molecularmanipulator.MolecularManipulator;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;

import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraft.core.registries.BuiltInRegistries;
import com.atir.molecularmanipulator.registry.ModContent;

/** Invalidates passive pattern decodes after server reloads and client recipe synchronization. */
@EventBusSubscriber(modid = MolecularManipulator.MOD_ID)
public final class PatternRecipeReloads {
    private static final AtomicLong GENERATION = new AtomicLong();

    private static volatile RecipeMap clientRecipes = RecipeMap.EMPTY;

    public static java.util.Collection<net.minecraft.world.item.crafting.RecipeHolder<?>> definitions(
            net.minecraft.world.item.crafting.RecipeAccess access) {
        return access instanceof RecipeManager manager ? manager.getRecipes() : clientRecipes.values();
    }

    public static RecipeMap recipes(Level level) {
        return level.recipeAccess() instanceof RecipeManager manager ? manager.recipeMap() : clientRecipes;
    }

    private PatternRecipeReloads() { }

    public static long generation() {
        return GENERATION.get();
    }

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        ModContent.RECIPE_TYPES.getEntries().forEach(holder -> event.sendRecipes(holder.get()));
        // External machine imports are keyed by serializer, not by recipe type.
        if (event.getPlayerList() != null) sendMachineRecipes(event);
        // A joining player does not change the server recipe generation.
        if (event.getPlayer() == null) GENERATION.incrementAndGet();
    }

    private static void sendMachineRecipes(OnDatapackSyncEvent event) {
        var source = event.getPlayerList().getServer().getRecipeManager().getRecipes();
        var serializers = MatterRecipeBridge.machines(source).stream().flatMap(machine -> machine.recipeTypes().stream())
                .collect(java.util.stream.Collectors.toSet());
        for (var holder : source) {
            var recipe = holder.value();
            var id = BuiltInRegistries.RECIPE_SERIALIZER.getKey(recipe.getSerializer());
            if (id != null && serializers.contains(id.toString())) event.sendRecipes(recipe.getType());
        }
    }

    // Keep client event types out of the dedicated-server subscriber.
    @EventBusSubscriber(modid = MolecularManipulator.MOD_ID, value = Dist.CLIENT)
    public static final class Client {
        private Client() { }

        @SubscribeEvent
        public static void onRecipesUpdated(net.neoforged.neoforge.client.event.RecipesReceivedEvent event) {
            clientRecipes = event.getRecipeMap();
            GENERATION.incrementAndGet();
        }
    }
}
