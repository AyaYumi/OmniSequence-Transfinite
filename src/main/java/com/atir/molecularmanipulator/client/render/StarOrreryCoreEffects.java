package com.atir.molecularmanipulator.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;

/** Shared activity clock, local phase glitches and core/building code rain; the galaxy is a shader volume. */
public final class StarOrreryCoreEffects {
    public static final double RAIN_TOP = 5.8D;
    public static final double RAIN_BOTTOM = -31.5D;
    public static final float CYCLE_SECONDS = 8F;
    private static final int ICE = 0xDBF6FF;
    // 3x5 hexadecimal characters followed by four geometric runes. Row-major masks.
    private static final int[] GLYPHS = {
        0b111_101_101_101_111, 0b010_110_010_010_111, 0b111_001_111_100_111,
        0b111_001_111_001_111, 0b101_101_111_001_001, 0b111_100_111_001_111,
        0b111_100_111_101_111, 0b111_001_010_010_010, 0b111_101_111_101_111,
        0b111_101_111_001_111, 0b010_101_111_101_101, 0b110_101_110_101_110,
        0b111_100_100_100_111, 0b110_101_101_101_110, 0b111_100_110_100_111,
        0b111_100_110_100_100, 0b010_111_010_101_010, 0b101_010_111_010_101,
        0b010_101_010_101_010, 0b100_010_111_010_001
    };

    private StarOrreryCoreEffects() {}

    /** State, not installed ring tier: idle / selected online ME engine / paid overclock. */
    public static float accretionSpeed(int activity) {
        return switch (Math.clamp(activity, 0, 2)) {
            case 1 -> 1F;
            case 2 -> 2F;
            default -> .35F;
        };
    }

    /** Integrate elapsed client time so switching speed never jumps the shader flow or falling code. */
    public static final class AccretionClock {
        private double last = Double.NaN;
        private double elapsed;
        private int activity;
        private boolean running;

        public float sample(double seconds, int nextActivity, boolean enabled) {
            if (!Double.isNaN(last) && running) {
                elapsed = (elapsed + Math.max(0D, seconds-last) * accretionSpeed(activity)) % 12000D;
            }
            last = seconds;
            activity = Math.clamp(nextActivity, 0, 2);
            running = enabled;
            return (float) elapsed;
        }
    }

    public static float cyclePhase(float time) { return (float) fract(time / (double) CYCLE_SECONDS); }

    public static float glitch(int part, float time) {
        double phase = fract(time / 4D + part * .271D);
        if (phase < .78D || phase >= .87D) return 0F;
        return (float) Math.sin((phase-.78D)/.09D*Math.PI);
    }

    public static double rainY(int column, int row, float flowTime) {
        double travel = flowTime * ((RAIN_TOP-RAIN_BOTTOM)/16D) + column * 5.713D - row * .94D;
        return RAIN_TOP - fract(travel / (RAIN_TOP-RAIN_BOTTOM)) * (RAIN_TOP-RAIN_BOTTOM);
    }

    public static int glyphMask(int glyph) { return GLYPHS[Math.floorMod(glyph, GLYPHS.length)]; }

    /** Code falls on a fixed axial cylinder, not on tumbling belts or a newly added physical tower. */
    public static void renderRain(PoseStack poses, VertexConsumer out, int lit, int quality,
            double distanceSqr, float flowTime, boolean glow) {
        if (out == null || lit <= 0 || !StarOrreryEffects.effectsVisible(quality, distanceSqr)) return;
        boolean detailed = StarOrreryEffects.isDetailed(quality, distanceSqr);
        var columns = StarOrreryRainGeometry.columns(lit, detailed);
        int rows = glow ? 1 : detailed ? 12 : 7;
        var glyphs = new NativeEffects.Glyphs(poses.last(), out);
        for (int column = 0; column < (detailed ? 12 : 6); column++) {
            var lane = columns.get(column);
            Vec3 tangent = new Vec3(lane.tangentX(), 0, lane.tangentZ());
            for (int row = 0; row < rows; row++) {
                double y = rainY(column, row, flowTime);
                double edge = Math.min(1D, Math.min(RAIN_TOP-y, y-RAIN_BOTTOM)/1.2D);
                int alpha = (int) ((glow ? 32 : 240-row*12)*Math.max(0, edge));
                if (alpha <= 0) continue;
                int mask = glyphMask(column*7+row*11+(int)Math.floor(flowTime*2D));
                int color = row == 0 ? ICE : lane.rgb();
                glyphs.add(lane.x(), y, lane.z(), tangent, mask, glow ? .13D : .105D, color, alpha);
            }
        }
        glyphs.flush();
    }

    /**
     * Code falls beside active belts and around the floating pedestal's three narrow rings.
     * The emitters are pinned to the initial layout pose: only the glyph sequence and
     * vertical head advance with {@code flowTime}; ring motion never moves their origins.
     */
    public static void renderBuildingRain(PoseStack poses, VertexConsumer out, int lit, int quality,
            double distanceSqr, float flowTime, float ringTime, boolean glow) {
        if (out == null || lit <= 0 || !StarOrreryEffects.effectsVisible(quality, distanceSqr)) return;
        boolean detailed = StarOrreryEffects.isDetailed(quality, distanceSqr);
        int rows = glow ? 1 : detailed ? 6 : 3;
        var glyphs = new NativeEffects.Glyphs(poses.last(), out);
        var lanes = StarOrreryRainGeometry.columns(lit, detailed);
        for (int index = detailed ? 12 : 6; index < lanes.size(); index++) {
            rainColumn(glyphs, lanes.get(index), flowTime, rows, glow);
        }
        glyphs.flush();
    }

    private static void rainColumn(NativeEffects.Glyphs glyphs, StarOrreryRainGeometry.Column lane,
            float flowTime, int rows, boolean glow) {
        double top = lane.top(), bottom = lane.bottom();
        int sequence = lane.sequence(), column = lane.column();
        double span = top - bottom;
        double head = top - fract(flowTime / 12D + sequence * 0.1618D) * span;
        Vec3 tangent = new Vec3(lane.tangentX(), 0D, lane.tangentZ());
        for (int row = 0; row < rows; row++) {
            double y = head - row * 0.82D;
            if (y <= bottom + 0.12D || y >= top) continue;
            double edge = Math.min(1D, Math.min(top - y, y - bottom) / 1.2D);
            int alpha = (int) ((glow ? 20 : 196 - row * 17) * Math.max(0D, edge));
            if (alpha <= 0) continue;
            int glyph = glyphMask(sequence * 11 + column * 7 + row * 13 + (int) Math.floor(flowTime * 2D));
            glyphs.add(lane.x(), y, lane.z(), tangent, glyph, glow ? 0.115D : 0.09D, lane.rgb(), alpha);
        }
    }

    /** Shared hard-edged 3x5 code glyphs; callers choose their layout, palette and activity gate. */
    public static void glyph(PoseStack.Pose pose, VertexConsumer out, Vec3 origin, Vec3 tangent,
            int mask, double pixel, int color, int alpha) {
        int packed = OmniRenderGeometry.argb(color, alpha);
        double height = -pixel + .018D;
        for (int row = 0; row < 5; row++) {
            int[] spans = StarOrreryRainGeometry.ROW_SPANS[mask >> ((4 - row) * 3) & 7];
            for (int index = 0; index < spans.length; index += 2) {
                double start = (spans[index] - 1.5D) * pixel;
                double end = (spans[index + 1] - 1.5D) * pixel - .018D;
                float startX = (float) (origin.x + tangent.x * start);
                float startZ = (float) (origin.z + tangent.z * start);
                float endX = (float) (origin.x + tangent.x * end);
                float endZ = (float) (origin.z + tangent.z * end);
                double startY = origin.y + tangent.y * start - row * pixel;
                double endY = origin.y + tangent.y * end - row * pixel;
                out.addVertex(pose, startX, (float) startY, startZ).setColor(packed);
                out.addVertex(pose, endX, (float) endY, endZ).setColor(packed);
                out.addVertex(pose, endX, (float) (endY + height), endZ).setColor(packed);
                out.addVertex(pose, startX, (float) (startY + height), startZ).setColor(packed);
            }
        }
    }

    private static double fract(double value) { return value-Math.floor(value); }
}
