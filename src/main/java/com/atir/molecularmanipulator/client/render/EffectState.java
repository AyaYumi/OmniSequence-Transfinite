package com.atir.molecularmanipulator.client.render;

import com.mojang.blaze3d.opengl.GlConst;
import com.mojang.blaze3d.opengl.GlStateManager;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.lwjgl.opengl.*;

/** Restore both the GL bindings and Blaze3D's cached blend, depth and texture state. */
final class EffectState implements AutoCloseable {
    private final int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
    private final int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
    private final int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
    private final int vao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
    private final int buffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
    private final int active = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
    private final int depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
    private final int src = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB), dst = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
    private final int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA), dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
    private final boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST), write = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
    private final boolean blend = GL11.glIsEnabled(GL11.GL_BLEND), cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
    private final boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST), stencil = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
    private final boolean logic = GL11.glIsEnabled(GL11.GL_COLOR_LOGIC_OP);
    private final int[] viewport = new int[4], textures = new int[4], samplers = new int[4];
    private final int colorMask;

    EffectState() {
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        int[] mask = new int[4];
        GL11.glGetIntegerv(GL11.GL_COLOR_WRITEMASK, mask);
        colorMask = mask[0] | mask[1] << 1 | mask[2] << 2 | mask[3] << 3;
        for (int i = 0; i < textures.length; i++) {
            GlStateManager._activeTexture(GL13.GL_TEXTURE0 + i);
            textures[i] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            samplers[i] = GL11.glGetInteger(GL33.GL_SAMPLER_BINDING);
        }
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
    }

    EffectState(RenderType layer) {
        this();
        EffectProgram.bind(layer.outputTarget().getRenderTarget());
        var pipeline = layer.pipeline();
        GlStateManager._enableDepthTest();
        GlStateManager._depthFunc(GL11.GL_LEQUAL);
        GlStateManager._depthMask(pipeline.getDepthStencilState() != null && pipeline.getDepthStencilState().writeDepth());
        if (pipeline.isCull()) GlStateManager._enableCull(); else GlStateManager._disableCull();
        pipeline.getColorTargetState().blendFunction().ifPresentOrElse(blending -> {
            GlStateManager._enableBlend();
            GlStateManager._blendFuncSeparate(GlConst.toGl(blending.sourceColor()), GlConst.toGl(blending.destColor()),
                    GlConst.toGl(blending.sourceAlpha()), GlConst.toGl(blending.destAlpha()));
        }, GlStateManager::_disableBlend);
    }

    @Override public void close() {
        GlStateManager._glUseProgram(program);
        GlStateManager._glBindVertexArray(vao);
        GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, buffer);
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
        GlStateManager._viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
        GlStateManager._depthMask(write);
        GlStateManager._depthFunc(depthFunc);
        GlStateManager._blendFuncSeparate(src, dst, srcAlpha, dstAlpha);
        GlStateManager._colorMask(colorMask);
        if (scissor) GlStateManager._enableScissorTest(); else GlStateManager._disableScissorTest();
        if (logic) GlStateManager._enableColorLogicOp(); else GlStateManager._disableColorLogicOp();
        if (stencil) GlStateManager._enableStencilTest(); else GlStateManager._disableStencilTest();
        if (depth) GlStateManager._enableDepthTest(); else GlStateManager._disableDepthTest();
        if (blend) GlStateManager._enableBlend(); else GlStateManager._disableBlend();
        if (cull) GlStateManager._enableCull(); else GlStateManager._disableCull();
        for (int i = 0; i < textures.length; i++) {
            GlStateManager._activeTexture(GL13.GL_TEXTURE0 + i);
            GlStateManager._bindTexture(textures[i]);
            GL33.glBindSampler(i, samplers[i]);
        }
        GlStateManager._activeTexture(active);
    }
}
