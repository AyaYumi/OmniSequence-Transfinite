package com.atir.molecularmanipulator.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import com.atir.molecularmanipulator.MolecularManipulator;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import java.util.ArrayList;
import java.util.Optional;
import static com.mojang.blaze3d.pipeline.BlendFunction.LIGHTNING;
import static com.mojang.blaze3d.pipeline.BlendFunction.TRANSLUCENT;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;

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
public final class OmniRenderLayers {
    private static final List<RenderPipeline> PIPELINES = new ArrayList<>();
    private static final Map<Identifier, RenderType> ADDITIVE_TEXTURE_CACHE = new ConcurrentHashMap<>();
    private static final Identifier EFFECT_TEXTURE = MolecularManipulator.id("textures/effect/singularity_white.png");
    private static final RenderType SHADER_EFFECT_DEPTH = entity("omni_shader_effect_depth", EFFECT_TEXTURE, TRANSLUCENT);
    private static final RenderType SHADER_EFFECT_GLOW = entity("omni_shader_effect_glow", EFFECT_TEXTURE, LIGHTNING);
    private static final RenderType SHADER_EFFECT_SOLID = entity("omni_shader_effect_solid", EFFECT_TEXTURE, null);
    private static final RenderType SOLID_EMISSIVE_COLOR = color("omni_solid_emissive_color", null, true, true, false);
    private static final RenderType TRANSLUCENT_EMISSIVE_COLOR = color("omni_translucent_emissive_color", TRANSLUCENT, true, true, true);
    private static final RenderType ADDITIVE_DEPTH_COLOR = color("omni_additive_depth_color", LIGHTNING, true, true, true);
    private static final RenderType ADDITIVE_COLOR = color("omni_additive_color", LIGHTNING, false, true, false);
    private static final RenderType DETACHED_SIGNAL_STREAMS = color("omni_detached_signal_streams", LIGHTNING, false, false, false);
    private static final RenderType STAR_ORRERY_CRYSTAL = createStarOrreryColor("omni_star_orrery_crystal", true);
    private static final RenderType STAR_ORRERY_GLOW = createStarOrreryColor("omni_star_orrery_glow", false);
    private static final RenderType STAR_ORRERY_RAIN_DEPTH = createStarOrreryRain("omni_star_orrery_rain_depth", true);
    private static final RenderType STAR_ORRERY_RAIN_GLOW = createStarOrreryRain("omni_star_orrery_rain_glow", false);
    private static final RenderType STAR_ORRERY_WELL_INK = textured("star_orrery_well_ink", "star_orrery_well_ink", TRANSLUCENT);
    private static final RenderType CONSTRUCTION_SKY_SEA = textured("construction_sky_sea", "construction_sky_sea", TRANSLUCENT);
    private static final RenderType CONSTRUCTION_STARFLARE = textured("construction_quad", "construction_starflare", LIGHTNING);
    private static final RenderType CONSTRUCTION_STAR_LINK = textured("construction_quad", "construction_star_link", LIGHTNING);
    private static final RenderType PLACEMENT_LINES = simple("omni_placement_lines",
            RenderPipeline.builder(RenderPipelines.LINES_SNIPPET).withDepthStencilState(Optional.empty()), false);
    private static final RenderType MOLECULAR_SPECTRAL_DEPTH = effect("molecular_spectral", true, LIGHTNING);
    private static final RenderType MOLECULAR_SPECTRAL_GLOW = effect("molecular_spectral", false, LIGHTNING);
    private static final RenderType MATTER_CONDENSATION_DEPTH = effect("matter_condensation", true, TRANSLUCENT);
    private static final RenderType MATTER_CONDENSATION_GLOW = effect("matter_condensation", false, LIGHTNING);
    private static final RenderType SINGULARITY_COMPUTE_DEPTH = effect("singularity_compute", true, LIGHTNING);
    private static final RenderType SINGULARITY_COMPUTE_GLOW = effect("singularity_compute", false, LIGHTNING);
    private static final RenderPipeline EMISSIVE = pipeline("omni_additive_emissive",
            state(RenderPipeline.builder(RenderPipelines.ENTITY_EMISSIVE_SNIPPET).withSampler("Sampler1"), LIGHTNING, false, false));

    private OmniRenderLayers() {}

    static void register(RegisterRenderPipelinesEvent event) {
        SingularityEffectLayers.initialize();
        PIPELINES.forEach(event::registerPipeline);
    }

    /** A vanilla emissive textured layer for optional texture overlays. */
    public static RenderType translucentEmissive(Identifier texture) {
        return RenderTypes.entityTranslucentEmissive(texture, false);
    }

    /**
     * Source-alpha additive textured layer.  Texture geometry remains depth
     * tested, but its fragments do not write depth so overlapping ribbons can
     * accumulate light.
     */
    public static RenderType additiveEmissive(Identifier texture) {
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
        return beacon(name, writeDepth, false);
    }

    private static RenderType createStarOrreryColor(String name, boolean writeDepth) {
        return simple(name, state(custom("star_orrery_layer", "star_orrery_layer", DefaultVertexFormat.POSITION_COLOR),
                writeDepth ? TRANSLUCENT : LIGHTNING, writeDepth, false), false);
    }

    static RenderType beacon(String name, boolean writeDepth, boolean sort) {
        var builder = RenderPipeline.builder(RenderPipelines.BEACON_BEAM_SNIPPET)
                .withVertexFormat(DefaultVertexFormat.ENTITY, VertexFormat.Mode.QUADS);
        var setup = RenderSetup.builder(pipeline(name, state(builder, writeDepth ? TRANSLUCENT : LIGHTNING, writeDepth, false)))
                .withTexture("Sampler0", EFFECT_TEXTURE).bufferSize(4096);
        if (sort) setup.sortOnUpload();
        return RenderType.create(name, setup.createRenderSetup());
    }

    static RenderType entity(String name, Identifier texture, BlendFunction blend) {
        var builder = RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET).withSampler("Sampler1");
        var setup = RenderSetup.builder(pipeline(name, state(builder, blend, true, false)))
                .withTexture("Sampler0", texture).useOverlay().useLightmap().bufferSize(4096);
        if (blend != null) setup.sortOnUpload();
        return RenderType.create(name, setup.createRenderSetup());
    }

    static RenderType color(String name, BlendFunction blend, boolean depth, boolean cull, boolean sort) {
        return simple(name, state(RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET), blend, depth, cull), sort);
    }

    private static RenderType effect(String shader, boolean depth, BlendFunction blend) {
        return simple("omni_" + shader + (depth ? "_depth" : "_glow"),
                state(custom("omni_effect", shader, DefaultVertexFormat.POSITION_COLOR), blend, depth, true), depth);
    }

    private static RenderType textured(String vertex, String fragment, BlendFunction blend) {
        return simple("omni_" + fragment, state(custom(vertex, fragment, DefaultVertexFormat.POSITION_TEX_COLOR),
                blend, false, false), blend == TRANSLUCENT);
    }

    static RenderPipeline.Builder custom(String vertex, String fragment, VertexFormat format) {
        return RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET, RenderPipelines.GLOBALS_SNIPPET)
                .withVertexShader(MolecularManipulator.id("core/" + vertex))
                .withFragmentShader(MolecularManipulator.id("core/" + fragment))
                .withVertexFormat(format, VertexFormat.Mode.QUADS);
    }

    private static RenderPipeline.Builder state(RenderPipeline.Builder builder, BlendFunction blend, boolean depth, boolean cull) {
        return builder.withCull(cull).withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, depth))
                .withColorTargetState(blend == null ? ColorTargetState.DEFAULT : new ColorTargetState(blend));
    }

    private static RenderPipeline pipeline(String name, RenderPipeline.Builder builder) {
        var pipeline = builder.withLocation(MolecularManipulator.id("pipeline/" + name)).build();
        PIPELINES.add(pipeline);
        return pipeline;
    }

    private static RenderType simple(String name, RenderPipeline.Builder builder, boolean sort) {
        var setup = RenderSetup.builder(pipeline(name, builder)).bufferSize(4096);
        if (sort) setup.sortOnUpload();
        return RenderType.create(name, setup.createRenderSetup());
    }

    private static RenderType createAdditiveEmissive(Identifier texture) {
        return RenderType.create("omni_additive_emissive_" + texture,
                RenderSetup.builder(EMISSIVE).withTexture("Sampler0", texture).useOverlay().bufferSize(4096).createRenderSetup());
    }
}
