package com.atir.molecularmanipulator.client;

import com.atir.molecularmanipulator.client.gui.theme.OsqFonts;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.font.GlyphBitmap;
import com.mojang.blaze3d.font.UnbakedGlyph;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import com.mojang.blaze3d.font.GlyphProvider;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.StringSplitter;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.glyphs.SpecialGlyphs;
import net.minecraft.client.gui.font.providers.GlyphProviderDefinition;
import net.minecraft.client.gui.font.providers.UnihexProvider;
import net.minecraft.client.resources.IndexedAssetSource;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.VanillaPackResourcesBuilder;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.ReloadableResourceManager;

/**
 * Headless, real Minecraft default-font metrics. Uses the existing game resource JAR and indexed
 * asset cache (including the nonempty Unifont definition); never synthesizes or copies font data.
 * Like the live UI fixtures, this temporarily replaces client globals and must not run in parallel.
 */
public final class VanillaFontTestFixture implements AutoCloseable {
    public static final Identifier DEFAULT_FONT = Identifier.withDefaultNamespace("default");
    public final ReloadableResourceManager resources = new ReloadableResourceManager(PackType.CLIENT_RESOURCES);
    public final Font font;
    private final FileSystem resourceJar;
    private final Map<Identifier, List<GlyphProvider>> providers = new HashMap<>();
    private final List<GlyphProvider> loadedProviders = new ArrayList<>();
    private final Map<GlyphInfo, UnbakedGlyph> sourceGlyphs = new java.util.IdentityHashMap<>();
    private final Map<GlyphInfo, float[]> inkBounds = new java.util.IdentityHashMap<>();
    private final Set<Identifier> loading = new HashSet<>();
    private final Object oldResources, oldFont, oldOptions;
    private final Language oldLanguage;

    public VanillaFontTestFixture(String language) throws Exception {
        Class.forName(UiRenderRecorder.class.getName());
        var assets = assetDirectory();
        var index = assetIndex(assets);
        Path gameJar;
        try (var paths = Files.list(Path.of("build/moddev/artifacts"))) {
            gameJar = paths.filter(path -> path.getFileName().toString().matches("minecraft-patched-[0-9.]+[.]jar"))
                    .findFirst().orElseThrow(() -> new IOException("Missing patched Minecraft resources JAR"));
        }
        resourceJar = FileSystems.newFileSystem(gameJar, Map.of());
        try {
            var packs = new ArrayList<net.minecraft.server.packs.PackResources>();
            packs.add(new VanillaPackResourcesBuilder().exposeNamespace("minecraft")
                    .pushUniversalPath(resourceJar.getPath("/"))
                    // The JAR's include/unifont.json is intentionally empty. Indexed assets override it.
                    .pushAssetPath(PackType.CLIENT_RESOURCES, IndexedAssetSource.createIndexFs(assets, index))
                    .build(location("vanilla")));
            var ae2 = Path.of(appeng.core.localization.ButtonToolTips.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            packs.add(new FilePackResources.FileResourcesSupplier(ae2).openPrimary(location("ae2")));
            packs.add(new PathPackResources(location("base"), Path.of("src/main/resources")));
            var field = ReloadableResourceManager.class.getDeclaredField("resources");
            field.setAccessible(true);
            field.set(resources, new MultiPackResourceManager(PackType.CLIENT_RESOURCES, packs));
            // Fail before changing client globals if the real font chain or cached assets cannot load.
            providers(DEFAULT_FONT);
            if (!(providerFor(DEFAULT_FONT, '熵') instanceof UnihexProvider))
                throw new IOException("Indexed Minecraft Unifont did not override the empty JAR definition");
        } catch (Exception | Error exception) {
            loadedProviders.forEach(GlyphProvider::close);
            resources.close();
            resourceJar.close();
            throw exception;
        }

        var client = Minecraft.getInstance();
        var field = Minecraft.class.getDeclaredField("resourceManager");
        field.setAccessible(true);
        oldResources = field.get(client);
        oldFont = client.font;
        oldOptions = client.options;
        oldLanguage = Language.getInstance();
        field.set(client, resources);
        var options = UiRenderRecorder.options(language);
        ResponsiveScreenTestFixture.set(client, "options", options);
        Language.inject(ClientLanguage.loadFrom(resources, List.of(language), false));
        var splitter = new StringSplitter((codepoint, style) -> glyph(((net.minecraft.network.chat.FontDescription.Resource) style.getFont()).id(), codepoint).getAdvance());
        font = new Font(null) {
            @Override public StringSplitter getSplitter() { return splitter; }
        };
        // Native EditBox's substring helpers also read Font's private splitter field directly.
        ResponsiveScreenTestFixture.set(font, "splitter", splitter);
        ResponsiveScreenTestFixture.set(client, "font", font);
        OsqFonts.clearInkMetrics();
    }

    private static PackLocationInfo location(String id) {
        return new PackLocationInfo(id, Component.literal(id), PackSource.DEFAULT, Optional.empty());
    }

    private static Path assetDirectory() {
        String gradleHome = System.getProperty("gradle.user.home", System.getenv("GRADLE_USER_HOME"));
        var home = gradleHome == null ? Path.of(System.getProperty("user.home"), ".gradle") : Path.of(gradleHome);
        return Path.of(System.getProperty("osq.test.minecraftAssets", home.resolve("caches/neoformruntime/assets").toString()));
    }

    private static String assetIndex(Path assets) throws IOException {
        var properties = new java.util.Properties();
        try (var stream = Files.newInputStream(Path.of("build/moddev/minecraft_assets.properties"))) {
            properties.load(stream);
        }
        var expected = properties.getProperty("asset_index") + ".json";
        try (var paths = Files.list(assets.resolve("indexes"))) {
            var indexes = paths.filter(path -> path.getFileName().toString().equals(expected))
                    .toList();
            for (var path : indexes) {
                try (var reader = Files.newBufferedReader(path)) {
                    var objects = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("objects");
                    if (objects == null || !objects.has("minecraft/font/include/unifont.json")
                            || !objects.has("minecraft/font/unifont.zip")) continue;
                    for (var entry : objects.entrySet()) if (entry.getKey().startsWith("minecraft/font/")) {
                        String hash = entry.getValue().getAsJsonObject().get("hash").getAsString();
                        var object = assets.resolve("objects/" + hash.substring(0, 2) + "/" + hash);
                        if (!Files.isRegularFile(object)) throw new IOException("Missing indexed Minecraft font asset: " + object);
                    }
                    return path.getFileName().toString().replaceFirst("\\.json$", "");
                }
            }
        }
        throw new IOException("No Minecraft asset index with the real Unifont providers in " + assets);
    }

    private List<GlyphProvider> providers(Identifier face) {
        var cached = providers.get(face);
        if (cached != null) return cached;
        if (!loading.add(face)) throw new AssertionError("Cyclic Minecraft font reference: " + face);
        try (var reader = resources.openAsReader(face.withPrefix("font/").withSuffix(".json"))) {
            var result = new ArrayList<GlyphProvider>();
            var definition = JsonParser.parseReader(reader).getAsJsonObject();
            for (var item : definition.getAsJsonArray("providers")) {
                // Conditional.CODEC uses GlyphProviderDefinition.MAP_CODEC and honors vanilla's
                // default options: bitmap enabled, Japanese variants and forced Unicode disabled.
                var conditional = GlyphProviderDefinition.Conditional.CODEC.parse(JsonOps.INSTANCE, item).getOrThrow();
                if (!conditional.filter().apply(Set.of())) continue;
                var unpacked = conditional.definition().unpack();
                if (unpacked.left().isPresent()) {
                    var provider = unpacked.left().orElseThrow().load(resources);
                    loadedProviders.add(provider);
                    result.add(provider);
                } else {
                    result.addAll(providers(unpacked.right().orElseThrow().id()));
                }
            }
            var loaded = List.copyOf(result);
            providers.put(face, loaded);
            return loaded;
        } catch (Exception exception) {
            throw new AssertionError("Cannot load actual Minecraft font " + face, exception);
        } finally {
            loading.remove(face);
        }
    }

    /** Null means genuinely absent; coverage tests must not mistake the missing-glyph box for coverage. */
    public GlyphInfo findGlyph(Identifier face, int codepoint) {
        var provider = providerFor(face, codepoint);
        if (provider == null) return null;
        var glyph = provider.getGlyph(codepoint);
        var info = glyph.info();
        sourceGlyphs.put(info, glyph);
        return info;
    }

    public GlyphBitmap bitmap(GlyphInfo info) {
        var source = sourceGlyphs.get(info);
        if (source == null) return null;
        var result = new GlyphBitmap[1];
        source.bake(new UnbakedGlyph.Stitcher() {
            @Override public BakedGlyph stitch(GlyphInfo metrics, GlyphBitmap bitmap) {
                result[0] = bitmap;
                return null;
            }
            @Override public BakedGlyph getMissing() { return null; }
        });
        return result[0];
    }

    public GlyphProvider providerFor(Identifier face, int codepoint) {
        for (var provider : providers(face)) if (provider.getGlyph(codepoint) != null) return provider;
        return null;
    }

    /** Bitmap cells include transparent margins; collision tests need visible pixels, not the quad. */
    public float[] inkBounds(GlyphInfo glyph) {
        return inkBounds.computeIfAbsent(glyph, value -> {
            float[] bounds = {Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY,
                    Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY};
            var sheet = bitmap(value);
            var source = sourceGlyphs.get(value);
            if (sheet != null) {
                bounds[0] = sheet.getLeft(); bounds[1] = sheet.getTop();
                bounds[2] = sheet.getRight(); bounds[3] = sheet.getBottom();
                if (source.getClass().getName().equals("net.minecraft.client.gui.font.providers.BitmapProvider$Glyph")) {
                    try {
                        var image = (com.mojang.blaze3d.platform.NativeImage) glyphField(source, "image");
                        int x = (int) glyphField(source, "offsetX"), y = (int) glyphField(source, "offsetY");
                        int minX = sheet.getPixelWidth(), minY = sheet.getPixelHeight(), maxX = -1, maxY = -1;
                        for (int row = 0; row < sheet.getPixelHeight(); row++)
                            for (int col = 0; col < sheet.getPixelWidth(); col++) {
                                if ((image.getPixel(x + col, y + row) >>> 24) == 0) continue;
                                minX = Math.min(minX, col); minY = Math.min(minY, row);
                                maxX = Math.max(maxX, col); maxY = Math.max(maxY, row);
                            }
                        bounds[0] = sheet.getLeft() + minX / sheet.getOversample();
                        bounds[1] = sheet.getTop() + minY / sheet.getOversample();
                        bounds[2] = sheet.getLeft() + (maxX + 1) / sheet.getOversample();
                        bounds[3] = sheet.getTop() + (maxY + 1) / sheet.getOversample();
                    } catch (ReflectiveOperationException exception) { throw new AssertionError(exception); }
                }
            }
            return bounds;
        });
    }

    private static Object glyphField(UnbakedGlyph glyph, String name) throws ReflectiveOperationException {
        var field = glyph.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(glyph);
    }

    /** Match vanilla's real missing-glyph fallback, rather than manufacturing a space advance. */
    public GlyphInfo glyph(Identifier face, int codepoint) {
        var glyph = findGlyph(face, codepoint);
        return glyph == null ? SpecialGlyphs.MISSING : glyph;
    }

    @Override public void close() throws Exception {
        var client = Minecraft.getInstance();
        var field = Minecraft.class.getDeclaredField("resourceManager");
        field.setAccessible(true);
        field.set(client, oldResources);
        ResponsiveScreenTestFixture.set(client, "font", oldFont);
        ResponsiveScreenTestFixture.set(client, "options", oldOptions);
        Language.inject(oldLanguage);
        OsqFonts.clearInkMetrics();
        loadedProviders.forEach(GlyphProvider::close);
        resources.close();
        resourceJar.close();
    }
}
