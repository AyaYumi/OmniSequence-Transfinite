package com.atir.molecularmanipulator.client.render;

import com.atir.molecularmanipulator.MolecularManipulator;
import com.atir.molecularmanipulator.blockentity.GhostMatterBlockEntity;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/** Continuous exposure washes and refracts the world/hand image while keeping the HUD readable. */
@EventBusSubscriber(modid = MolecularManipulator.MOD_ID, value = Dist.CLIENT)
public final class GhostMatterExposureRenderer {
    private static RenderTarget scene;
    private static float previousIntensity, intensity;
    private GhostMatterExposureRenderer() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        previousIntensity = intensity;
        boolean exposed = false;
        if (mc.level != null && mc.player != null && mc.player.isAlive()
                && !mc.player.isCreative() && !mc.player.isSpectator() && !mc.player.isInWater()) {
            var center = BlockPos.containing(mc.player.getBoundingBox().getCenter());
            for (var pos : BlockPos.betweenClosed(center.offset(-2, -2, -2), center.offset(2, 2, 2))) {
                if (mc.level.getBlockEntity(pos) instanceof GhostMatterBlockEntity matter && matter.affects(mc.player)) {
                    exposed = true;
                    break;
                }
            }
        }
        intensity = Mth.clamp(intensity + (exposed ? .2F : -.1F), 0, 1);
        if (mc.level == null || mc.player == null) previousIntensity = intensity = 0;
    }

    public static float intensity() { return intensity; }

    public static void render(float partialTick) {
        var mc = Minecraft.getInstance();
        float strength = Mth.lerp(partialTick, previousIntensity, intensity) * mc.options.screenEffectScale().get().floatValue();
        if (strength <= .001F || mc.level == null || OmniShaders.ghostExposure() == null) return;
        var target = mc.getMainRenderTarget();
        try (var state = new EffectState()) {
            if (scene != null && (scene.width != target.width || scene.height != target.height)) {
                scene.destroyBuffers();
                scene = null;
            }
            if (scene == null) {
                scene = new TextureTarget("Omni exposure", target.width, target.height, false);
            }
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, EffectProgram.fbo(target));
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, EffectProgram.fbo(scene));
            GlStateManager._glBlitFrameBuffer(0, 0, target.width, target.height, 0, 0, scene.width, scene.height,
                    GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
            EffectProgram.bind(target);
            GlStateManager._disableDepthTest();
            GlStateManager._depthMask(false);
            GlStateManager._disableBlend();
            GlStateManager._disableCull();
            var shader = OmniShaders.ghostExposure();
            shader.apply();
            shader.setSampler("SceneColor", scene.getColorTexture());
            shader.safeGetUniform("SceneSize").set((float) scene.width, (float) scene.height);
            shader.safeGetUniform("Exposure").set(strength);
            shader.safeGetUniform("ExposureTime").set((mc.level.getGameTime() + partialTick) / 20F);
            var mesh = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
            mesh.addVertex(-1, -1, 0); mesh.addVertex(1, -1, 0);
            mesh.addVertex(1, 1, 0); mesh.addVertex(-1, 1, 0);
            shader.drawRegion(mesh.buildOrThrow());
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { release(); }

    public static void release() {
        previousIntensity = intensity = 0;
        if (scene != null) { scene.destroyBuffers(); scene = null; }
    }
}
