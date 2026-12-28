package com.atir.molecularmanipulator.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Render layers for programmatic multiblock geometry.
 *
 * <p>The two color layers intentionally use the full-bright position/color
 * shader.  {@link #solidEmissiveColor()} writes depth and is suitable for the
 * physical, block-like silhouette.  {@link #additiveColor()} keeps the
 * LEQUAL depth test but does not write depth, allowing a second pass to build
 * a controlled glow without turning the shape into a particle effect.</p>
 */
@OnlyIn(Dist.CLIENT)
public final class OmniRenderLayers extends RenderType {

    private static final ResourceLocation EFFECT_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "molecularmanipulator", "textures/effect/singularity_white.png");
    private static final RenderType SHADER_EFFECT_DEPTH = createShaderEffect("omni_shader_effect_depth", true);
    private static final RenderType SHADER_EFFECT_GLOW = createShaderEffect("omni_shader_effect_glow", false);
    private static final RenderType SHADER_EFFECT_SOLID = RenderType.create(
            "omni_shader_effect_solid", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
            4096, false, false, CompositeState.builder()
                    .setShaderState(RENDERTYPE_ENTITY_SOLID_SHADER)
                    .setTextureState(new TextureStateShard(EFFECT_TEXTURE, false, false))
                    .setTransparencyState(NO_TRANSPARENCY).setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setCullState(NO_CULL).setLightmapState(LIGHTMAP).setOverlayState(OVERLAY)
                    .setWriteMaskState(COLOR_DEPTH_WRITE).createCompositeState(false));

    private static final Map<ResourceLocation, RenderType> ADDITIVE_TEXTURE_CACHE =
            new ConcurrentHashMap<>();
    private static final RenderType SOLID_EMISSIVE_COLOR = createSolidEmissiveColor();
    private static final RenderType TRANSLUCENT_EMISSIVE_COLOR =
            createTranslucentEmissiveColor();
    private static final RenderType ADDITIVE_DEPTH_COLOR = createAdditiveDepthColor();
    private static final RenderType ADDITIVE_COLOR = createAdditiveColor();
    private static final RenderType DETACHED_SIGNAL_STREAMS = RenderType.create(
            "omni_detached_signal_streams", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS,
            4096, false, false, CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER).setTransparencyState(LIGHTNING_TRANSPARENCY)
                    .setDepthTestState(LEQUAL_DEPTH_TEST).setCullState(NO_CULL)
                    .setLightmapState(NO_LIGHTMAP).setOverlayState(NO_OVERLAY)
                    .setWriteMaskState(COLOR_WRITE).createCompositeState(false));
    private static final RenderType STAR_ORRERY_CRYSTAL = createStarOrreryColor("omni_star_orrery_crystal", true);
    private static final RenderType STAR_ORRERY_GLOW = createStarOrreryColor("omni_star_orrery_glow", false);
    private static final RenderType STAR_ORRERY_RAIN_DEPTH = createStarOrreryRain("omni_star_orrery_rain_depth", true);
    private static final RenderType STAR_ORRERY_RAIN_GLOW = createStarOrreryRain("omni_star_orrery_rain_glow", false);
    // The ink sheet is alpha-blended and depth-tested, but never seals the well
    // with a depth-writing disk. UVs encode machine space, not camera-facing art.
    private static final RenderType STAR_ORRERY_WELL_INK = RenderType.create(
            "omni_star_orrery_well_ink", DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS,
            256, false, true, CompositeState.builder()
                    .setShaderState(new ShaderStateShard(OmniShaders::starOrreryWellInk))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setDepthTestState(LEQUAL_DEPTH_TEST).setCullState(NO_CULL)
                    .setLightmapState(NO_LIGHTMAP).setOverlayState(NO_OVERLAY)
                    .setWriteMaskState(COLOR_WRITE).createCompositeState(false));
    private static final RenderType CONSTRUCTION_SKY_SEA = createConstructionLayer(
            "omni_construction_sky_sea", OmniShaders::constructionSkySea, false);
    private static final RenderType CONSTRUCTION_STARFLARE = createConstructionLayer(
            "omni_construction_starflare", OmniShaders::constructionStarflare, true);
    private static final RenderType CONSTRUCTION_STAR_LINK = createConstructionLayer(
            "omni_construction_star_link", OmniShaders::constructionStarLink, true);

    private static RenderType createConstructionLayer(String name,
            java.util.function.Supplier<net.minecraft.client.renderer.ShaderInstance> shader, boolean additive) {
        return RenderType.create(name, DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS,
                512, false, !additive, CompositeState.builder()
                        .setShaderState(new ShaderStateShard(shader))
                        .setTransparencyState(additive ? LIGHTNING_TRANSPARENCY : TRANSLUCENT_TRANSPARENCY)
                        .setDepthTestState(LEQUAL_DEPTH_TEST).setCullState(NO_CULL)
                        .setLightmapState(NO_LIGHTMAP).setOverlayState(NO_OVERLAY)
                        .setWriteMaskState(COLOR_WRITE).createCompositeState(false));
    }
    private static final RenderType PLACEMENT_LINES = RenderType.create(
            "omni_placement_lines", DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES, 1536,
            CompositeState.builder()
                    .setShaderState(RENDERTYPE_LINES_SHADER)
                    .setLineState(new LineStateShard(java.util.OptionalDouble.of(2.0)))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setDepthTestState(NO_DEPTH_TEST)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));
    private static final ShaderStateShard MOLECULAR_SPECTRAL_SHADER =
            new ShaderStateShard(OmniShaders::molecularSpectral);
    private static final ShaderStateShard MATTER_CONDENSATION_SHADER =
            new ShaderStateShard(OmniShaders::matterCondensation);
    private static final ShaderStateShard SINGULARITY_COMPUTE_SHADER =
            new ShaderStateShard(OmniShaders::singularityCompute);
    private static final RenderType MOLECULAR_SPECTRAL_DEPTH = createEffectColor(
            "omni_molecular_spectral_depth", MOLECULAR_SPECTRAL_SHADER, true);
    private static final RenderType MOLECULAR_SPECTRAL_GLOW = createEffectColor(
            "omni_molecular_spectral_glow", MOLECULAR_SPECTRAL_SHADER, false);
    private static final RenderType MATTER_CONDENSATION_DEPTH = createEffectColor(
            "omni_matter_condensation_depth", MATTER_CONDENSATION_SHADER, true, false);
    private static final RenderType MATTER_CONDENSATION_GLOW = createEffectColor(
            "omni_matter_condensation_glow", MATTER_CONDENSATION_SHADER, false);
    private static final RenderType SINGULARITY_COMPUTE_DEPTH = createEffectColor(
            "omni_singularity_compute_depth", SINGULARITY_COMPUTE_SHADER, true);
    private static final RenderType SINGULARITY_COMPUTE_GLOW = createEffectColor(
            "omni_singularity_compute_glow", SINGULARITY_COMPUTE_SHADER, false);

    private OmniRenderLayers(String name, VertexFormat vertexFormat,
            List<RenderStateShard> states, boolean sortOnUpload) {
        super(name, vertexFormat, VertexFormat.Mode.QUADS, 4096,
                false, sortOnUpload,
                () -> states.forEach(RenderStateShard::setupRenderState),
                () -> states.forEach(RenderStateShard::clearRenderState));
    }

    /** A vanilla emissive textured layer for optional texture overlays. */
    public static RenderType translucentEmissive(ResourceLocation texture) {
        return RenderType.entityTranslucentEmissive(texture, false);
    }

    /**
     * Source-alpha additive textured layer.  Texture geometry remains depth
     * tested, but its fragments do not write depth so overlapping ribbons can
     * accumulate light.
     */
    public static RenderType additiveEmissive(ResourceLocation texture) {
        return ADDITIVE_TEXTURE_CACHE.computeIfAbsent(texture,
                OmniRenderLayers::createAdditiveEmissive);
    }

    /** The depth-writing, full-bright geometry pass. */
    public static RenderType solidEmissiveColor() {
        return SOLID_EMISSIVE_COLOR;
    }

    /**
     * Source-alpha emissive core with depth writes. This keeps curves properly
     * occluded by the structure while allowing their authored alpha to soften
     * the hard opaque center of the additive halo.
     */
    public static RenderType translucentEmissiveColor() {
        return TRANSLUCENT_EMISSIVE_COLOR;
    }

    /** Additive emissive core that still writes depth for correct occlusion. */
    public static RenderType additiveDepthColor() {
        return ADDITIVE_DEPTH_COLOR;
    }

    /** The no-depth-write additive geometry pass. */
    public static RenderType additiveColor() {
        return ADDITIVE_COLOR;
    }

    /** Two-sided void glyphs: preserve block occlusion and use the orrery's emissive path under Iris. */
    public static RenderType detachedSignalStreams() {
        // POSITION_COLOR is not an emissive material in shader packs. The existing
        // beacon layer keeps every glyph full-bright without adding a depth-writing pass.
        return SingularityEffectLayers.shadersActive() ? starOrreryRainShader(true) : DETACHED_SIGNAL_STREAMS;
    }

    /** Translucent ink diffusion inside the open star_orrery well; no depth writes. */
    public static RenderType starOrreryWellInk() {
        return STAR_ORRERY_WELL_INK;
    }

    /** Overhead deep-parallax cosmic Sky Star-Sea canopy for architectural deployment. */
    public static RenderType constructionSkySea() { return CONSTRUCTION_SKY_SEA; }
    public static RenderType constructionStarflare() { return CONSTRUCTION_STARFLARE; }
    public static RenderType constructionStarLink() { return CONSTRUCTION_STAR_LINK; }

    /** Service sockets remain visible through the well without changing scene depth. */
    public static RenderType placementLines() {
        return PLACEMENT_LINES;
    }

    public static RenderType molecularSpectralDepth() {
        return MOLECULAR_SPECTRAL_DEPTH;
    }

    public static VertexConsumer molecularSpectralDepth(MultiBufferSource buffers) {
        return shaderCompatible(buffers, MOLECULAR_SPECTRAL_DEPTH, SHADER_EFFECT_DEPTH);
    }

    public static VertexConsumer molecularSurface(MultiBufferSource buffers) {
        return shaderCompatible(buffers, TRANSLUCENT_EMISSIVE_COLOR, SHADER_EFFECT_DEPTH);
    }

    public static RenderType molecularSpectralGlow() {
        return MOLECULAR_SPECTRAL_GLOW;
    }

    public static VertexConsumer molecularSpectralGlow(MultiBufferSource buffers) {
        return shaderCompatible(buffers, MOLECULAR_SPECTRAL_GLOW, SHADER_EFFECT_GLOW);
    }

    public static RenderType matterCondensationDepth() {
        return MATTER_CONDENSATION_DEPTH;
    }

    public static RenderType matterCondensationGlow() {
        return MATTER_CONDENSATION_GLOW;
    }

    public static RenderType singularityComputeDepth() {
        return SINGULARITY_COMPUTE_DEPTH;
    }

    public static VertexConsumer singularityComputeDepth(MultiBufferSource buffers) {
        return shaderCompatible(buffers, SINGULARITY_COMPUTE_DEPTH, SHADER_EFFECT_DEPTH);
    }

    public static RenderType singularityComputeGlow() {
        return SINGULARITY_COMPUTE_GLOW;
    }

    public static VertexConsumer singularityComputeGlow(MultiBufferSource buffers) {
        return shaderCompatible(buffers, SINGULARITY_COMPUTE_GLOW, SHADER_EFFECT_GLOW);
    }

    public static VertexConsumer singularityOccluder(MultiBufferSource buffers) {
        return shaderCompatible(buffers, SOLID_EMISSIVE_COLOR, SHADER_EFFECT_SOLID);
    }

    private static VertexConsumer shaderCompatible(MultiBufferSource buffers, RenderType vanilla, RenderType shader) {
        if (!SingularityEffectLayers.shadersActive()) return buffers.getBuffer(vanilla);
        var gpu = GpuEffectLayers.consumer(buffers, shader);
        return gpu != null ? gpu : new SingularityShaderVertices(buffers.getBuffer(shader));
    }

    /** StarOrrery-only color geometry uses the same distance fog as the model sheets. */
    public static VertexConsumer starOrreryCrystal(MultiBufferSource buffers) {
        return shaderCompatible(buffers, STAR_ORRERY_CRYSTAL, SHADER_EFFECT_DEPTH);
    }

    static RenderType anchorBase(boolean glow) {
        return glow ? STAR_ORRERY_GLOW : STAR_ORRERY_CRYSTAL;
    }

    public static VertexConsumer starOrreryGlow(MultiBufferSource buffers) {
        // The vanilla emissive shader fades emission rather than adding fog-colored light.
        return shaderCompatible(buffers, STAR_ORRERY_GLOW, additiveEmissive(EFFECT_TEXTURE));
    }

    /**
     * Falling code is emissive along its whole trail. Iris maps the ordinary
     * entity shaders back to block-entity materials while a BER is active;
     * its beacon program keeps a dedicated emissive path in that same phase.
     */
    public static VertexConsumer starOrreryRain(MultiBufferSource buffers, boolean glow) {
        return shaderCompatible(buffers, glow ? STAR_ORRERY_GLOW : STAR_ORRERY_CRYSTAL, starOrreryRainShader(glow));
    }

    static RenderType starOrreryRainShader(boolean glow) {
        return glow ? STAR_ORRERY_RAIN_GLOW : STAR_ORRERY_RAIN_DEPTH;
    }

    private static RenderType createStarOrreryRain(String name, boolean writeDepth) {
        return RenderType.create(name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
                4096, false, false, CompositeState.builder()
                        .setShaderState(RENDERTYPE_BEACON_BEAM_SHADER)
                        .setTextureState(new TextureStateShard(EFFECT_TEXTURE, false, false))
                        .setTransparencyState(writeDepth ? TRANSLUCENT_TRANSPARENCY : LIGHTNING_TRANSPARENCY)
                        .setDepthTestState(LEQUAL_DEPTH_TEST).setCullState(NO_CULL)
                        .setLightmapState(NO_LIGHTMAP).setOverlayState(NO_OVERLAY)
                        .setWriteMaskState(writeDepth ? COLOR_DEPTH_WRITE : COLOR_WRITE)
                        .createCompositeState(false));
    }

    private static RenderType createStarOrreryColor(String name, boolean writeDepth) {
        return RenderType.create(name, DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS,
                4096, false, false, CompositeState.builder()
                        .setShaderState(new ShaderStateShard(OmniShaders::starOrreryColor))
                        .setTransparencyState(writeDepth ? TRANSLUCENT_TRANSPARENCY : LIGHTNING_TRANSPARENCY)
                        .setDepthTestState(LEQUAL_DEPTH_TEST).setCullState(NO_CULL)
                        .setLightmapState(NO_LIGHTMAP).setOverlayState(NO_OVERLAY)
                        .setWriteMaskState(writeDepth ? COLOR_DEPTH_WRITE : COLOR_WRITE)
                        .createCompositeState(false));
    }

    private static RenderType createShaderEffect(String name, boolean writeDepth) {
        return RenderType.create(name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
                4096, false, true, CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                        .setTextureState(new TextureStateShard(EFFECT_TEXTURE, false, false))
                        .setTransparencyState(writeDepth ? TRANSLUCENT_TRANSPARENCY : LIGHTNING_TRANSPARENCY)
                        .setDepthTestState(LEQUAL_DEPTH_TEST).setCullState(NO_CULL)
                        .setLightmapState(LIGHTMAP).setOverlayState(OVERLAY)
                        // Deferred packs locate translucent effects using depthtex0.
                        .setWriteMaskState(COLOR_DEPTH_WRITE)
                        .createCompositeState(false));
    }

    private static RenderType createSolidEmissiveColor() {
        List<RenderStateShard> states = List.of(
                NO_TEXTURE,
                POSITION_COLOR_SHADER,
                NO_TRANSPARENCY,
                LEQUAL_DEPTH_TEST,
                CULL,
                NO_LIGHTMAP,
                NO_OVERLAY,
                NO_LAYERING,
                MAIN_TARGET,
                DEFAULT_TEXTURING,
                COLOR_DEPTH_WRITE,
                DEFAULT_LINE,
                NO_COLOR_LOGIC
        );
        return new OmniRenderLayers("omni_solid_emissive_color",
                DefaultVertexFormat.POSITION_COLOR, states, false);
    }

    private static RenderType createAdditiveColor() {
        List<RenderStateShard> states = List.of(
                NO_TEXTURE,
                POSITION_COLOR_SHADER,
                LIGHTNING_TRANSPARENCY,
                LEQUAL_DEPTH_TEST,
                CULL,
                NO_LIGHTMAP,
                NO_OVERLAY,
                NO_LAYERING,
                MAIN_TARGET,
                DEFAULT_TEXTURING,
                COLOR_WRITE,
                DEFAULT_LINE,
                NO_COLOR_LOGIC
        );
        return new OmniRenderLayers("omni_additive_color",
                DefaultVertexFormat.POSITION_COLOR, states, false);
    }

    private static RenderType createTranslucentEmissiveColor() {
        List<RenderStateShard> states = List.of(
                NO_TEXTURE,
                POSITION_COLOR_SHADER,
                TRANSLUCENT_TRANSPARENCY,
                LEQUAL_DEPTH_TEST,
                CULL,
                NO_LIGHTMAP,
                NO_OVERLAY,
                NO_LAYERING,
                MAIN_TARGET,
                DEFAULT_TEXTURING,
                COLOR_DEPTH_WRITE,
                DEFAULT_LINE,
                NO_COLOR_LOGIC
        );
        return new OmniRenderLayers("omni_translucent_emissive_color",
                DefaultVertexFormat.POSITION_COLOR, states, true);
    }

    private static RenderType createAdditiveDepthColor() {
        List<RenderStateShard> states = List.of(
                NO_TEXTURE,
                POSITION_COLOR_SHADER,
                LIGHTNING_TRANSPARENCY,
                LEQUAL_DEPTH_TEST,
                CULL,
                NO_LIGHTMAP,
                NO_OVERLAY,
                NO_LAYERING,
                MAIN_TARGET,
                DEFAULT_TEXTURING,
                COLOR_DEPTH_WRITE,
                DEFAULT_LINE,
                NO_COLOR_LOGIC
        );
        return new OmniRenderLayers("omni_additive_depth_color",
                DefaultVertexFormat.POSITION_COLOR, states, true);
    }

    private static RenderType createEffectColor(String name,
            ShaderStateShard shader, boolean writeDepth) {
        return createEffectColor(name, shader, writeDepth, true);
    }

    private static RenderType createEffectColor(String name,
            ShaderStateShard shader, boolean writeDepth, boolean additive) {
        List<RenderStateShard> states = List.of(
                NO_TEXTURE,
                shader,
                additive ? LIGHTNING_TRANSPARENCY : TRANSLUCENT_TRANSPARENCY,
                LEQUAL_DEPTH_TEST,
                CULL,
                NO_LIGHTMAP,
                NO_OVERLAY,
                NO_LAYERING,
                MAIN_TARGET,
                DEFAULT_TEXTURING,
                writeDepth ? COLOR_DEPTH_WRITE : COLOR_WRITE,
                DEFAULT_LINE,
                NO_COLOR_LOGIC
        );
        return new OmniRenderLayers(name,
                DefaultVertexFormat.POSITION_COLOR, states, writeDepth || !additive);
    }

    private static RenderType createAdditiveEmissive(ResourceLocation texture) {
        TextureStateShard textureState = new TextureStateShard(texture, false, false);
        List<RenderStateShard> states = List.of(
                textureState,
                RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER,
                LIGHTNING_TRANSPARENCY,
                LEQUAL_DEPTH_TEST,
                NO_CULL,
                NO_LIGHTMAP,
                OVERLAY,
                NO_LAYERING,
                MAIN_TARGET,
                DEFAULT_TEXTURING,
                COLOR_WRITE,
                DEFAULT_LINE,
                NO_COLOR_LOGIC
        );
        return new OmniRenderLayers("omni_additive_emissive_" + texture,
                DefaultVertexFormat.NEW_ENTITY, states, false);
    }
}
