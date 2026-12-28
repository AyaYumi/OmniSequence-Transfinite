package com.atir.molecularmanipulator.research;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.atir.molecularmanipulator.crafting.MatterMachineImportRecipe;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MatterResearchRecipeTest {
    @BeforeAll
    static void bootstrap() {
        if (net.neoforged.fml.loading.LoadingModList.get() == null) {
            net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        }
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test
    void onlyOmittedDepthsUseTheNineDefaultRounds() {
        var recipe = new MatterResearchRecipe("test", List.of(), List.of(), 1, 0, List.of(), List.of(), 0, 0);
        var json = JsonParser.parseString("""
                {"title":"test", "ingredients":[], "duration":1, "ae_per_tick":0, "stage":0}
                """).getAsJsonObject();
        assertEquals(9, recipe.depths().size());
        assertEquals(ResearchDepth.DEFAULTS, recipe.depths());
        assertEquals(recipe, MatterResearchRecipe.CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow());

        json.add("depths", JsonParser.parseString("[{}]"));
        var single = MatterResearchRecipe.CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(List.of(ResearchDepth.DEFAULTS.getFirst()), single.depths());
    }

    @Test
    void emptyDepthsAreRejectedEvenInMachineImports() {
        var error = assertThrows(IllegalArgumentException.class, () -> new MatterResearchRecipe(
                "test", List.of(), List.of(), 1, 0, List.of(), List.of(), 0, 0, List.of()));
        assertEquals("depths must contain at least one entry", error.getMessage());

        var machine = JsonParser.parseString("""
                {"machine":"minecraft:furnace", "serializers":["minecraft:smelting"],
                 "research":{"title":"test", "ingredients":[], "depths":[]}}
                """).getAsJsonObject();
        assertError(MatterResearchRecipe.CODEC.codec().parse(JsonOps.INSTANCE, machine.get("research")), error.getMessage());
        assertError(MatterMachineImportRecipe.CODEC.codec().parse(JsonOps.INSTANCE, machine), error.getMessage());
    }

    @ParameterizedTest
    @CsvSource({
            "'   ', 1, 0, 0, title must not be blank",
            "test, 0, 0, 0, duration must be at least 1 tick",
            "test, 1, 0, -1, stage must be nonnegative",
            "test, 1, -1, 0, ae_per_tick must be finite and nonnegative",
            "test, 1, NaN, 0, ae_per_tick must be finite and nonnegative",
            "test, 1, Infinity, 0, ae_per_tick must be finite and nonnegative",
            "test, 1, -Infinity, 0, ae_per_tick must be finite and nonnegative"
    })
    void constructorAndCodecIdentifyInvalidFields(String title, int duration, double power, int stage, String message) {
        var error = assertThrows(IllegalArgumentException.class, () -> new MatterResearchRecipe(
                title, List.of(), List.of(), duration, power, List.of(), List.of(), 0, stage));
        assertEquals(message, error.getMessage());

        var json = new JsonObject();
        json.addProperty("title", title);
        json.add("ingredients", new JsonArray());
        json.addProperty("duration", duration);
        json.addProperty("ae_per_tick", power);
        json.addProperty("stage", stage);
        assertError(MatterResearchRecipe.CODEC.codec().parse(JsonOps.INSTANCE, json), message);
    }

    private static void assertError(DataResult<?> result, String expected) {
        var message = result.error().orElseThrow().message();
        assertTrue(message.contains(expected), message);
    }
}
