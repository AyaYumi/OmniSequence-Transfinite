package com.atir.molecularmanipulator.client;

import com.atir.molecularmanipulator.client.gui.theme.OsqLayout;
import com.atir.molecularmanipulator.client.gui.theme.OsqSpriteRenderer;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.JsonOps;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.WidgetTooltipHolder;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.model.sprite.AtlasManager;
import net.minecraft.client.resources.metadata.gui.GuiMetadataSection;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.client.resources.metadata.gui.GuiSpriteScaling;
import net.minecraft.resources.Identifier;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;

/** Executes real widget code without a Minecraft client, window or OpenGL context. */
public class UiRenderRecorder extends GuiGraphicsExtractor {
    static {
        net.neoforged.testframework.junit.EphemeralTestServerProvider.grabServer();
        // Extraction needs a GUI atlas, but no window or graphics device.
        if (net.minecraft.client.Minecraft.getInstance() == null) {
            try {
                var unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
                unsafeField.setAccessible(true);
                var client = ((sun.misc.Unsafe) unsafeField.get(null)).allocateInstance(net.minecraft.client.Minecraft.class);
                var instance = net.minecraft.client.Minecraft.class.getDeclaredField("instance");
                instance.setAccessible(true);
                instance.set(null, client);
                var unsafe = (sun.misc.Unsafe) unsafeField.get(null);
                ResponsiveScreenTestFixture.set(client, "options", options("zh_cn"));
                var atlas = (SurfaceAtlas) unsafe.allocateInstance(SurfaceAtlas.class);
                var manager = (SurfaceSprites) unsafe.allocateInstance(SurfaceSprites.class);
                var textures = (SurfaceTextures) unsafe.allocateInstance(SurfaceTextures.class);
                manager.atlas = atlas;
                textures.atlas = atlas;
                var atlasField = client.getClass().getDeclaredField("atlasManager");
                atlasField.setAccessible(true);
                atlasField.set(client, manager);
                var textureField = client.getClass().getDeclaredField("textureManager");
                textureField.setAccessible(true);
                textureField.set(client, textures);
            } catch (Exception exception) { throw new ExceptionInInitializerError(exception); }
        }
    }

    private static final class Keys {
        static final net.minecraft.client.KeyMapping PICK_ITEM = new net.minecraft.client.KeyMapping(
                "key.osq.test.pickItem", com.mojang.blaze3d.platform.InputConstants.Type.MOUSE, 2,
                net.minecraft.client.KeyMapping.Category.GAMEPLAY);
    }

    static net.minecraft.client.Options options(String language) throws Exception {
        var options = ResponsiveScreenTestFixture.allocate(net.minecraft.client.Options.class);
        options.languageCode = language;
        ResponsiveScreenTestFixture.set(options, "keyPickItem", Keys.PICK_ITEM);
        return options;
    }

    private static void ensureBootstrapped() { }

    public static BufferedImage surface(JsonObject json) throws Exception {
        var entry = new OsqLayout.Entry();
        entry.sprite = json.get("sprite").getAsString();
        entry.material = json.get("material").getAsString();
        var rect = json.getAsJsonArray("rect");
        entry.x = rect.get(0).getAsFloat(); entry.y = rect.get(1).getAsFloat();
        entry.w = rect.get(2).getAsFloat(); entry.h = rect.get(3).getAsFloat();
        if (json.has("pad")) for (int i = 0; i < 4; i++) entry.pad[i] = json.getAsJsonArray("pad").get(i).getAsInt();
        return surface(entry);
    }

    /** Capture the production frame/contour vertices before GPU submission, then sample the bundled PNG.
     * Reflections are checked separately; this exposes the frame's own alpha, including translucent cards. */
    public static BufferedImage surface(OsqLayout.Entry entry) throws Exception {
        var file = Path.of("src/main/resources/assets/molecularmanipulator/textures/gui/sprites/"
                + entry.sprite.split(":", 2)[1] + ".png");
        var pixels = ImageIO.read(file.toFile());
        var metadata = JsonParser.parseString(Files.readString(Path.of(file + ".mcmeta"))).getAsJsonObject();
        var scaling = GuiSpriteScaling.CODEC.parse(JsonOps.INSTANCE,
                metadata.getAsJsonObject("gui").get("scaling")).getOrThrow();
        int width = Math.round(entry.w) + entry.pad[0] + entry.pad[2];
        int height = Math.round(entry.h) + entry.pad[1] + entry.pad[3];
        var graphics = new UiRenderRecorder();
        var client = net.minecraft.client.Minecraft.getInstance();
        var atlas = ((SurfaceSprites) client.getAtlasManager()).atlas;
        var id = Identifier.parse(entry.sprite);
        try (var contents = new SpriteContents(id, new FrameSize(pixels.getWidth(), pixels.getHeight()),
                new NativeImage(pixels.getWidth(), pixels.getHeight(), false), java.util.Optional.empty(),
                List.of(GuiMetadataSection.TYPE.withValue(new GuiMetadataSection(scaling))), java.util.Optional.empty())) {
            atlas.sprite = new SurfaceSprite(contents);
            OsqSpriteRenderer.clear();
            var frame = new OsqLayout.Entry();
            frame.x = entry.x; frame.y = entry.y; frame.pad = entry.pad;
            frame.joinedTab = entry.joinedTab;
            // Only the reflection pass branches on material kind; the frame uses the real selected sprite.
            frame.material = "card";
            var draw = Class.forName("com.atir.molecularmanipulator.client.gui.theme.OsqMaterialSurface")
                    .getDeclaredMethod("draw", GuiGraphicsExtractor.class, OsqLayout.Entry.class, Identifier.class, int.class, int.class);
            draw.setAccessible(true);
            draw.invoke(null, graphics, frame, id, width, height);
            var result = new BufferedImage(width * 4, height * 4, BufferedImage.TYPE_INT_ARGB);
            for (var blit : graphics.blits) {
                var pose = blit.pose();
                float left = pose.m20(), top = pose.m21(), right = left + pose.m00(), bottom = top + pose.m11();
                float u0 = blit.u0(), u1 = blit.u1(), v0 = blit.v0(), v1 = blit.v1();
                for (int y = Math.max(0, (int)Math.ceil(top * 4 - .5)); y < Math.min(result.getHeight(), (int)Math.ceil(bottom * 4 - .5)); y++)
                            for (int x = Math.max(0, (int)Math.ceil(left * 4 - .5)); x < Math.min(result.getWidth(), (int)Math.ceil(right * 4 - .5)); x++) {
                                float u = u0 + (u1 - u0) * ((x + .5f) / 4 - left) / (right - left);
                                float v = v0 + (v1 - v0) * ((y + .5f) / 4 - top) / (bottom - top);
                                result.setRGB(x, y, bilinear(pixels, u * pixels.getWidth() - .5f, v * pixels.getHeight() - .5f));
                            }
            }
            return result;
        } finally {
            atlas.sprite = null;
            OsqSpriteRenderer.clear();
        }
    }

    private static int bilinear(BufferedImage image, float x, float y) {
        x = Math.clamp(x, 0, image.getWidth() - 1); y = Math.clamp(y, 0, image.getHeight() - 1);
        int left = (int)x, top = (int)y, right = Math.min(left + 1, image.getWidth() - 1), bottom = Math.min(top + 1, image.getHeight() - 1);
        float dx = x - left, dy = y - top;
        int result = 0;
        for (int shift : new int[]{0, 8, 16, 24}) {
            float first = (image.getRGB(left, top) >>> shift & 255) * (1 - dx) + (image.getRGB(right, top) >>> shift & 255) * dx;
            float second = (image.getRGB(left, bottom) >>> shift & 255) * (1 - dx) + (image.getRGB(right, bottom) >>> shift & 255) * dx;
            result |= Math.round(first * (1 - dy) + second * dy) << shift;
        }
        return result;
    }

    private static final class SurfaceSprite extends TextureAtlasSprite {
        SurfaceSprite(SpriteContents contents) {
            super(Identifier.withDefaultNamespace("textures/atlas/gui.png"), contents,
                    contents.width(), contents.height(), 0, 0, 0);
        }
    }

    private static final class SurfaceSprites extends AtlasManager {
        private SurfaceAtlas atlas;
        private SurfaceSprites() { super(null, 0); }
        @Override public TextureAtlas getAtlasOrThrow(Identifier id) { return atlas; }
    }

    private static final class SurfaceTextures extends TextureManager {
        private SurfaceAtlas atlas;
        private SurfaceTextures() { super(null); }
        @Override public TextureAtlas getTexture(Identifier id) { return atlas; }
    }

    private static final class SurfaceAtlas extends TextureAtlas {
        private TextureAtlasSprite sprite;
        private SurfaceAtlas() { super(null); }
        @Override public TextureAtlasSprite getSprite(Identifier id) { return sprite; }
        @Override public com.mojang.blaze3d.textures.GpuTextureView getTextureView() { return null; }
    }

    private final List<BlitRenderState> blits = new ArrayList<>();
    @Override public void submitGuiElementRenderState(GuiElementRenderState state) {
        if (state instanceof BlitRenderState blit) blits.add(blit);
    }

    public static Matrix4f matrix(GuiGraphicsExtractor graphics) {
        var pose = graphics.pose();
        return new Matrix4f().m00(pose.m00()).m01(pose.m01()).m10(pose.m10()).m11(pose.m11())
                .m30(pose.m20()).m31(pose.m21());
    }

    public static MouseButtonEvent mouse(double x, double y) {
        return new MouseButtonEvent(x, y, new MouseButtonInfo(0, 0));
    }

    public static Tooltip tooltip(AbstractWidget widget) {
        try {
            var field = AbstractWidget.class.getDeclaredField("tooltip");
            field.setAccessible(true);
            return ((WidgetTooltipHolder) field.get(widget)).get();
        } catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
    }

    public record Text(String value, int x, int y, int color, boolean shadow, Matrix4f transform) { }
    public record Rect(int left, int top, int right, int bottom, int color, boolean selection, Matrix4f transform) { }
    public record Item(net.minecraft.world.item.ItemStack stack, int x, int y, Matrix4f transform) { }
    public final List<Text> text = new ArrayList<>();
    public final List<Rect> rects = new ArrayList<>();
    public final List<Item> items = new ArrayList<>();
    public final List<net.minecraft.client.renderer.Rect2i> scissors = new ArrayList<>();
    public int clipDepth;
    public int clips;
    public UiRenderRecorder() { super(net.minecraft.client.Minecraft.getInstance(), new net.minecraft.client.renderer.state.gui.GuiRenderState(), 0, 0); }

    @Override public void item(net.minecraft.world.item.ItemStack stack, int x, int y) {
        items.add(new Item(stack, x, y, new Matrix4f(UiRenderRecorder.matrix(this))));
    }

    @Override public void text(Font font, String value, int x, int y, int color, boolean shadow) {
        if (value == null) return;
        text.add(new Text(value, x, y, color, shadow, new Matrix4f(UiRenderRecorder.matrix(this))));
    }

    @Override public void text(Font font, FormattedCharSequence value, int x, int y, int color, boolean shadow) {
        int[] resolved = {color};
        value.accept((index, style, codePoint) -> {
            if (style.getColor() != null) resolved[0] = color & 0xFF000000 | style.getColor().getValue();
            return false;
        });
        text(font, string(value), x, y, resolved[0], shadow);
    }

    @Override public void text(Font font, Component value, int x, int y, int color, boolean shadow) {
        text(font, value.getVisualOrderText(), x, y, color, shadow);
    }

    @Override public void fill(int left, int top, int right, int bottom, int color) {
        rects.add(new Rect(left, top, right, bottom, color, false, new Matrix4f(UiRenderRecorder.matrix(this))));
    }

    @Override public void fill(RenderPipeline type, int left, int top, int right, int bottom, int color) {
        rects.add(new Rect(left, top, right, bottom, color, true, new Matrix4f(UiRenderRecorder.matrix(this))));
    }

    @Override public void enableScissor(int left, int top, int right, int bottom) {
        clipDepth++; clips++;
        var clip = new net.minecraft.client.gui.navigation.ScreenRectangle(left, top, right - left, bottom - top)
                .transformAxisAligned(pose());
        scissors.add(new net.minecraft.client.renderer.Rect2i(clip.left(), clip.top(), clip.width(), clip.height()));
    }
    @Override public void disableScissor() { clipDepth--; }

    public static String string(FormattedCharSequence sequence) {
        var result = new StringBuilder();
        sequence.accept((index, style, codePoint) -> { result.appendCodePoint(codePoint); return true; });
        return result.toString();
    }

    /** Deterministic glyph advances; tests verify drawing contracts, not a replacement game font. */
    public static final class MetricsFont extends Font {
        public MetricsFont() { super(null); ensureBootstrapped(); }
        private static int advance(int codePoint) { return codePoint >= 0x2E80 ? 9 : 6; }
        @Override public int width(String value) { return value.codePoints().map(MetricsFont::advance).sum(); }
        @Override public int width(FormattedText value) { return width(value.getString()); }
        @Override public int width(FormattedCharSequence value) { return width(string(value)); }
        @Override public String plainSubstrByWidth(String value, int width) { return plainSubstrByWidth(value, width, false); }
        @Override public String plainSubstrByWidth(String value, int width, boolean reverse) {
            int length = 0, used = 0;
            if (reverse) {
                int start = value.length();
                while (start > 0) {
                    int cp = value.codePointBefore(start);
                    if (used + advance(cp) > width) break;
                    used += advance(cp); start -= Character.charCount(cp);
                }
                return value.substring(start);
            }
            while (length < value.length()) {
                int cp = value.codePointAt(length);
                if (used + advance(cp) > width) break;
                used += advance(cp); length += Character.charCount(cp);
            }
            return value.substring(0, length);
        }
    }
}
