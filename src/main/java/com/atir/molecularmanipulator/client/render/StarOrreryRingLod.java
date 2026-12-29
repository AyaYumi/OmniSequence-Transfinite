package com.atir.molecularmanipulator.client.render;

import com.atir.molecularmanipulator.MolecularManipulator;
import com.atir.molecularmanipulator.starcomputation.StarOrreryLayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.neoforged.neoforge.client.model.quad.BakedColors;
import net.neoforged.neoforge.client.model.quad.BakedNormals;
import org.joml.Vector3f;

/** Synthetic keys stay inside the renderer's bake cache, never the resource manager. */
record StarOrreryRingLod(int ring, boolean far) {
    private static final String[][] PARTS = new String[StarOrreryLayout.RINGS][];
    private static final Map<String, StarOrreryRingLod> VARIANTS = new HashMap<>();
    static {
        for (int i = 0; i < PARTS.length; i++) {
            String base = "ring_" + (i + 1);
            PARTS[i] = new String[]{base, base + "_mid", base + "_far"};
            VARIANTS.put(PARTS[i][1], new StarOrreryRingLod(i, false));
            VARIANTS.put(PARTS[i][2], new StarOrreryRingLod(i, true));
        }
    }

    static String part(int ring, int effects, double distanceSqr) {
        // The nearest possible edge stays detailed even when the core is already distant.
        double radius = StarOrreryLayout.radius(ring) + .15;
        double mid = radius + (effects > 1 ? 112 : effects == 1 ? 64 : 40);
        double far = radius + (effects > 1 ? 224 : effects == 1 ? 144 : 96);
        return PARTS[ring][distanceSqr < mid * mid ? 0 : distanceSqr < far * far ? 1 : 2];
    }

    static StarOrreryRingLod variant(String part) { return VARIANTS.get(part); }
    String base() { return PARTS[ring][0]; }

    List<BakedQuad> simplify(String form, List<BakedQuad> original) {
        var body = MolecularManipulator.id("block/star_orrery/" + form + "/filigree");
        var rim = MolecularManipulator.id("block/star_orrery/" + form + "/metal");
        TextureAtlasSprite filigree = null, metal = null;
        for (var quad : original) {
            var sprite = quad.materialInfo().sprite();
            var name = sprite.contents().name();
            if (name.equals(body)) filigree = sprite;
            else if (name.equals(rim)) metal = sprite;
            else return original;
        }
        if (filigree == null || metal == null || original.size() <= faceCount()) return original;
        return bake(filigree, metal);
    }

    private int segments() { return far ? 48 : 80; }
    private int faceCount() { return segments() * (far ? 4 : 8); }

    List<BakedQuad> bake(TextureAtlasSprite filigree, TextureAtlasSprite metal) {
        var result = new ArrayList<BakedQuad>(faceCount());
        float radius = (float) StarOrreryLayout.radius(ring);
        float inner = radius - .14F, outer = radius + .14F;
        float height = StarOrreryEffects.BELT_RIM_HALF_HEIGHT;
        float body = far ? height : StarOrreryEffects.BELT_HALF_HEIGHT;
        var first = new Vector3f(1, 0, 0);
        var a = first;
        for (int i = 1; i <= segments(); i++) {
            double angle = Math.TAU * i / segments();
            var b = i == segments() ? first : new Vector3f((float) Math.cos(angle), 0, (float) Math.sin(angle));
            for (int side = 1; side >= -1; side -= 2) {
                var start = side == 1 ? a : b;
                var end = side == 1 ? b : a;
                float r = side == 1 ? outer : inner;
                result.add(face(filigree, start, end, r, -body, r, body));
                if (!far) {
                    result.add(face(metal, start, end, r, -height, r, -body));
                    result.add(face(metal, start, end, r, body, r, height));
                }
                result.add(face(metal, start, end, outer, height * side, inner, height * side));
            }
            a = b;
        }
        return List.copyOf(result);
    }

    private static BakedQuad face(TextureAtlasSprite sprite, Vector3f a, Vector3f b,
            float r0, float y0, float r1, float y1) {
        var normal = new Vector3f(a).add(b).normalize().mul(y1 - y0);
        normal.y = r0 - r1;
        if (a.x * b.z < a.z * b.x) normal.negate();
        normal.normalize();
        int packed = (Math.round(normal.x * 127) & 255) | (Math.round(normal.y * 127) & 255) << 8
                | (Math.round(normal.z * 127) & 255) << 16;
        Vector3f[] positions = new Vector3f[4];
        long[] uv = new long[4];
        for (int i = 0; i < 4; i++) {
            var axis = i < 2 ? a : b;
            boolean upper = i == 1 || i == 2;
            float r = upper ? r1 : r0;
            positions[i] = new Vector3f(axis.x * r, upper ? y1 : y0, axis.z * r);
            if (sprite != null) uv[i] = UVPair.pack(i < 2 ? sprite.getU0() : sprite.getU1(), upper ? sprite.getV0() : sprite.getV1());
        }
        var material = new BakedQuad.MaterialInfo(sprite, ChunkSectionLayer.CUTOUT,
                sprite == null ? null : Sheets.cutoutBlockItemSheet(), -1, true, 0, true);
        return new BakedQuad(positions[0], positions[1], positions[2], positions[3], uv[0], uv[1], uv[2], uv[3],
                Direction.getApproximateNearest(normal.x, normal.y, normal.z), material, new BakedNormals.PerQuad(packed), BakedColors.DEFAULT);
    }
}
