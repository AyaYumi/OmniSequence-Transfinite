package com.atir.molecularmanipulator.client.gui.theme;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.resources.metadata.gui.GuiMetadataSection;
import net.minecraft.data.AtlasIds;
import org.joml.Matrix3x2f;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.gui.GuiSpriteScaling;
import net.minecraft.resources.Identifier;

/** Batch native pixel sprites separately from filtered, continuous material frames. */
public final class OsqSpriteRenderer {
    private record Key(Identifier id, int width, int height, boolean filtered) {}
    private record Mesh(Identifier atlas, float[] vertices, boolean filtered) {}
    private static final Map<Key, Mesh> CACHE = new LinkedHashMap<>(256, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Key, Mesh> entry) { return size() > 256; }
    };

    private OsqSpriteRenderer() {}

    public static void clear() { CACHE.clear(); }

    private static TextureSetup texture(Identifier atlas, boolean filtered) {
        var texture = Minecraft.getInstance().getTextureManager().getTexture(atlas);
        var sampler = filtered ? RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR) : texture.getSampler();
        return TextureSetup.singleTexture(texture.getTextureView(), sampler);
    }

    public static void draw(GuiGraphicsExtractor graphics, Identifier id, int x, int y, int width, int height) {
        drawRegion(graphics, id, x, y, width, height, 0, 0, width, height, false);
    }

    static void drawMaterial(GuiGraphicsExtractor graphics, Identifier id, int width, int height) {
        drawMaterialRegion(graphics, id, 0, 0, width, height, 0, 0, width, height);
    }

    static void drawMaterialRegion(GuiGraphicsExtractor graphics, Identifier id, float x, float y, int width, int height,
            float left, float top, float right, float bottom) {
        drawRegion(graphics, id, x, y, width, height, left, top, right, bottom, true);
    }

    /** Crop a tessellated frame in local coordinates without adding scissors or changing its thickness. */
    private static void drawRegion(GuiGraphicsExtractor graphics, Identifier id, float x, float y, int width, int height,
            float left, float top, float right, float bottom, boolean filtered) {
        left = Math.max(0, left); top = Math.max(0, top);
        right = Math.min(width, right); bottom = Math.min(height, bottom);
        if (right <= left || bottom <= top) return;
        var mesh = CACHE.computeIfAbsent(new Key(id, width, height, filtered), OsqSpriteRenderer::build);
        if (mesh.vertices.length == 0) return;
        var setup = texture(mesh.atlas, mesh.filtered);
        var data = mesh.vertices;
        for (int i = 0; i < data.length; i += 16) {
            float l = Math.max(left, data[i]), t = Math.max(top, data[i+1]);
            float r = Math.min(right, data[i+8]), b = Math.min(bottom, data[i+5]);
            if (r <= l || b <= t) continue;
            float du = (data[i+10] - data[i+2]) / (data[i+8] - data[i]);
            float dv = (data[i+7] - data[i+3]) / (data[i+5] - data[i+1]);
            float u0 = data[i+2] + (l - data[i]) * du, u1 = data[i+2] + (r - data[i]) * du;
            float v0 = data[i+3] + (t - data[i+1]) * dv, v1 = data[i+3] + (b - data[i+1]) * dv;
            // Integer quad coordinates with a fractional transform preserve sub-pixel frame joins.
            var pose = new Matrix3x2f(graphics.pose()).translate(x + l, y + t).scale(r - l, b - t);
            graphics.submitGuiElementRenderState(new BlitRenderState(RenderPipelines.GUI_TEXTURED, setup,
                    pose, 0, 0, 1, 1, u0, u1, v0, v1, -1, graphics.peekScissorStack()));
        }
    }

    /** A fixed-size crop of the independent light field, using the same isolated linear sampling. */
    static void drawReflection(GuiGraphicsExtractor graphics, Identifier id, int fieldWidth, int fieldHeight,
            int u, int v, int x, int y, int width, int height, int color) {
        var sprite = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.GUI).getSprite(id);
        float halfU = .5f/sprite.contents().width(), halfV = .5f/sprite.contents().height();
        float u0 = sprite.getU(Math.max(halfU, u/(float)fieldWidth));
        float v0 = sprite.getV(Math.max(halfV, v/(float)fieldHeight));
        float u1 = sprite.getU(Math.min(1-halfU, (u+width)/(float)fieldWidth));
        float v1 = sprite.getV(Math.min(1-halfV, (v+height)/(float)fieldHeight));
        graphics.submitGuiElementRenderState(new BlitRenderState(RenderPipelines.GUI_TEXTURED,
                texture(sprite.atlasLocation(), true), new Matrix3x2f(graphics.pose()),
                x, y, x+width, y+height, u0, u1, v0, v1, color, graphics.peekScissorStack()));
    }

    private static Mesh build(Key key) {
        var manager = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.GUI);
        TextureAtlasSprite sprite = manager.getSprite(key.id);
        var scaling = sprite.contents().getAdditionalMetadata(GuiMetadataSection.TYPE)
                .orElse(GuiMetadataSection.DEFAULT).scaling();
        var quads = scaling instanceof GuiSpriteScaling.NineSlice slice
                ? key.filtered
                        ? OsqSpriteGeometry.frame(key.width, key.height, slice.width(), slice.height(),
                                slice.border().left(), slice.border().top(), slice.border().right(), slice.border().bottom())
                        : OsqSpriteGeometry.nineSlice(key.width, key.height, slice.width(), slice.height(),
                                slice.border().left(), slice.border().top(), slice.border().right(), slice.border().bottom())
                : scaling instanceof GuiSpriteScaling.Tile tile
                        ? OsqSpriteGeometry.tile(key.width, key.height, tile.width(), tile.height())
                        : OsqSpriteGeometry.stretch(key.width, key.height);
        float[] vertices = new float[quads.size() * 16];
        int i = 0;
        for (var quad : quads) {
            float u0 = quad.u0(), u1 = quad.u1(), v0 = quad.v0(), v1 = quad.v1();
            if (key.filtered) {
                // Stay inside each slice's texel centers: no neighboring atlas sprite or corner-row bleed.
                float du = Math.min((u1-u0)/2, .5f/sprite.contents().width());
                float dv = Math.min((v1-v0)/2, .5f/sprite.contents().height());
                u0 += du; u1 -= du; v0 += dv; v1 -= dv;
            }
            u0 = sprite.getU(u0); u1 = sprite.getU(u1);
            v0 = sprite.getV(v0); v1 = sprite.getV(v1);
            float x = quad.x(), y = quad.y(), right = x+quad.width(), bottom = y+quad.height();
            for (float value : new float[]{x,y,u0,v0, x,bottom,u0,v1, right,bottom,u1,v1, right,y,u1,v0})
                vertices[i++] = value;
        }
        return new Mesh(sprite.atlasLocation(), vertices, key.filtered);
    }
}
