package com.atir.molecularmanipulator.client.render;

import com.atir.molecularmanipulator.starcomputation.StarOrreryLayout;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Immutable layout columns and merged glyph strokes, shared by every frame and both rain passes. */
final class StarOrreryRainGeometry {
    static final int COLUMN_BYTES = 64;
    static final int GLYPHS = 20;
    static final int MAX_STROKES = 10;
    static final int GLYPH_SLOTS = MAX_STROKES + 1;
    static final int TEMPLATE_BYTES = 4 * GLYPHS * GLYPH_SLOTS * 32;
    private static final double TAU = Math.PI * 2D;
    private static final ConcurrentHashMap<Integer, List<Column>> COLUMNS = new ConcurrentHashMap<>();
    static final int[][] ROW_SPANS = {{}, {2, 3}, {1, 2}, {1, 3}, {0, 1}, {0, 1, 2, 3}, {0, 2}, {0, 3}};

    private StarOrreryRainGeometry() {}

    record Column(double x, double z, double tangentX, double tangentZ, double top, double bottom,
            int building, int column, int sequence, int rgb) {
        void write(ByteBuffer target) {
            target.putDouble(x).putDouble(z).putDouble(tangentX).putDouble(tangentZ)
                    .putDouble(top).putDouble(bottom).putInt(building).putInt(column).putInt(sequence).putInt(rgb);
        }
    }

    static List<Column> columns(int lit, boolean detailed) {
        if (lit <= 0) return List.of();
        int key = Math.min(lit, StarOrreryLayout.RINGS) * 2 + (detailed ? 1 : 0);
        return COLUMNS.computeIfAbsent(key, index -> buildColumns(index / 2, (index & 1) != 0));
    }

    private static List<Column> buildColumns(int lit, boolean detailed) {
        int columns = detailed ? 12 : 6;
        var result = new ArrayList<Column>();
        for (int column = 0; column < columns; column++) {
            double angle = TAU * column / columns;
            double radius = 3.25D + .24D * Math.sin(column * 2.3D);
            result.add(new Column(Math.cos(angle) * radius, Math.sin(angle) * radius,
                    -Math.sin(angle), Math.cos(angle), StarOrreryCoreEffects.RAIN_TOP,
                    StarOrreryCoreEffects.RAIN_BOTTOM, 0, column, column,
                    column % 3 == 0 ? 0xBF91FF : 0x71BFFF));
        }
        int ringColumns = detailed ? 4 : 2, sequence = 0;
        for (int ring = 0; ring < Math.min(lit, StarOrreryLayout.RINGS); ring++) {
            var plane = StarOrreryMotion.restRotation(new Quaternionf(),
                    StarOrreryLayout.yaw(ring), StarOrreryLayout.pitch(ring));
            double radius = StarOrreryLayout.radius(ring) + .72D;
            for (int column = 0; column < ringColumns; column++) {
                double angle = TAU * (column + (ring % 2) * .25D) / ringColumns;
                var point = plane.transform(new Vector3f((float) (Math.cos(angle) * radius), 0F,
                        (float) (Math.sin(angle) * radius)));
                double radial = Math.hypot(point.x, point.z);
                double floor = radial <= 6.7D ? -34D : radial <= 10D ? -36.75D : -38.25D;
                double top = Math.max(floor + 5D, point.y + 3.6D);
                double bottom = Math.max(floor, top - 12D - ring * .3D);
                result.add(building(point.x, point.z, top, bottom, sequence++, column,
                        StarOrreryEffects.tierColor(ring)));
            }
        }
        double[] radii = {9D, 13.1D, 16.55D};
        double[] heights = {-36.75D, StarOrreryPedestalMotion.DIAL_Y + .12D, -36.1D};
        int pedestalColumns = detailed ? 8 : 4;
        for (int ring = 0; ring < radii.length; ring++) {
            int color = StarOrreryEffects.tierColor(Math.min(ring * 3, lit - 1));
            for (int column = 0; column < pedestalColumns; column++) {
                double angle = TAU * column / pedestalColumns;
                double x = Math.cos(angle) * radii[ring], z = Math.sin(angle) * radii[ring];
                double floor = heights[ring];
                if (ring == 1) {
                    floor -= z * Math.sin(StarOrreryPedestalMotion.DIAL_TILT);
                    z *= Math.cos(StarOrreryPedestalMotion.DIAL_TILT);
                }
                result.add(building(x, z, floor + 10D, floor, sequence++, column, color));
            }
        }
        return List.copyOf(result);
    }

    private static Column building(double x, double z, double top, double bottom,
            int sequence, int column, int color) {
        var tangent = new Vec3(-z, 0D, x).normalize();
        return new Column(x, z, tangent.x, tangent.z, top, bottom, 1, column, sequence, color);
    }

    static int maxQuads(int lit, boolean detailed, boolean glow) {
        if (lit <= 0) return 0;
        int core = detailed ? 12 : 6;
        int building = Math.min(lit, StarOrreryLayout.RINGS) * (detailed ? 4 : 2) + (detailed ? 24 : 12);
        return (core * (glow ? 1 : detailed ? 12 : 7)
                + building * (glow ? 1 : detailed ? 6 : 3)) * MAX_STROKES;
    }

    /** Four pixel sizes retain the original double arithmetic before each local vertex becomes float. */
    static void writeTemplates(ByteBuffer target) {
        for (double pixel : new double[]{.105D, .13D, .09D, .115D}) {
            for (int glyph = 0; glyph < GLYPHS; glyph++) {
                int start = target.position(), count = 0;
                target.position(start + 32);
                int mask = StarOrreryCoreEffects.glyphMask(glyph);
                for (int row = 0; row < 5; row++) {
                    int[] spans = ROW_SPANS[mask >> ((4 - row) * 3) & 7];
                    for (int index = 0; index < spans.length; index += 2) {
                        target.putDouble((spans[index] - 1.5D) * pixel).putDouble((spans[index + 1] - 1.5D) * pixel - .018D)
                                .putDouble(-row * pixel).putDouble(-pixel + .018D);
                        count++;
                    }
                }
                target.putDouble(start, count);
                target.position(start + GLYPH_SLOTS * 32);
            }
        }
    }
}
