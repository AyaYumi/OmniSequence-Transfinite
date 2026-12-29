package com.atir.molecularmanipulator.crafting;

import static com.atir.molecularmanipulator.TestRecipes.jsonOps;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import com.google.gson.JsonParser;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.junit.jupiter.api.Test;

class MatterFabricationRecipeOutputsTest {
    static {
        net.neoforged.testframework.junit.EphemeralTestServerProvider.grabServer();
    }

    @Test
    void defaultsToTwentySecondsAndPreservesExplicitCustomTimes() {
        var codec = MatterFabricationRecipe.serializer().codec().codec();
        var json = JsonParser.parseString("""
                {"ingredients":[{"ingredient": "minecraft:cobblestone","count":1}],
                 "results":[{"id":"minecraft:stone","count":1}]}
                """).getAsJsonObject();
        assertEquals(400, codec.parse(jsonOps(), json).getOrThrow().processingTime());
        for (int ticks : new int[] {1, 73, 1200}) {
            json.addProperty("processing_time", ticks);
            assertEquals(ticks, codec.parse(jsonOps(), json).getOrThrow().processingTime());
        }
    }

    @Test
    void rejectsIncompleteOrOversizedRecipesBeforeResolvingStacks() {
        var codec = MatterFabricationRecipe.serializer().codec().codec();
        var json = JsonParser.parseString("""
                {"results":[{"id":"minecraft:stone"}]}
                """).getAsJsonObject();
        assertTrue(codec.parse(jsonOps(), json).error().isPresent());
        var results = json.remove("results");
        json.add("ingredients", JsonParser.parseString("""
                [{"ingredient":"minecraft:stone"}]
                """));
        assertTrue(codec.parse(jsonOps(), json).error().isPresent());
        json.add("results", results);
        var catalysts = new com.google.gson.JsonArray();
        for (int i = 0; i < MatterFabricationRecipe.MAX_INPUTS; i++) catalysts.add(json.getAsJsonArray("ingredients").get(0));
        json.add("catalysts", catalysts);
        assertTrue(codec.parse(jsonOps(), json).error().isPresent());
    }

    @Test
    void aeKeysRetainLongAmountsAndItemComponentsAcrossReload() {
        var codec = MatterFabricationRecipe.serializer().codec().codec();
        var item = new ItemStack(Items.DIAMOND);
        item.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Catalyst"));
        var original = new MatterFabricationRecipe(List.of(), List.of(), FluidStack.EMPTY, FluidStack.EMPTY,
                List.of(new GenericStack(AEItemKey.of(item), 4_294_967_296L)),
                List.of(new GenericStack(AEFluidKey.of(Fluids.WATER), Long.MAX_VALUE)), 100, 10.0, true);
        var encoded = codec.encodeStart(jsonOps(), original).getOrThrow().getAsJsonObject();
        var decoded = codec.parse(jsonOps(), encoded).getOrThrow();
        assertEquals(original.aeInputs(), decoded.aeInputs());
        assertEquals(original.aeOutputs(), decoded.aeOutputs());
        encoded.getAsJsonArray("ae_inputs").get(0).getAsJsonObject().addProperty("#", 0);
        assertTrue(codec.parse(jsonOps(), encoded).error().isPresent());
    }

    @Test
    void readsEveryResultFromAConvertedMachineRecipe() {
        var json = JsonParser.parseString("""
                [{"id":"minecraft:diamond","count":1},
                 {"id":"minecraft:gold_ingot","count":2},
                 {"id":"minecraft:iron_ingot","count":3},
                 {"id":"minecraft:copper_ingot","count":4}]
                """);

        var outputs = MatterRecipeBridge.readItemOutputs(jsonOps(), json);
        assertEquals(List.of(Items.DIAMOND, Items.GOLD_INGOT, Items.IRON_INGOT, Items.COPPER_INGOT),
                outputs.stream().map(ItemStack::getItem).toList());
        assertEquals(List.of(1, 2, 3, 4), outputs.stream().map(ItemStack::getCount).toList());
        var largeOutput = MatterRecipeBridge.readItemOutputs(jsonOps(),
                JsonParser.parseString("{\"id\":\"minecraft:amethyst_shard\",\"count\":72}"));
        assertEquals(72, largeOutput.getFirst().getCount());
    }

    @Test
    void preservesEveryOutputAndRequiresAssemblyForAeOutputs() {
        var recipe = new MatterFabricationRecipe(
                List.of(new MatterFabricationRecipe.CountedIngredient(Ingredient.of(Items.STONE), 1)),
                List.of(new ItemStack(Items.DIAMOND, 2), new ItemStack(Items.GOLD_INGOT, 3),
                        new ItemStack(Items.IRON_INGOT, 4), new ItemStack(Items.COPPER_INGOT, 5)),
                FluidStack.EMPTY, new FluidStack(Fluids.WATER, 1000), List.of(),
                List.of(new GenericStack(AEFluidKey.of(Fluids.LAVA), 2000),
                        new GenericStack(AEItemKey.of(Items.EMERALD), 5)),
                200, 256, true);

        var outputs = MatterRecipeIndex.outputAmounts(recipe);
        assertEquals(2L, outputs.get(AEItemKey.of(Items.DIAMOND)));
        assertEquals(3L, outputs.get(AEItemKey.of(Items.GOLD_INGOT)));
        assertEquals(4L, outputs.get(AEItemKey.of(Items.IRON_INGOT)));
        assertEquals(5L, outputs.get(AEItemKey.of(Items.COPPER_INGOT)));
        assertEquals(1000L, outputs.get(AEFluidKey.of(Fluids.WATER)));
        assertEquals(2000L, outputs.get(AEFluidKey.of(Fluids.LAVA)));
        assertEquals(5L, outputs.get(AEItemKey.of(Items.EMERALD)));
        assertNull(recipe.consumptionPlan(new MatterFabricationRecipeInput(List.of(new ItemStack(Items.STONE)))));
    }
}
