package com.atir.molecularmanipulator.client.render;

import com.atir.molecularmanipulator.MolecularManipulator;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

import java.io.IOException;

/** Client-owned core shaders used by the three multiblock effect families. */
@OnlyIn(Dist.CLIENT)
public final class OmniShaders {
    private static volatile ShaderInstance molecularSpectral;
    private static volatile ShaderInstance matterCondensation;
    private static volatile ShaderInstance singularityCompute;
    private static volatile ShaderInstance singularityLens;
    private static volatile ShaderInstance cosmicLens;
    private static volatile ShaderInstance ghostExposure;
    private static volatile ShaderInstance starOrreryNebula;
    private static volatile ShaderInstance starOrreryNebulaComposite;
    private static volatile ShaderInstance starOrreryWellInk;
    private static volatile ShaderInstance starOrreryColor;
    private static volatile ShaderInstance starOrreryAnchor;
    private static volatile ShaderInstance starOrreryModel, starOrreryRing;
    private static volatile ShaderInstance lanternSimulation;
    private static volatile ShaderInstance hologramBlueprint;
    private static volatile ShaderInstance constructionSkySea;
    private static volatile ShaderInstance constructionStarflare;
    private static volatile ShaderInstance constructionStarLink;

    private OmniShaders() {
    }

    public static void register(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                        MolecularManipulator.id("molecular_spectral"),
                        DefaultVertexFormat.POSITION_COLOR),
                shader -> molecularSpectral = shader);
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                        MolecularManipulator.id("matter_condensation"),
                        DefaultVertexFormat.POSITION_COLOR),
                shader -> matterCondensation = shader);
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                        MolecularManipulator.id("singularity_compute"),
                        DefaultVertexFormat.POSITION_COLOR),
                shader -> singularityCompute = shader);
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                        MolecularManipulator.id("singularity_lens"), DefaultVertexFormat.POSITION),
                shader -> singularityLens = shader);
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                        MolecularManipulator.id("cosmic_lens"), DefaultVertexFormat.POSITION),
                shader -> cosmicLens = shader);
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                        MolecularManipulator.id("ghost_exposure"), DefaultVertexFormat.POSITION),
                shader -> ghostExposure = shader);
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                        MolecularManipulator.id("star_orrery_nebula"), DefaultVertexFormat.POSITION),
                shader -> starOrreryNebula = shader);
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                        MolecularManipulator.id("star_orrery_nebula_composite"), DefaultVertexFormat.POSITION),
                shader -> starOrreryNebulaComposite = shader);
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                        MolecularManipulator.id("star_orrery_well_ink"), DefaultVertexFormat.POSITION_TEX_COLOR),
                shader -> starOrreryWellInk = shader);
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                        MolecularManipulator.id("star_orrery_color"), DefaultVertexFormat.POSITION_COLOR),
                shader -> starOrreryColor = shader);
        starOrreryAnchor = null;
        starOrreryModel = starOrreryRing = null;
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    MolecularManipulator.id("star_orrery_model"), DefaultVertexFormat.POSITION_TEX),
                    shader -> starOrreryModel = shader);
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    MolecularManipulator.id("star_orrery_ring"), DefaultVertexFormat.POSITION_COLOR),
                    shader -> starOrreryRing = shader);
        } catch (IOException failure) {
            com.atir.molecularmanipulator.diagnostics.RateLimitedLog.warn(
                    "Star Orrery resident draws unavailable: {}", failure.toString());
        }
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                            MolecularManipulator.id("star_orrery_anchor"), DefaultVertexFormat.POSITION_TEX),
                    shader -> starOrreryAnchor = shader);
        } catch (IOException failure) {
            com.atir.molecularmanipulator.diagnostics.RateLimitedLog.warn(
                    "Star anchor instancing unavailable, using CPU geometry: {}", failure.toString());
        }
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                        MolecularManipulator.id("lantern_simulation"), DefaultVertexFormat.POSITION),
                shader -> {
                    LanternSimulationRenderer.release();
                    lanternSimulation = shader;
                });
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                        MolecularManipulator.id("hologram_blueprint"), DefaultVertexFormat.BLOCK),
                shader -> hologramBlueprint = shader);
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                        MolecularManipulator.id("construction_sky_sea"), DefaultVertexFormat.POSITION_TEX_COLOR),
                shader -> constructionSkySea = shader);
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                        MolecularManipulator.id("construction_starflare"), DefaultVertexFormat.POSITION_TEX_COLOR),
                shader -> constructionStarflare = shader);
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                        MolecularManipulator.id("construction_star_link"), DefaultVertexFormat.POSITION_TEX_COLOR),
                shader -> constructionStarLink = shader);
    }

    public static ShaderInstance molecularSpectral() {
        ShaderInstance shader = molecularSpectral;
        return shader != null ? shader : GameRenderer.getPositionColorShader();
    }

    public static ShaderInstance matterCondensation() {
        ShaderInstance shader = matterCondensation;
        return shader != null ? shader : GameRenderer.getPositionColorShader();
    }

    public static ShaderInstance singularityCompute() {
        ShaderInstance shader = singularityCompute;
        return shader != null ? shader : GameRenderer.getPositionColorShader();
    }

    public static ShaderInstance singularityLens() { return singularityLens; }

    public static ShaderInstance cosmicLens() { return cosmicLens; }
    public static ShaderInstance ghostExposure() { return ghostExposure; }
    public static ShaderInstance starOrreryNebula() { return starOrreryNebula; }
    public static ShaderInstance starOrreryNebulaComposite() { return starOrreryNebulaComposite; }
    public static ShaderInstance starOrreryWellInk() { return starOrreryWellInk; }
    public static ShaderInstance starOrreryColor() { return starOrreryColor; }
    static ShaderInstance starOrreryAnchor() { return starOrreryAnchor; }
    static ShaderInstance starOrreryModel() { return starOrreryModel; }
    static ShaderInstance starOrreryRing() { return starOrreryRing; }
    public static ShaderInstance lanternSimulation() { return lanternSimulation; }
    public static ShaderInstance hologramBlueprint() { return hologramBlueprint; }
    public static ShaderInstance constructionSkySea() { return constructionSkySea; }
    public static ShaderInstance constructionStarflare() { return constructionStarflare; }
    public static ShaderInstance constructionStarLink() { return constructionStarLink; }
}
