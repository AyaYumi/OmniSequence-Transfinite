package com.atir.molecularmanipulator.crafting;

import static com.atir.molecularmanipulator.TestRecipes.jsonOps;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.util.List;
import java.util.Map;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluids;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class MatterMachineImportRecipeTest {
    @BeforeAll
    static void bootstrap() {
        net.neoforged.testframework.junit.EphemeralTestServerProvider.grabServer();
    }

    @Test
    void declarationCodecAndMachineListFollowReloadedRecipes() {
        var json = JsonParser.parseString("""
                {
                  "machine": "minecraft:furnace",
                  "serializers": ["minecraft:smelting"],
                  "research": {
                    "title": "research.kubejs.furnace",
                    "ingredients": [{"ingredient": "minecraft:iron_ingot", "count": "1"}]
                  },
                  "inputs": {"items": ["/ingredient"], "ae_keys": [{
                    "key_type": "ae2lt:lightning", "amount_path": "/lightningCost", "amount_default": 4,
                    "fields": {"tier": "high_voltage", "extra": {"nested": ["example", 2]}},
                    "field_paths": {"tier": "/lightningTier"}
                  }]},
                  "outputs": {"items": ["/result"]}
                }
                """);
        var declaration = MatterMachineImportRecipe.CODEC.codec().parse(jsonOps(), json).getOrThrow();
        assertEquals(400, declaration.processingTime());
        var custom = json.deepCopy().getAsJsonObject();
        custom.addProperty("processing_time", 73);
        assertEquals(73, MatterMachineImportRecipe.CODEC.codec().parse(jsonOps(), custom).getOrThrow().processingTime());
        assertEquals(1200, declaration.research().duration(), "Production defaults must not change research duration");
        var id = Identifier.parse("kubejs:vanilla_furnace");
        var machines = MatterRecipeBridge.machines(List.of(new RecipeHolder<>(com.atir.molecularmanipulator.TestRecipes.key(id), declaration)));
        var machine = machines.getLast();
        assertEquals("kubejs/vanilla_furnace", machine.key());
        assertEquals(List.of("minecraft:smelting"), machine.recipeTypes());
        assertEquals(List.of("/ingredient"), machine.declaration().inputs().orElseThrow().items());
        assertEquals(MatterRecipeBridge.machines().size(), MatterRecipeBridge.machines(List.of()).size());
        var roundTrip = MatterMachineImportRecipe.CODEC.codec().encodeStart(jsonOps(), declaration).getOrThrow();
        assertEquals(declaration, MatterMachineImportRecipe.CODEC.codec().parse(jsonOps(), roundTrip).getOrThrow());
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(),
                RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        try {
            var stream = MatterMachineImportRecipe.serializer().streamCodec();
            stream.encode(buffer, declaration);
            assertEquals(declaration, stream.decode(buffer));
        } finally { buffer.release(); }
    }

    @Test
    void jsonPointersAndAeKeyFieldsPreserveResourceIdentity() {
        var encoded = JsonParser.parseString("""
                {"input/slot": [{"item":"minecraft:iron_ingot"}],
                 "lightningTier":"extreme_high_voltage","lightningCost":128}
                """);
        assertNotNull(MatterRecipeBridge.atPath(encoded, "/input~1slot/0"));
        assertNull(MatterRecipeBridge.atPath(encoded, "/input~1slot/1"));

        var rule = new MatterMachineImportRecipe.ResourceRule(Identifier.parse("ae2lt:lightning"),
                "/lightningCost", 4, Map.of("tier", new JsonPrimitive("high_voltage")), Map.of("tier", "/lightningTier"));
        var resource = MatterRecipeBridge.mappedResourceData(encoded, rule);
        assertEquals("ae2lt:lightning", resource.get("#t").getAsString());
        assertEquals(128, resource.get("#").getAsLong());
        assertEquals("extreme_high_voltage", resource.get("tier").getAsString());

        var defaults = MatterRecipeBridge.mappedResourceData(JsonParser.parseString("{}"), rule);
        assertEquals(4, defaults.get("#").getAsLong());
        assertEquals("high_voltage", defaults.get("tier").getAsString());
        assertNull(MatterRecipeBridge.mappedResourceData(JsonParser.parseString("{\"lightningCost\":1.5}"), rule));
        assertNull(MatterRecipeBridge.mappedResourceData(JsonParser.parseString("{\"lightningCost\":0}"), rule));
    }

    @Test
    void explicitMappingsNeverKeepOnlyReadablePartsOfARecipe() {
        var inputs = MatterRecipeBridge.readMappedItemInputs(jsonOps(), JsonParser.parseString("""
                [{"ingredient":[{"item":"minecraft:iron_ingot"},{"item":"minecraft:gold_ingot"}],"count":2},
                 {"item":"minecraft:redstone","count":3}]
                """));
        assertEquals(2, inputs.size());
        assertEquals(2, inputs.getFirst().ingredient().items().map(net.minecraft.world.item.ItemStack::new).toArray(net.minecraft.world.item.ItemStack[]::new).length);
        assertEquals(2, inputs.getFirst().count());
        assertThrows(IllegalStateException.class, () -> MatterRecipeBridge.readMappedItemInputs(jsonOps(),
                JsonParser.parseString("[{\"item\":\"minecraft:iron_ingot\"},{\"item\":\"missing:resource\"}]")));

        var output = MatterRecipeBridge.readMappedItemOutputs(jsonOps(),
                JsonParser.parseString("{\"item\":\"minecraft:iron_ingot\",\"count\":128}"));
        assertEquals(128, output.getFirst().getCount());
        assertThrows(IllegalStateException.class, () -> MatterRecipeBridge.readMappedItemOutputs(jsonOps(),
                JsonParser.parseString("[{\"id\":\"minecraft:iron_ingot\"},{\"id\":\"missing:resource\"}]")));
        assertThrows(ArithmeticException.class, () -> MatterRecipeBridge.readMappedItemOutputs(jsonOps(),
                JsonParser.parseString("{\"id\":\"minecraft:iron_ingot\",\"count\":1.5}")));
    }

    @Test
    void modernIngredientsKeepAmountsAndRejectIncompleteMappings() {
        var inputs = MatterRecipeBridge.readItemInputs(jsonOps(), JsonParser.parseString("""
                {"type":"minecraft:smelting","mode":"minecraft:gold_ingot","input_mode":"all","inputs":["minecraft:iron_ingot",
                 {"ingredient":["minecraft:diamond","minecraft:emerald"],"count":2}],"result":"minecraft:stone"}
                """));
        assertEquals(2, inputs.size());
        assertEquals(2, inputs.getLast().count());
        assertEquals(2, inputs.getLast().ingredient().items().count());
        assertThrows(IllegalStateException.class, () -> MatterRecipeBridge.readMappedItemInputs(jsonOps(),
                JsonParser.parseString("""
                        ["minecraft:iron_ingot",{"ingredient":["minecraft:diamond","missing:resource"]}]
                        """)));
    }

    @Test
    void crystalAssemblerAndExplicitInputMappingsRetainFluidAmounts() {
        var type = "extendedae:crystal_assembler";
        var recipe = JsonParser.parseString("""
                {"input_fluid":{"ingredient":"minecraft:water","amount":200},
                 "input_items":[{"ingredient":"minecraft:iron_ingot"}],"output":{"id":"minecraft:iron_block"}}
                """).getAsJsonObject();
        var inputs = MatterRecipeBridge.readFluidInputs(jsonOps(), type, recipe);
        assertEquals(1, inputs.size());
        assertEquals(Fluids.WATER, inputs.getFirst().getFluid());
        assertEquals(200, inputs.getFirst().getAmount());
        var field = MatterRecipeBridge.atPath(recipe, "/input_fluid");
        assertEquals(200, MatterRecipeBridge.readFluids(jsonOps(), field, type).getFirst().getAmount());
        assertThrows(IllegalStateException.class, () -> MatterRecipeBridge.readFluids(jsonOps(), field, null));
        field.getAsJsonObject().addProperty("amount", 1.5);
        assertThrows(ArithmeticException.class, () -> MatterRecipeBridge.readFluids(jsonOps(), field, type));
        recipe.remove("input_fluid");
        assertEquals(List.of(), MatterRecipeBridge.readFluidInputs(jsonOps(), type, recipe));
    }

    @Test
    void reactionChamberAndEcoWorkstationKeepTheirSizedFluidInputs() {
        var reaction = MatterRecipeBridge.machines().stream().filter(m -> m.key().equals("aae_reaction_chamber"))
                .findFirst().orElseThrow();
        assertEquals(List.of("advanced_ae:react"), reaction.recipeTypes());
        var recipe = JsonParser.parseString("""
                {"input_fluid":{"ingredient":"minecraft:water","amount":500},
                 "input_items":[{"ingredient":"minecraft:quartz","amount":16}],
                 "fluidOutput":{"id":"minecraft:lava","amount":1000}}
                """).getAsJsonObject();
        var items = MatterRecipeBridge.readItemInputs(jsonOps(), recipe);
        assertEquals(1, items.size());
        assertEquals(16, items.getFirst().count());
        var fluids = MatterRecipeBridge.readFluidInputs(jsonOps(), "advanced_ae:react", recipe);
        assertEquals(1, fluids.size());
        assertEquals(Fluids.WATER, fluids.getFirst().getFluid());
        assertEquals(500, fluids.getFirst().getAmount());
        var input = recipe.getAsJsonObject("input_fluid");
        input.remove("amount");
        assertEquals(1, MatterRecipeBridge.readFluidInputs(jsonOps(), "advanced_ae:react", recipe).getFirst().getAmount());

        var eco = "neoecoae:integrated_working_station";
        recipe.remove("input_fluid");
        assertEquals(List.of(), MatterRecipeBridge.readFluidInputs(jsonOps(), eco, recipe));
        recipe.add("inputFluid", input);
        assertEquals(1000, MatterRecipeBridge.readFluidInputs(jsonOps(), eco, recipe).getFirst().getAmount());
        input.addProperty("ingredient", "missing:fluid");
        assertThrows(IllegalStateException.class, () -> MatterRecipeBridge.readFluidInputs(jsonOps(), eco, recipe));
    }

    @Test
    void syncedCompoundSizedIngredientStaysOneAlternativeInputSlot() {
        var inputs = MatterRecipeBridge.readItemInputs(jsonOps(), JsonParser.parseString("""
                {
                  "type": "ae2cs:circuit_etcher_recipe_serializer",
                  "input_a": {"count": 9, "tag": "c:storage_blocks/certus_quartz"},
                  "input_b": {"count": 4, "tag": "c:storage_blocks/redstone"},
                  "input_c": {"type": "neoforge:compound", "count": 4, "ingredients": [
                    {"item": "minecraft:iron_block"}, {"item": "minecraft:gold_block"}
                  ]},
                  "result": {"count": 36, "id": "ae2:calculation_processor"}
                }
                """));

        assertEquals(3, inputs.size());
        assertEquals(4, inputs.get(2).count());
        assertEquals(2, inputs.get(2).ingredient().items().map(net.minecraft.world.item.ItemStack::new).toArray(net.minecraft.world.item.ItemStack[]::new).length,
                "A synced compound ingredient must retain its alternatives in one slot");
    }
}
