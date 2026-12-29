package com.atir.molecularmanipulator.client.render;

import com.atir.molecularmanipulator.MolecularManipulator;
import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Lenses the completed scene around the independently placed holes. */
@EventBusSubscriber(modid = MolecularManipulator.MOD_ID, value = Dist.CLIENT)
public final class CosmicSingularityPostRenderer {
    private record Hole(Matrix4f pose, boolean white, float time, double distanceSqr,
            float coreRadius, float fieldRadius) {}

    private static final List<Hole> PENDING = new ArrayList<>();

    private CosmicSingularityPostRenderer() {}

    public static void enqueue(PoseStack poses, boolean white, float time, double distanceSqr) {
        enqueue(poses, white, time, distanceSqr, 0.30F, 1.25F);
    }

    /** The laboratory uses the placed holes' shader at its authored aperture sizes. */
    public static void enqueue(PoseStack poses, boolean white, float time, double distanceSqr,
            float coreRadius, float fieldRadius) {
        PENDING.add(new Hole(new Matrix4f(poses.last().pose()), white, time, distanceSqr,
                coreRadius, fieldRadius));
    }

    @SubscribeEvent
    public static void beginFrame(RenderLevelStageEvent.AfterSky event) {
        if (EarlyFrameGeometry.shadowPass()) return;
        SingularityLensScene.releaseIfIdle();
        PENDING.clear();
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent.AfterLevel event) {
        if (EarlyFrameGeometry.shadowPass()) return;
        if (PENDING.isEmpty() || OmniShaders.cosmicLens() == null) {
            PENDING.clear();
            return;
        }

        var target = Minecraft.getInstance().getMainRenderTarget();
        try (var state = new EffectState()) {
            var scene = new SingularityLensScene(target, event.getLevelRenderState().cameraRenderState.projectionMatrix);
            GlStateManager._disableDepthTest();
            GlStateManager._depthMask(false);
            GlStateManager._disableBlend();
            GlStateManager._disableCull();
            PENDING.sort(Comparator.comparingDouble(Hole::distanceSqr).reversed());
            for (var hole : PENDING) {
                var center = SingularityLensProjection.centerInViewSpace(hole.pose, 0, new Matrix4f(event.getModelViewMatrix()));
                var bounds = SingularityLensProjection.screenBounds(center, hole.fieldRadius,
                        event.getLevelRenderState().cameraRenderState.projectionMatrix, target.width, target.height);
                if (bounds.isEmpty()) continue;
                var shader = OmniShaders.cosmicLens();
                shader.apply();
                shader.safeGetUniform("LensTime").set(hole.time);
                shader.safeGetUniform("CoreRadius").set(hole.coreRadius);
                shader.safeGetUniform("FieldRadius").set(hole.fieldRadius);
                shader.safeGetUniform("HoleKind").set(hole.white ? 1.0F : 0.0F);
                scene.draw(shader, center, bounds);
            }
        } finally {
            PENDING.clear();
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { release(); }

    public static void release() {
        RenderSystem.assertOnRenderThread();
        PENDING.clear();
        SingularityLensScene.release();
    }
}
