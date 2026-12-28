package com.atir.molecularmanipulator.building;

import com.atir.molecularmanipulator.network.BuildingPayloads;
import com.google.gson.JsonParser;
import io.netty.buffer.Unpooled;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class ConstructionEffectPayloadTest {
    @Test
    void constructionEffectCodecRoundTripsAndCapsFlashes() {
        var id = UUID.randomUUID();
        var dim = ResourceLocation.withDefaultNamespace("overworld");
        var controller = new BlockPos(12, 64, -8);
        var flashes = new ArrayList<BlockPos>();
        for (int i = 0; i < 30; i++) {
            flashes.add(new BlockPos(i, 65, -i));
        }
        var original = new BuildingPayloads.ConstructionEffect(
                id, dim, controller, -10, 60, -20, 30, 88, 22,
                BuildingPayloads.EFFECT_BUILDING, 0.42F, flashes);

        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY, null);
        BuildingPayloads.ConstructionEffect.CODEC.encode(buf, original);
        var decoded = BuildingPayloads.ConstructionEffect.CODEC.decode(buf);

        assertEquals(id, decoded.id());
        assertEquals(dim, decoded.dimension());
        assertEquals(controller, decoded.controller());
        assertEquals(-10, decoded.minX());
        assertEquals(60, decoded.minY());
        assertEquals(-20, decoded.minZ());
        assertEquals(30, decoded.maxX());
        assertEquals(88, decoded.maxY());
        assertEquals(22, decoded.maxZ());
        assertEquals(BuildingPayloads.EFFECT_BUILDING, decoded.stage());
        assertEquals(0.42F, decoded.progress(), 1.0E-5F);
        assertEquals(24, decoded.flashes().size());
        assertEquals(flashes.subList(0, 24), decoded.flashes());
    }

    @Test
    void boundsForPositionsComputesTightEnvelopeAndFallback() {
        var fallback = new BlockPos(5, 70, 9);
        var empty = ConstructionEffectEmitter.boundsForPositions(fallback, List.of());
        assertEquals(new ConstructionEffectEmitter.Bounds(5, 70, 9, 5, 70, 9), empty);

        var bounds = ConstructionEffectEmitter.boundsForPositions(fallback, List.of(
                new BlockPos(-4, 62, 10),
                new BlockPos(18, 95, -7),
                new BlockPos(3, 74, 2)
        ));
        assertEquals(new ConstructionEffectEmitter.Bounds(-4, 62, -7, 18, 95, 10), bounds);
    }

    @Test
    void hologramBlueprintShaderResourcesExistAndDeclareUniforms() throws Exception {
        try (var jsonStream = getClass().getResourceAsStream(
                "/assets/molecularmanipulator/shaders/core/hologram_blueprint.json");
             var vshStream = getClass().getResourceAsStream(
                     "/assets/molecularmanipulator/shaders/core/hologram_blueprint.vsh");
             var fshStream = getClass().getResourceAsStream(
                     "/assets/molecularmanipulator/shaders/core/hologram_blueprint.fsh")) {
            assertNotNull(jsonStream, "hologram_blueprint.json missing");
            assertNotNull(vshStream, "hologram_blueprint.vsh missing");
            assertNotNull(fshStream, "hologram_blueprint.fsh missing");

            var root = JsonParser.parseReader(new InputStreamReader(jsonStream, StandardCharsets.UTF_8)).getAsJsonObject();
            var uniforms = root.getAsJsonArray("uniforms");
            var names = new ArrayList<String>();
            uniforms.forEach(e -> names.add(e.getAsJsonObject().get("name").getAsString()));
            assertTrue(names.contains("SectionOrigin"));
            assertTrue(names.contains("ScanY"));
            assertTrue(names.contains("GameTime"));
            assertTrue(names.contains("ChunkOffset"));
        }
        String[] proceduralShaders = {
                "construction_sky_sea",
                "construction_starflare",
                "construction_star_link"
        };
        try (var skyVsh = getClass().getResourceAsStream(
                     "/assets/molecularmanipulator/shaders/core/construction_sky_sea.vsh");
             var quadVsh = getClass().getResourceAsStream(
                     "/assets/molecularmanipulator/shaders/core/construction_quad.vsh")) {
            assertNotNull(skyVsh, "construction_sky_sea.vsh missing");
            assertNotNull(quadVsh, "construction_quad.vsh missing");
        }
        for (String name : proceduralShaders) {
            try (var jsonStream = getClass().getResourceAsStream(
                    "/assets/molecularmanipulator/shaders/core/" + name + ".json");
                 var fshStream = getClass().getResourceAsStream(
                         "/assets/molecularmanipulator/shaders/core/" + name + ".fsh")) {
                assertNotNull(jsonStream, name + ".json missing");
                assertNotNull(fshStream, name + ".fsh missing");

                var root = JsonParser.parseReader(new InputStreamReader(jsonStream, StandardCharsets.UTF_8)).getAsJsonObject();
                var uniforms = root.getAsJsonArray("uniforms");
                var names = new ArrayList<String>();
                uniforms.forEach(e -> names.add(e.getAsJsonObject().get("name").getAsString()));
                assertTrue(names.contains("GameTime"), name + " missing GameTime");
                assertTrue(names.contains("ColorModulator"), name + " missing ColorModulator");
                assertTrue(names.contains("FogStart"), name + " missing FogStart");
                assertTrue(names.contains("FogEnd"), name + " missing FogEnd");
            }
        }
    }
}
