package com.atir.molecularmanipulator.client.render;

import static org.junit.jupiter.api.Assertions.*;

import com.atir.molecularmanipulator.starcomputation.StarOrreryLayout;
import java.util.HashSet;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class StarOrreryRingLodTest {
    @Test void keysAreSharedButNeverAliasOtherRingsOrDetailLevels() {
        var keys = new HashSet<String>();
        for (int ring = 0; ring < StarOrreryLayout.RINGS; ring++) {
            String base = StarOrreryRingLod.part(ring, 0, 40 * 40);
            assertEquals("ring_" + (ring + 1), base);
            assertNull(StarOrreryRingLod.variant(base));
            assertTrue(keys.add(base));
            for (int effects = 0; effects < 3; effects++) {
                int start = new int[]{40, 64, 112}[effects];
                assertSame(base, StarOrreryRingLod.part(ring, effects, Math.pow(start + StarOrreryLayout.radius(ring), 2)));
                String mid = StarOrreryRingLod.part(ring, effects, Math.pow(start + 34, 2));
                String far = StarOrreryRingLod.part(ring, effects, 512 * 512);
                assertEquals(base, StarOrreryRingLod.variant(mid).base());
                assertFalse(StarOrreryRingLod.variant(mid).far());
                assertTrue(StarOrreryRingLod.variant(far).far());
                assertEquals(effects == 0, keys.add(mid));
                assertEquals(effects == 0, keys.add(far));
            }
        }
    }

    @Test void closedBeltsKeepAuthoredBoundsAndOutwardNormalsForBothSimplifiedMeshes() {
        for (int ring = 0; ring < StarOrreryLayout.RINGS; ring++) for (boolean far : new boolean[]{false, true}) {
            var quads = new StarOrreryRingLod(ring, far).bake(null, null);
            assertEquals(far ? 192 : 640, quads.size());
            double radius = StarOrreryLayout.radius(ring);
            var edges = new HashSet<java.util.List<Vector3f>>();
            for (var quad : quads) {
                int[] data = quad.getVertices();
                var p = new Vector3f[4];
                for (int i = 0; i < 4; i++) {
                    p[i] = new Vector3f(Float.intBitsToFloat(data[i*8]), Float.intBitsToFloat(data[i*8+1]),
                            Float.intBitsToFloat(data[i*8+2]));
                    assertEquals(.14, Math.abs(Math.hypot(p[i].x, p[i].z) - radius), 1e-5);
                    assertTrue(Math.abs(p[i].y) <= StarOrreryEffects.BELT_RIM_HALF_HEIGHT);
                }
                for (int i = 0; i < 4; i++) {
                    var a = p[i]; var b = p[(i + 1) % 4];
                    if (!edges.remove(java.util.List.of(b, a))) assertTrue(edges.add(java.util.List.of(a, b)));
                }
                var normal = new Vector3f(p[1]).sub(p[0]).cross(new Vector3f(p[2]).sub(p[0])).normalize();
                var encoded = new Vector3f((byte) data[7], (byte) (data[7] >> 8), (byte) (data[7] >> 16)).normalize();
                assertTrue(normal.dot(encoded) > .999F);
                var radial = new Vector3f(p[0].x, 0, p[0].z);
                assertTrue(Math.abs(normal.y) > .5F ? normal.y * p[0].y > 0 : normal.dot(radial) * (radial.length() - radius) > 0);
            }
            assertTrue(edges.isEmpty(), "Every edge must have a reverse partner");
        }
    }
}
