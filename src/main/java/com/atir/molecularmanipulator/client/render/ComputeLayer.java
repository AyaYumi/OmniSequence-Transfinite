package com.atir.molecularmanipulator.client.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.opengl.GlBuffer;
import com.mojang.blaze3d.opengl.GlConst;
import com.mojang.blaze3d.opengl.GlDevice;
import com.mojang.blaze3d.opengl.GlProgram;
import com.mojang.blaze3d.opengl.GlRenderPipeline;
import com.mojang.blaze3d.opengl.GlSampler;
import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.opengl.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.*;

/** A compact marker format is buffered while the render pass consumes expanded GPU vertices. */
abstract class ComputeLayer extends RenderType {
    private final VertexFormat markers;
    final RenderType base;

    ComputeLayer(String name, RenderType base, VertexFormat markers, int bytes) {
        super(name, setup(base, bytes));
        this.markers = markers;
        this.base = base;
    }

    private static RenderSetup setup(RenderType base, int bytes) {
        var setup = RenderSetup.builder(base.pipeline()).bufferSize(bytes).setOutputTarget(base.outputTarget());
        if (base.sortOnUpload()) setup.sortOnUpload();
        if (base.affectsCrumbling()) setup.affectsCrumbling();
        return setup.createRenderSetup();
    }

    @Override public VertexFormat format() { return markers; }

    // Adopt GL storage into Blaze3D so shader packs can substitute the render pass and
    // expanded vertex format. This object owns the handle and must be closed exactly once.
    static final class GeneratedBuffer extends GlBuffer {
        GeneratedBuffer(int usage, long size, int handle) {
            super(() -> "Omni generated geometry", ((GlDevice) RenderSystem.getDevice().backend).directStateAccess(),
                    usage, size, handle, null);
        }

        static GeneratedBuffer vertices(long bytes) {
            return new GeneratedBuffer(GpuBuffer.USAGE_VERTEX, bytes, GlStateManager._glGenBuffers());
        }
    }

    final void drawGenerated(GpuBuffer vertices, int count) {
        var sequential = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        drawGenerated(vertices, sequential.getBuffer(count), sequential.type(), 0, count);
    }

    final void drawGenerated(GpuBuffer vertices, GpuBuffer indices, VertexFormat.IndexType type, int first, int count) {
        var target = base.outputTarget().getRenderTarget();
        var color = RenderSystem.outputColorTextureOverride != null
                ? RenderSystem.outputColorTextureOverride : target.getColorTextureView();
        var depth = !target.useDepth ? null : RenderSystem.outputDepthTextureOverride != null
                ? RenderSystem.outputDepthTextureOverride : target.getDepthTextureView();
        var transform = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrix(),
                new Vector4f(1F), new Vector3f(), new Matrix4f());
        var textures = base.state.getTextures();
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "Omni generated " + name, color, OptionalInt.empty(), depth, OptionalDouble.empty())) {
            pass.setPipeline(base.pipeline());
            var scissor = RenderSystem.getScissorStateForRenderTypeDraws();
            if (scissor.enabled()) pass.enableScissor(scissor.x(), scissor.y(), scissor.width(), scissor.height());
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transform);
            textures.forEach((sampler, texture) -> pass.bindTexture(sampler, texture.textureView(), texture.sampler()));
            pass.setVertexBuffer(0, vertices);
            pass.setIndexBuffer(indices, type);
            pass.drawIndexed(0, first, count, 1);
        }
    }

    static int bindIndices(int count) {
        var indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        GlStateManager._glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, ((GlBuffer) indices.getBuffer(count)).handle);
        return GlConst.toGl(indices.type());
    }

    private static void uniform(GlProgram program, String name, GpuBufferSlice slice) {
        if (slice != null && program.getUniform(name) instanceof Uniform.Ubo ubo) {
            GL30.glBindBufferRange(GL31.GL_UNIFORM_BUFFER, ubo.blockBinding(), ((GlBuffer) slice.buffer()).handle,
                    slice.offset(), slice.length());
        }
    }

    final void bindPipeline() {
        var compiled = (GlRenderPipeline) RenderSystem.getDevice().precompilePipeline(base.pipeline());
        var program = compiled.program();
        GlStateManager._glUseProgram(program.getProgramId());
        uniform(program, "Projection", RenderSystem.getProjectionMatrixBuffer());
        uniform(program, "Lighting", RenderSystem.getShaderLights());
        uniform(program, "Fog", RenderSystem.getShaderFog());
        var globals = RenderSystem.getGlobalSettingsUniform();
        if (globals != null) uniform(program, "Globals", globals.slice());
        uniform(program, "DynamicTransforms", RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrix(),
                new Vector4f(1F), new Vector3f(), new Matrix4f()));
        base.state.getTextures().forEach((name, texture) -> {
            if (program.getUniform(name) instanceof Uniform.Sampler sampler) {
                int index = sampler.samplerIndex();
                GlStateManager._activeTexture(GL13.GL_TEXTURE0 + index);
                GlStateManager._bindTexture(((GlTexture) texture.textureView().texture()).glId());
                GL33.glBindSampler(index, ((GlSampler) texture.sampler()).getId());
                GL20.glUniform1i(sampler.location(), index);
            }
        });
    }
}
