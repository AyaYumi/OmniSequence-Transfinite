package com.atir.molecularmanipulator.client.render;

import com.atir.molecularmanipulator.MolecularManipulator;
import com.atir.molecularmanipulator.entity.HighEnergyLabEffectsEntity;
import com.atir.molecularmanipulator.registry.HighEnergyLabContent;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Vector3f;

@EventBusSubscriber(modid = MolecularManipulator.MOD_ID, value = Dist.CLIENT)
public final class HighEnergyLabRenderer extends EntityRenderer<HighEnergyLabEffectsEntity, HighEnergyLabRenderer.State> {
    public static final class State extends EntityRenderState {
        boolean powered, platform;
        float yaw, seconds;
    }

    @Override protected net.minecraft.world.phys.AABB getBoundingBoxForCulling(HighEnergyLabEffectsEntity entity) {
        return entity.getBoundingBoxForCulling();
    }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(HighEnergyLabEffectsEntity entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.powered = entity.powered();
        state.platform = entity.platform();
        state.yaw = entity.getYRot();
        state.seconds = (entity.level().getGameTime() % 240000 + partialTick) / 20F;
    }

    public HighEnergyLabRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(HighEnergyLabContent.EFFECTS.get(), HighEnergyLabRenderer::new);
        event.registerBlockEntityRenderer(HighEnergyLabContent.CRADLE_BE.get(), HighEnergyLabCradleRenderer::new);
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector nodes, CameraRenderState camera) {
        if (!state.powered) return;
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        poses.pushPose();
        poses.mulPose(Axis.YP.rotationDegrees(-state.yaw));
        poses.translate(0,-4,-50);
        float seconds = state.seconds;
        boolean detailed = state.distanceToCameraSq < 160D * 160D;
        for (boolean white : new boolean[] {false, true}) {
            poses.pushPose();
            poses.translate(white ? 13 : -13, 12, 0);
            var center = poses.last().pose().transformPosition(0, 0, 0, new Vector3f());
            float radius = white ? 4.3F : 5.2F;
            CosmicSingularityPostRenderer.enqueue(poses, white, seconds * 20, center.lengthSquared(),
                    radius, radius * (1.25F / .30F));
            poses.popPose();
        }
        boolean platform = state.platform;
        PreparedColorVertices.render(buffers.getBuffer(OmniRenderLayers.solidEmissiveColor()),
                out -> HighEnergyLabEffects.render(poses, out, true, seconds, detailed, false, platform));
        // The scene lens needs filament depth to preserve strands passing in front of either core.
        PreparedColorVertices.render(buffers.getBuffer(OmniRenderLayers.additiveDepthColor()),
                out -> HighEnergyLabEffects.render(poses, out, true, seconds, detailed, true, platform));
        poses.popPose();
    }
}
