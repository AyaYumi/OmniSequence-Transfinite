package com.atir.molecularmanipulator.client.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

final class SingularityLensScene {
    private static RenderTarget scene;
    private static long lastUse;
    private final RenderTarget target;
    private final Matrix4f projection;
    private final Matrix4f inverse;
    private final Vector3f eye;
    private final int padding;

    SingularityLensScene(RenderTarget target, Matrix4f projection) {
        this.target = target;
        this.projection = projection;
        inverse = SingularityLensProjection.inverseProjection(projection);
        eye = SingularityLensProjection.viewOrigin(inverse);
        padding = (int) Math.ceil(target.height * .12D) + 2;
    }

    void draw(EffectProgram shader, Vector3f center, SingularityLensProjection.ScreenBounds bounds) {
        if (scene != null && (scene.width != target.width || scene.height != target.height
                || scene.useStencil != target.useStencil)) {
            scene.destroyBuffers();
            scene = null;
        }
        if (scene == null) {
            scene = new TextureTarget("Omni scene", target.width, target.height, true, target.useStencil);
            GlStateManager._disableDepthTest();
        }
        lastUse = System.nanoTime();
        copyRegion(target, scene, bounds.expand(padding, target.width, target.height));
        shader.setSampler("SceneColor", scene.getColorTexture());
        shader.setSampler("SceneDepth", scene.getDepthTexture());
        shader.safeGetUniform("SceneSize").set((float) scene.width, (float) scene.height);
        shader.safeGetUniform("CoreCenter").set(center);
        shader.safeGetUniform("ViewOrigin").set(eye);
        shader.safeGetUniform("LensProjection").set(projection);
        shader.safeGetUniform("InverseProjection").set(inverse);
        drawRegion(shader, bounds, target.width, target.height);
    }

    static void copyRegion(RenderTarget source, RenderTarget destination, SingularityLensProjection.ScreenBounds bounds) {
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, EffectProgram.fbo(source));
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, EffectProgram.fbo(destination));
        int right = bounds.x() + bounds.width(), top = bounds.y() + bounds.height();
        GlStateManager._glBlitFrameBuffer(bounds.x(), bounds.y(), right, top,
                bounds.x(), bounds.y(), right, top,
                GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
        EffectProgram.bind(source);
    }

    static void drawRegion(EffectProgram shader, SingularityLensProjection.ScreenBounds bounds, int width, int height) {
        float left = 2F * bounds.x() / width - 1F, bottom = 2F * bounds.y() / height - 1F;
        float right = 2F * (bounds.x() + bounds.width()) / width - 1F;
        float top = 2F * (bounds.y() + bounds.height()) / height - 1F;
        var mesh = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        mesh.addVertex(left, bottom, 0); mesh.addVertex(right, bottom, 0);
        mesh.addVertex(right, top, 0); mesh.addVertex(left, top, 0);
        shader.drawRegion(mesh.buildOrThrow());
    }

    static void releaseIfIdle() {
        if (scene != null && System.nanoTime() - lastUse > 15_000_000_000L) release();
    }

    static void release() {
        if (scene == null) return;
        int readTarget = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int drawTarget = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        scene.destroyBuffers();
        scene = null;
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readTarget);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawTarget);
    }
}
