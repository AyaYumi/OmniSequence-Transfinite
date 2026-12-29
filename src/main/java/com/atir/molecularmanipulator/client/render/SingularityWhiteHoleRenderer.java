package com.atir.molecularmanipulator.client.render;

import com.atir.molecularmanipulator.MolecularManipulator;
import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** White core and scene lens, composited after vanilla or Iris finishes the world. */
@EventBusSubscriber(modid = MolecularManipulator.MOD_ID, value = Dist.CLIENT)
public final class SingularityWhiteHoleRenderer {
    private record Lens(Matrix4f pose, SingularityStructureEffects.Frame frame, Vec3 eye) {}
    private static final List<Lens> PENDING = new ArrayList<>();

    private SingularityWhiteHoleRenderer() {}

    public static void enqueue(PoseStack poses, SingularityStructureEffects.Frame frame, Vec3 eye) {
        PENDING.add(new Lens(new Matrix4f(poses.last().pose()), frame, eye));
    }

    @SubscribeEvent
    public static void beginFrame(RenderLevelStageEvent.AfterSky event) {
        if (EarlyFrameGeometry.shadowPass()) return;
        PENDING.clear();
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent.AfterLevel event) {
        if (EarlyFrameGeometry.shadowPass()) return;
        if (PENDING.isEmpty() || OmniShaders.singularityLens() == null) {
            PENDING.clear();
            return;
        }

        var mc = Minecraft.getInstance();
        var target = mc.getMainRenderTarget();
        try (var state = new EffectState()) {
            // AFTER_LEVEL follows Fabulous composition and Iris finalization. The separate
            // snapshot prevents reading from the framebuffer we are drawing into.
            var scene = new SingularityLensScene(target, event.getLevelRenderState().cameraRenderState.projectionMatrix);
            GlStateManager._disableDepthTest();
            GlStateManager._depthMask(false);
            GlStateManager._disableBlend();
            GlStateManager._disableCull();
            PENDING.sort(Comparator.comparingDouble((Lens lens) -> lens.eye.subtract(0, 12.5, 0).lengthSqr()).reversed());
            for (var lens : PENDING) {
                var center = SingularityLensProjection.centerInViewSpace(lens.pose, 12.5F, new Matrix4f(event.getModelViewMatrix()));
                var bounds = SingularityLensProjection.screenBounds(center, SingularityWhiteHoleProfile.FIELD_RADIUS,
                        event.getLevelRenderState().cameraRenderState.projectionMatrix, target.width, target.height);
                if (bounds.isEmpty()) continue;
                var shader = OmniShaders.singularityLens();
                shader.apply();
                shader.safeGetUniform("LensTime").set(lens.frame.time() % 24000);
                shader.safeGetUniform("CoreRadius").set(SingularityWhiteHoleProfile.radius(lens.frame));
                shader.safeGetUniform("FieldRadius").set(SingularityWhiteHoleProfile.FIELD_RADIUS);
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
