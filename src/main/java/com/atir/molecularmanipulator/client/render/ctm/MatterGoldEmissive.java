package com.atir.molecularmanipulator.client.render.ctm;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.ARGB;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.client.model.geom.builders.UVPair;
import net.neoforged.neoforge.client.model.quad.MutableQuad;

/** Partitions final CTM faces at original texel boundaries; gold and fluid-port blue markings are full-bright. */
public final class MatterGoldEmissive {
    private final Map<TextureAtlasSprite, List<Region>> masks = Collections.synchronizedMap(new IdentityHashMap<>());
    private final Map<BakedQuad, List<BakedQuad>> quads = Collections.synchronizedMap(new IdentityHashMap<>());
    private record Region(int x0, int y0, int x1, int y1, boolean emissive) {}

    public List<BakedQuad> apply(List<BakedQuad> source) {
        if (source.isEmpty()) return source;
        var result = new ArrayList<BakedQuad>();
        boolean changed = false;
        for (var quad : source) {
            var fragments = quads.computeIfAbsent(quad, this::partition);
            changed |= fragments.size() != 1 || fragments.getFirst() != quad;
            result.addAll(fragments);
        }
        return changed ? List.copyOf(result) : source;
    }

    /** NativeImage stores ABGR. Neutral pearl/silver and transparent texels never enter the emissive mask. */
    public static boolean isGoldPixel(int abgr) {
        int alpha = abgr >>> 24, red = abgr & 255, green = abgr >>> 8 & 255, blue = abgr >>> 16 & 255;
        return alpha >= 128 && red >= 100 && green >= 85 && red - blue >= 20
                && green - blue >= 7 && red >= green - 4 && red - green <= 75;
    }

    public static boolean isBluePixel(int abgr) {
        int alpha = abgr >>> 24, red = abgr & 255, green = abgr >>> 8 & 255, blue = abgr >>> 16 & 255;
        return alpha >= 128 && blue >= 70 && green >= 50 && blue - red >= 25
                && blue - green >= 12 && green - red >= 12;
    }

    /** Purple line accents used by the single-block Molecular Manipulator. */
    public static boolean isPurplePixel(int abgr) {
        int alpha = abgr >>> 24, red = abgr & 255, green = abgr >>> 8 & 255, blue = abgr >>> 16 & 255;
        return alpha >= 128 && red >= 120 && blue >= 120
                && red - green >= 20 && blue - green >= 20;
    }

    public static boolean isEmissivePixel(Identifier texture, int abgr) {
        if (!texture.getNamespace().equals("molecularmanipulator")) return false;
        if (texture.getPath().equals("block/molecular_manipulator")) return isPurplePixel(abgr);
        if (!texture.getPath().startsWith("block/matter_fabrication_")) return false;
        boolean fluidPort = texture.getPath().equals("block/matter_fabrication_fluid_input")
                || texture.getPath().equals("block/matter_fabrication_fluid_output");
        return isGoldPixel(abgr) || fluidPort && isBluePixel(abgr);
    }

    private static boolean isEmissivePixel(Identifier texture, int abgr, int x, int y) {
        if (texture.getPath().equals("block/matter_fabrication_controller")
                || texture.getPath().equals("block/matter_fabrication_controller_on")) {
            // The center panel has a dark bronze base that is intentionally not emissive.
            // Keep only the brighter glyph/highlight pixels inside that panel.
            if (x >= 3 && x <= 12 && y >= 3 && y <= 11) {
                int red = abgr & 255, green = abgr >>> 8 & 255;
                return isGoldPixel(abgr) && red >= 180 && green >= 145;
            }
        }
        return isEmissivePixel(texture, abgr);
    }

    public static boolean isEmissive(BakedQuad quad) {
        var material = quad.materialInfo();
        return !material.shade() && !material.ambientOcclusion() && material.lightEmission() == 15;
    }

    private List<Region> mask(TextureAtlasSprite sprite) {
        var contents = sprite.contents();
        if (!contents.name().getNamespace().equals("molecularmanipulator")
                || !(contents.name().getPath().startsWith("block/matter_fabrication_")
                || contents.name().getPath().equals("block/molecular_manipulator"))
                || contents.width() != 16 || contents.height() != 16) return List.of();
        var image = contents.getOriginalImage();
        if (image.getWidth() % 16 != 0 || image.getHeight() % 16 != 0) return List.of();
        int columns = image.getWidth() / 16;
        int[] frames = image.getWidth() == 16 && image.getHeight() == 16
                ? new int[]{0} : contents.getUniqueFrames().toIntArray();
        boolean[][] emissive = new boolean[16][16], used = new boolean[16][16];
        boolean any = false;
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            // Geometry is cached, so only material that stays emissive in every played frame
            // can be full-bright. This keeps the neutral shell dark while highlights move.
            boolean stable = frames.length > 0;
            for (int frame : frames) {
                if (!isEmissivePixel(contents.name(), ARGB.toABGR(image.getPixel(
                        x + frame % columns * 16, y + frame / columns * 16)), x, y)) {
                    stable = false;
                    break;
                }
            }
            emissive[y][x] = stable;
            any |= emissive[y][x];
        }
        if (!any) return List.of();
        var result = new ArrayList<Region>();
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            if (used[y][x]) continue;
            boolean type = emissive[y][x];
            int right = x + 1;
            while (right < 16 && !used[y][right] && emissive[y][right] == type) right++;
            int bottom = y + 1;
            outer: while (bottom < 16) {
                for (int i = x; i < right; i++) if (used[bottom][i] || emissive[bottom][i] != type) break outer;
                bottom++;
            }
            for (int row = y; row < bottom; row++) for (int col = x; col < right; col++) used[row][col] = true;
            result.add(new Region(x, y, right, bottom, type));
        }
        return List.copyOf(result);
    }

    private List<BakedQuad> partition(BakedQuad source) {
        var sprite = source.materialInfo().sprite();
        var regions = masks.computeIfAbsent(sprite, this::mask);
        if (regions.isEmpty()) return List.of(source);
        float[] us = new float[4], vs = new float[4];
        float minU = Float.POSITIVE_INFINITY, maxU = Float.NEGATIVE_INFINITY, minV = minU, maxV = maxU;
        for (int i = 0; i < 4; i++) {
            us[i] = (UVPair.unpackU(source.packedUV(i)) - sprite.getU0()) / (sprite.getU1() - sprite.getU0());
            vs[i] = (UVPair.unpackV(source.packedUV(i)) - sprite.getV0()) / (sprite.getV1() - sprite.getV0());
            minU = Math.min(minU, us[i]); maxU = Math.max(maxU, us[i]);
            minV = Math.min(minV, vs[i]); maxV = Math.max(maxV, vs[i]);
        }
        if (!Float.isFinite(minU + maxU + minV + maxV) || maxU - minU < 1e-6F || maxV - minV < 1e-6F
                || minU < -1e-4F || minV < -1e-4F || maxU > 1.0001F || maxV > 1.0001F) return List.of(source);
        int[] corners = {-1, -1, -1, -1}, ux = new int[4], vy = new int[4];
        for (int i = 0; i < 4; i++) {
            float u = (us[i] - minU) / (maxU - minU), v = (vs[i] - minV) / (maxV - minV);
            if (Math.min(Math.abs(u), Math.abs(1-u)) > 1e-4F || Math.min(Math.abs(v), Math.abs(1-v)) > 1e-4F) return List.of(source);
            ux[i] = Math.round(u); vy[i] = Math.round(v);
            int corner = ux[i] + 2 * vy[i];
            if (corners[corner] != -1) return List.of(source);
            corners[corner] = i;
        }
        var result = new ArrayList<BakedQuad>();
        boolean hasEmissive = false;
        for (var region : regions) {
            float u0 = Math.max(minU, region.x0() / 16F), u1 = Math.min(maxU, region.x1() / 16F);
            float v0 = Math.max(minV, region.y0() / 16F), v1 = Math.min(maxV, region.y1() / 16F);
            if (u1 - u0 < 1e-7F || v1 - v0 < 1e-7F) continue;
            var output = new MutableQuad().setFrom(source);
            if (region.emissive()) output.setLightEmission(15).setShade(false).setAmbientOcclusion(false);
            for (int i = 0; i < 4; i++) {
                float u = ux[i] == 0 ? u0 : u1, v = vy[i] == 0 ? v0 : v1;
                float x = (u-minU)/(maxU-minU), y = (v-minV)/(maxV-minV);
                var a = new org.joml.Vector3f(source.position(corners[0])).lerp(source.position(corners[1]), x);
                var b = new org.joml.Vector3f(source.position(corners[2])).lerp(source.position(corners[3]), x);
                output.setPosition(i, a.lerp(b, y)).setColor(i, color(source, corners, x, y));
                output.setUv(i, sprite.getU(u), sprite.getV(v));
            }
            hasEmissive |= region.emissive();
            result.add(output.toBakedQuad());
        }
        return hasEmissive ? List.copyOf(result) : List.of(source);
    }

    static int color(BakedQuad source, int[] corners, float x, float y) {
        var colors = source.bakedColors();
        int result = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            double a = colors.color(corners[0]) >>> shift & 255;
            double b = colors.color(corners[1]) >>> shift & 255;
            double c = colors.color(corners[2]) >>> shift & 255;
            double d = colors.color(corners[3]) >>> shift & 255;
            result |= (int)Math.round((a + (b-a)*x)*(1-y) + (c + (d-c)*x)*y) << shift;
        }
        return result;
    }
}
