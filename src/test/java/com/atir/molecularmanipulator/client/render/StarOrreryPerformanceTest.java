package com.atir.molecularmanipulator.client.render;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class StarOrreryPerformanceTest {
    @AfterEach void reset() { StarOrreryPerformance.clear(); }
    @Test void idleFrameAndBudgetResetDoNotRequireAnOpenGlContext() {
        for (int i = 0; i < 12; i++) StarOrreryPerformance.budget(6_000_000);
        StarOrreryPerformance.finishFrame();
        assertEquals(1, StarOrreryPerformance.pressure());
        StarOrreryPerformance.clear();
        assertEquals(0, StarOrreryPerformance.pressure());
    }
    @Test void pressureRequiresSustainedLoadAndRecoversGradually() {
        for (int i = 0; i < 11; i++) StarOrreryPerformance.budget(6_000_000);
        assertEquals(0, StarOrreryPerformance.pressure());
        for (int i = 0; i < 18; i++) StarOrreryPerformance.budget(6_000_000);
        assertEquals(2, StarOrreryPerformance.pressure());
        var bounds = new SingularityLensProjection.ScreenBounds(0, 0, 640, 480);
        assertEquals(1F, StarOrreryNebulaRenderer.samplingDetail(2, 80 * 80, bounds));
        assertEquals(-1F, StarOrreryNebulaRenderer.samplingDetail(2, 128 * 128, bounds));
        for (int i = 0; i < 45; i++) StarOrreryPerformance.budget(1_000_000);
        assertEquals(1, StarOrreryPerformance.pressure());
        assertEquals(0F, StarOrreryNebulaRenderer.samplingDetail(2, 128 * 128, bounds));
        assertEquals(-1F, StarOrreryNebulaRenderer.samplingDetail(2, 192 * 192, bounds));
        for (int i = 0; i < 45; i++) StarOrreryPerformance.budget(1_000_000);
        assertEquals(0, StarOrreryPerformance.pressure());
        assertEquals(0F, StarOrreryNebulaRenderer.samplingDetail(2, 192 * 192, bounds));
    }

    @Test void sharedDepthCoversEachPaddedRegionEvenWithDisjointViews() {
        var a = new SingularityLensProjection.ScreenBounds(30, 2, 70, 20);
        var b = new SingularityLensProjection.ScreenBounds(3, 50, 14, 28);
        var combined = StarOrreryNebulaRenderer.union(a, b);
        assertEquals(new SingularityLensProjection.ScreenBounds(3, 2, 97, 76), combined);
        assertEquals(combined, StarOrreryNebulaRenderer.union(b, a));
    }
}
