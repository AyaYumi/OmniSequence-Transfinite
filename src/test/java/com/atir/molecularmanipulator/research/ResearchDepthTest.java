package com.atir.molecularmanipulator.research;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ResearchDepthTest {
    static {
        if (net.neoforged.fml.loading.LoadingModList.get() == null) {
            net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        }
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test
    void decodesSpeedAndFixedTimesAlongsideLegacyParallelism() {
        for (var timing : List.of("\"speed_multiplier\":\"256\"", "\"processing_ticks\":1",
                "\"speed_multiplier\":\"9223372036854775807\",\"processing_ticks\":1")) {
            var depth = ResearchDepth.CODEC.parse(JsonOps.INSTANCE,
                    JsonParser.parseString("{\"parallel\":\"1024\"," + timing + "}")).getOrThrow();
            assertEquals(1024, depth.parallel());
            assertEquals(timing.contains("processing_ticks") ? 1 : 2, depth.ticks(400));
            assertEquals(1, depth.ticks(73));
            assertEquals(1, depth.ticks(0));
        }
    }

    @Test
    void defaultRoundsDoubleSpeedThenFixProcessingAtOneTick() {
        assertEquals(9, ResearchDepth.DEFAULTS.size());
        int[] expectedTicks = {400, 200, 100, 50, 25, 13, 7, 4, 1};
        for (int round = 0; round < 9; round++) {
            var depth = ResearchDepth.DEFAULTS.get(round);
            assertEquals(1L << round, depth.materialMultiplier());
            assertEquals(1, depth.parallel());
            if (round < 8) assertEquals(1L << round, depth.speedMultiplier());
            assertEquals(round == 8 ? 1 : 0, depth.processingTicks());
            assertEquals(expectedTicks[round], depth.ticks(400));
        }
    }
}
