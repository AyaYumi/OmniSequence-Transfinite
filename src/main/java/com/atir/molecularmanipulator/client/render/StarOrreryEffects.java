package com.atir.molecularmanipulator.client.render;

import com.atir.molecularmanipulator.starcomputation.StarOrreryLayout;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.nio.ByteBuffer;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Vertex-built luminous ribbons for the star orrery belts.
 *
 * <p>All geometry is authored in a ring's local XZ plane (local +Y is the ring
 * normal), exactly like the imported OBJ belts. The renderer applies the same
 * {@link StarOrreryMotion#planeRotation moving ring-plane} transform as
 * the physical belt, then submits one depth pass and one additive pass for every
 * active ring. Nothing here cancels the ring plane or re-applies world gravity,
 * so rails and inset ornaments co-move with their belt instead of hanging.</p>
 *
 * <p>The imported belt occupies layout radius +/- .14 and Y +/- .57. The light
 * rail rides at layout radius + .20, safely outside the outer belt face, while
 * all additive thickness stays within the belt's vertical silhouette. Colors
 * follow the three star orrery tiers: green/cyan, violet, and gold.</p>
 */
public final class StarOrreryEffects {
    public static final int RINGS = StarOrreryLayout.RINGS;
    /** Radial distance from the layout radius to the centre of the light rail. */
    public static final double RAIL_CLEARANCE = .20D;
    /** Vertical half-height of the imported belt body. */
    public static final float BELT_HALF_HEIGHT = .45F;
    /** Vertical half-height including the imported belt rim. */
    public static final float BELT_RIM_HALF_HEIGHT = .57F;
    /** Full rail detail is reserved for the same close range as other effects. */
    public static final double DETAIL_DISTANCE = 112.0D;

    /** Embedded crystal ornaments stay centred on the belt's symmetry plane. */
    public static final float EMBEDDED_CRYSTAL_Y = 0F;
    /** Model-space scales: X is vertical, Y is tangent, Z is radial after the belt pose. */
    public static final float EMBEDDED_CRYSTAL_VERTICAL_SCALE = .28F;
    public static final float EMBEDDED_CRYSTAL_TANGENT_SCALE = .40F;
    public static final float EMBEDDED_CRYSTAL_RADIAL_SCALE = .18F;

    private static final double TAU = Math.PI * 2;
    private static final float CORE_RIBBON_HALF_HEIGHT = BELT_HALF_HEIGHT * .27F;
    private static final float HALO_RIBBON_HALF_HEIGHT = BELT_RIM_HALF_HEIGHT * .35F;
    private static final float PULSE_RATE = .30F;
    private static final int[] TIER_RGB = {0x63F2C4, 0xB88CFF, 0xFFD27D};
    private record Scratch(Quaternionf normal, Vector3f position, Vector3f[] a, Vector3f[] b) {}
    private static final ThreadLocal<Scratch> SCRATCH = ThreadLocal.withInitial(
            () -> new Scratch(new Quaternionf(), new Vector3f(), section(), section()));

    private static Vector3f[] section() {
        return new Vector3f[]{new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
    }

    private StarOrreryEffects() {
    }

    /** World fog controls visibility; distance only selects a cheaper geometry LOD. */
    public static boolean effectsVisible(int effectLevel, double distanceSqr) {
        return effectLevel > 0;
    }

    /** Full ribbon detail: high quality setting and close enough to resolve it. */
    public static boolean isDetailed(int effectLevel, double distanceSqr) {
        return effectLevel > 1 && distanceSqr < DETAIL_DISTANCE * DETAIL_DISTANCE;
    }

    /** Number of active rings that may receive rails; never more than verified lit rings. */
    public static int visibleRings(int litRings, int effectLevel, double distanceSqr) {
        if (!effectsVisible(effectLevel, distanceSqr)) return 0;
        return Math.clamp(litRings, 0, RINGS);
    }

    /** Tier hue: green/cyan, violet, or gold. */
    public static int tierColor(int ring) {
        return TIER_RGB[StarOrreryLayout.tierOf(ring)];
    }

    /** Belt angular direction and speed in radians per second (same value the pose uses). */
    public static float beltSpeed(int ring) {
        if (ring < 0 || ring >= RINGS) throw new IndexOutOfBoundsException("Ring " + ring);
        return (float) (.5D / Math.sqrt(ring + 1D)) * (ring % 2 == 0 ? 1F : -1F);
    }

    /** Current belt rotation in the ring plane, for a verified active belt. */
    public static float beltSpin(int ring, float time) {
        return beltSpeed(ring) * time;
    }

    /** Unlit rings retain a zero spin for callers querying their layout state. */
    public static float beltSpin(int ring, int litRings, float time) {
        validate(ring);
        return ring < Math.clamp(litRings, 0, RINGS) ? beltSpin(ring, time) : 0F;
    }

    /** Centre radius of the luminous rail, outside the imported belt's outer face. */
    public static double railRadius(int ring) {
        return StarOrreryLayout.radius(ring) + RAIL_CLEARANCE;
    }

    /** Number of inset float-crystal ornaments on one belt. */
    public static int embeddedCrystalCount(int ring) {
        validate(ring);
        return 3 + ring / 3;
    }

    /** Angle in the un-spun belt plane; the renderer applies {@link #beltSpin} separately. */
    public static double embeddedCrystalAngle(int ring, int index) {
        int count = embeddedCrystalCount(ring);
        if (index < 0 || index >= count) {
            throw new IndexOutOfBoundsException("Ornament " + index + " on ring " + ring);
        }
        return TAU * (index + .5D) / count + ring * .37D;
    }

    /** Slightly proud of the belt centre so the inset crystal remains visible. */
    public static double embeddedCrystalRadius(int ring) {
        return StarOrreryLayout.radius(ring) + .10D;
    }

    /** Y rotation that turns the model's long axis onto the belt tangent. */
    public static float embeddedCrystalYaw(int ring, int index) {
        return (float) (-embeddedCrystalAngle(ring, index) - Math.PI * .5D);
    }

    public static float embeddedCrystalX(int ring, int index) {
        return (float) (Math.cos(embeddedCrystalAngle(ring, index)) * embeddedCrystalRadius(ring));
    }

    public static float embeddedCrystalY(int ring, int index) {
        embeddedCrystalAngle(ring, index);
        return EMBEDDED_CRYSTAL_Y;
    }

    public static float embeddedCrystalZ(int ring, int index) {
        return (float) (Math.sin(embeddedCrystalAngle(ring, index)) * embeddedCrystalRadius(ring));
    }

    /**
     * Draw active rails after applying the same effect-level and distance gate
     * used by the renderer. This overload lets callers remain unaware of the
     * visible-ring count while still submitting nothing when effects are off.
     */
    public static void render(PoseStack poses, VertexConsumer out, int litRings, int effectLevel,
            double distanceSqr, float time, boolean detailed, boolean glow) {
        int rings = visibleRings(litRings, effectLevel, distanceSqr);
        if (rings == 0) return;
        render(poses, out, rings, time, detailed, glow);
    }

    /**
     * Draw all active rails in one batch. The caller supplies the already
     * shader-compatible consumer; no RenderType is switched between rings.
     */
    public static void render(PoseStack poses, VertexConsumer out, int litRings,
            float time, boolean detailed, boolean glow) {
        int rings = Math.clamp(litRings, 0, RINGS);
        if (rings == 0 || out == null) return;
        var normal = SCRATCH.get().normal;
        for (int ring = 0; ring < rings; ring++) {
            poses.pushPose();
            poses.mulPose(StarOrreryMotion.planeRotation(normal, ring, rings, time));
            renderRing(poses, out, ring, time, detailed, glow);
            poses.popPose();
        }
    }

    /**
     * Draw one belt rail. The pose must already contain the ring-plane
     * transform; this method never mutates the pose stack.
     */
    public static void renderRing(PoseStack poses, VertexConsumer out, int ring,
            float time, boolean detailed, boolean glow) {
        validate(ring);
        int color = tierColor(ring);
        PoseStack.Pose pose = poses.last();
        var rail = Rail.TEMPLATES[ring * 4 + (detailed ? 2 : 0) + (glow ? 1 : 0)];
        rail.draw(pose.pose(), out, glow, color);
        pulses(pose, out, ring, -beltSpin(ring, time), time, detailed, glow, color);
        scanArcs(pose, out, ring, time, detailed, glow, color);
    }

    // Vertex ranges in the phase-zero template: rail, data cells, panels, ticks.
    static int railEnd(int ring, boolean detailed) { return railSegments(ring, detailed) * 40; }
    static int cellsEnd(int ring, boolean detailed) { return railEnd(ring, detailed) + (detailed ? 12 : 6) * 48; }
    static int panelsEnd(int ring, boolean detailed) { return cellsEnd(ring, detailed) + (detailed ? 18 : 3) * 8; }

    static float cellDrift(int ring, float time) {
        return (float) (-Math.signum(beltSpeed(ring)) * (PULSE_RATE + ring * .015D) * time);
    }

    /**
     * Short travelling panels and calibration strokes, like the computation
     * orrery's orbital traces. Keep them on the outer belt face rather than
     * introducing floating seals or world-aligned particle clouds.
     */
    private static void scanArcs(PoseStack.Pose pose, VertexConsumer out, int ring,
            float time, boolean detailed, boolean glow, int color) {
        double radius = railRadius(ring) + .025D;
        // Positive Y rotation sends (cos(a), 0, sin(a)) to angle a - spin.
        double direction = -Math.signum(beltSpeed(ring));
        double spin = -beltSpin(ring, time);
        int panels = detailed ? 3 : 1;
        int steps = detailed ? 6 : 3;
        float height = glow ? .30F : .21F;
        for (int panel = 0; panel < panels; panel++) {
            double head = spin + direction * time * .48D + TAU * panel / panels;
            double sweep = .25D + ring * .008D;
            for (int step = 0; step < steps; step++) {
                double a = head - direction * sweep * (step + 1D) / steps;
                double b = head - direction * sweep * step / steps;
                int alpha = glow ? 14 - step : 188 - step * 10;
                arcFace(pose, out, radius, a, b, -height, height, argb(color, alpha));
            }
        }
        if (!detailed) return;
        int marks = 8 + ring / 3 * 4;
        for (int mark = 0; mark < marks; mark++) {
            double angle = spin + TAU * mark / marks;
            double half = (glow ? .09D : .045D) / radius;
            float halfHeight = mark % 2 == 0 ? .38F : .27F;
            arcFace(pose, out, radius + .005D, angle - half, angle + half,
                    -halfHeight, halfHeight, argb(color, glow ? 9 : 164));
        }
    }

    private static void arcFace(PoseStack.Pose pose, VertexConsumer out, double radius,
            double a, double b, float y0, float y1, int color) {
        float ax = (float) (Math.cos(a) * radius), az = (float) (Math.sin(a) * radius);
        float bx = (float) (Math.cos(b) * radius), bz = (float) (Math.sin(b) * radius);
        quad(pose, out, ax, y0, az, bx, y0, bz, bx, y1, bz, ax, y1, az, color);
    }

    private static int railSegments(int ring, boolean detailed) {
        double radius = StarOrreryLayout.radius(ring);
        int wanted = (int) Math.ceil(radius * (detailed ? 3D : 1.6D));
        return Math.max(detailed ? 56 : 32, Math.min(detailed ? 96 : 48, wanted));
    }

    private static void pulses(PoseStack.Pose pose, VertexConsumer out, int ring,
            float spin, float time, boolean detailed, boolean glow, int color) {
        int words = detailed ? 3 : 2;
        int bytes = detailed ? 4 : 3;
        float direction = beltSpeed(ring) >= 0 ? -1F : 1F;
        double travel = direction * (PULSE_RATE + ring * .015D);
        double radius = railRadius(ring);
        for (int word = 0; word < words; word++) {
            double head = spin + TAU * word / words + time * travel;
            for (int index = 0; index < bytes; index++) {
                double angle = head - direction * index * .34D / radius;
                int alpha = glow ? (index % 2 == 0 ? 12 : 7) : (index % 2 == 0 ? 224 : 152);
                packet(pose, out, angle, radius, .10F, .055F, .023F, argb(color, alpha));
            }
        }
    }

    /** Shared local-space strips. Only the two transformed cross sections belong to the worker. */
    private record Rail(float[] band, float[] tube, ByteBuffer packedBand, ByteBuffer packedTube) {
        Rail(float[] band, float[] tube) { this(band, tube, pack(band), pack(tube)); }

        private static ByteBuffer pack(float[] xyz) {
            if (!NativeEffects.AVAILABLE) return null;
            var data = NativeEffects.direct(xyz.length * Float.BYTES);
            data.asFloatBuffer().put(xyz);
            return data;
        }
        private static final Rail[] TEMPLATES = new Rail[RINGS * 4];
        static {
            for (int key = 0; key < TEMPLATES.length; key++) {
                int ring = key / 4;
                boolean glow = (key & 1) != 0;
                int count = railSegments(ring, (key & 2) != 0);
                double radius = railRadius(ring);
                float ribbon = (float) (radius - (glow ? .005 : .015));
                float height = glow ? HALO_RIBBON_HALF_HEIGHT : CORE_RIBBON_HALF_HEIGHT * .5F;
                float base = (float) (radius + (glow ? .005 : 0));
                float width = glow ? .035F : .014F;
                TEMPLATES[key] = new Rail(strip(count, ribbon, -height, ribbon, height),
                        strip(count, base + width, 0, base, width, base - width, 0, base, -width));
            }
        }

        private static float[] strip(int count, float... radiusHeight) {
            float[] xyz = new float[(count + 1) * radiusHeight.length / 2 * 3];
            int at = 0;
            for (int i = 0; i <= count; i++) {
                double angle = TAU * (i % count) / count;
                float c = (float) Math.cos(angle), s = (float) Math.sin(angle);
                for (int j = 0; j < radiusHeight.length; j += 2) {
                    xyz[at++] = c * radiusHeight[j];
                    xyz[at++] = radiusHeight[j + 1];
                    xyz[at++] = s * radiusHeight[j];
                }
            }
            return xyz;
        }

        void draw(Matrix4f pose, VertexConsumer out, boolean glow, int rgb) {
            if (!glow) emit(pose, out, band, packedBand, 2, argb(rgb, 140));
            emit(pose, out, tube, packedTube, 4, argb(rgb, glow ? 4 : 164));
            if (glow) emit(pose, out, band, packedBand, 2, argb(rgb, 2));
        }

        private static void emit(Matrix4f pose, VertexConsumer out, float[] xyz, ByteBuffer data, int corners, int color) {
            if (NativeEffects.strip(pose, out, data, corners, color)) return;
            var scratch = SCRATCH.get();
            var a = scratch.a; var b = scratch.b;
            for (int at = 0; at < xyz.length;) {
                boolean first = at == 0;
                for (int j = 0; j < corners; j++, at += 3)
                    pose.transformPosition(xyz[at], xyz[at + 1], xyz[at + 2], b[j]);
                if (!first) for (int j = 0; j < (corners == 2 ? 1 : 4); j++) {
                    int k = (j + 1) % corners;
                    writeQuad(out, a[j].x, a[j].y, a[j].z, b[j].x, b[j].y, b[j].z,
                            b[k].x, b[k].y, b[k].z, a[k].x, a[k].y, a[k].z, color);
                }
                var previous = a; a = b; b = previous;
            }
        }
    }

    /** A rectangular data cell, with equal spacing rather than a tapered comet tail. */
    private static void packet(PoseStack.Pose pose, VertexConsumer out, double angle,
            double radius, float tangentHalf, float verticalHalf, float radialHalf, int color) {
        float c = (float) Math.cos(angle), s = (float) Math.sin(angle);
        float cx = c * (float) radius, cz = s * (float) radius;
        float tx = -s * tangentHalf, tz = c * tangentHalf;
        float rx = c * radialHalf, rz = s * radialHalf;
        float ax = cx - tx - rx, az = cz - tz - rz;
        float bx = cx + tx - rx, bz = cz + tz - rz;
        float dx = cx - tx + rx, dz = cz - tz + rz;
        float ex = cx + tx + rx, ez = cz + tz + rz;
        float h = verticalHalf;
        quad(pose,out,ax,-h,az,bx,-h,bz,bx,h,bz,ax,h,az,color);
        quad(pose,out,ex,-h,ez,dx,-h,dz,dx,h,dz,ex,h,ez,color);
        quad(pose,out,dx,-h,dz,ax,-h,az,ax,h,az,dx,h,dz,color);
        quad(pose,out,bx,-h,bz,ex,-h,ez,ex,h,ez,bx,h,bz,color);
        quad(pose,out,ax,h,az,bx,h,bz,ex,h,ez,dx,h,dz,color);
        quad(pose,out,dx,-h,dz,ex,-h,ez,bx,-h,bz,ax,-h,az,color);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer out,
            float ax, float ay, float az, float bx, float by, float bz,
            float cx, float cy, float cz, float dx, float dy, float dz, int color) {
        // Both windings contribute to the authored blending. Transform each corner
        // once and reuse it for the reverse winding, keeping the same eight vertices.
        var matrix = pose.pose();
        var position = SCRATCH.get().position;
        matrix.transformPosition(ax, ay, az, position);
        float aX = position.x, aY = position.y, aZ = position.z;
        matrix.transformPosition(bx, by, bz, position);
        float bX = position.x, bY = position.y, bZ = position.z;
        matrix.transformPosition(cx, cy, cz, position);
        float cX = position.x, cY = position.y, cZ = position.z;
        matrix.transformPosition(dx, dy, dz, position);
        writeQuad(out, aX, aY, aZ, bX, bY, bZ, cX, cY, cZ, position.x, position.y, position.z, color);
    }

    private static void writeQuad(VertexConsumer out, float aX, float aY, float aZ, float bX, float bY, float bZ,
            float cX, float cY, float cZ, float dX, float dY, float dZ, int color) {
        out.addVertex(aX, aY, aZ).setColor(color);
        out.addVertex(bX, bY, bZ).setColor(color);
        out.addVertex(cX, cY, cZ).setColor(color);
        out.addVertex(dX, dY, dZ).setColor(color);
        out.addVertex(dX, dY, dZ).setColor(color);
        out.addVertex(cX, cY, cZ).setColor(color);
        out.addVertex(bX, bY, bZ).setColor(color);
        out.addVertex(aX, aY, aZ).setColor(color);
    }

    private static int argb(int rgb, int alpha) {
        return OmniRenderGeometry.argb(rgb, alpha);
    }

    private static void validate(int ring) {
        if (ring < 0 || ring >= RINGS) throw new IndexOutOfBoundsException("Ring " + ring);
    }
}
