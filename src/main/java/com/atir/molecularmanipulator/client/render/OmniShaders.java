package com.atir.molecularmanipulator.client.render;

import com.atir.molecularmanipulator.MolecularManipulator;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

@EventBusSubscriber(modid = MolecularManipulator.MOD_ID, value = Dist.CLIENT)
public final class OmniShaders {
    private static final Map<String, Optional<EffectProgram>> PROGRAMS = new HashMap<>();
    private static final RenderPipeline BLUEPRINT = OmniRenderLayers.custom("hologram_blueprint", "hologram_blueprint", DefaultVertexFormat.BLOCK)
            .withLocation(MolecularManipulator.id("pipeline/hologram_blueprint"))
            .withSampler("Sampler0").withDepthStencilState(DepthStencilState.DEFAULT)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT)).build();

    private OmniShaders() {}

    @SubscribeEvent public static void register(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(BLUEPRINT);
        OmniRenderLayers.register(event);
    }

    @SubscribeEvent public static void reload(ModelEvent.BakingCompleted event) {
        PROGRAMS.values().forEach(program -> program.ifPresent(EffectProgram::close));
        PROGRAMS.clear();
    }

    private static EffectProgram program(String vertex, String fragment) {
        return PROGRAMS.computeIfAbsent(fragment, ignored -> EffectProgram.compile(vertex, fragment)).orElse(null);
    }

    public static RenderPipeline hologramBlueprint() { return BLUEPRINT; }
    static EffectProgram singularityLens() { return program("singularity_lens", "singularity_lens"); }
    static EffectProgram cosmicLens() { return program("cosmic_lens", "cosmic_lens"); }
    static EffectProgram ghostExposure() { return program("cosmic_lens", "ghost_exposure"); }
    static EffectProgram starOrreryNebula() { return program("cosmic_lens", "star_orrery_nebula"); }
    static EffectProgram starOrreryNebulaComposite() { return program("cosmic_lens", "star_orrery_nebula_composite"); }
    static EffectProgram starOrreryAnchor() { return instance("star_orrery_anchor"); }
    static EffectProgram starOrreryModel() { return program("star_orrery_model", "star_orrery_model"); }
    static EffectProgram starOrreryRing() { return instance("star_orrery_ring"); }
    static EffectProgram lanternSimulation() { return program("lantern_simulation", "lantern_simulation"); }

    private static EffectProgram instance(String vertex) {
        return PROGRAMS.computeIfAbsent(vertex, ignored -> EffectProgram.compile(vertex, "star_orrery_color")).orElse(null);
    }
}
