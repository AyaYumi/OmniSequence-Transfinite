package com.atir.molecularmanipulator.client.render;

import com.atir.molecularmanipulator.MolecularManipulator;
import com.atir.molecularmanipulator.diagnostics.RateLimitedLog;
import com.mojang.blaze3d.opengl.GlDevice;
import com.mojang.blaze3d.opengl.GlSampler;
import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.vertex.MeshData;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.joml.Matrix4fc;
import org.joml.Vector3fc;
import org.lwjgl.opengl.*;
import org.lwjgl.system.MemoryStack;

/** OpenGL programs for instancing and scene passes with custom uniform layouts. */
final class EffectProgram implements AutoCloseable {
    private static final Pattern IMPORT = Pattern.compile("#moj_import\\s+<molecularmanipulator:([a-z0-9_.]+)>");
    private final int id;
    private final Map<String, Parameter> uniforms = new HashMap<>();
    private final Map<String, Integer> samplers = new HashMap<>();
    private int array, vertices;

    private EffectProgram(int id) { this.id = id; }

    static CameraRenderState camera() {
        return Minecraft.getInstance().gameRenderer.getGameRenderState().levelRenderState.cameraRenderState;
    }

    static Optional<EffectProgram> compile(String vertex, String fragment) {
        if (!(RenderSystem.getDevice().backend instanceof GlDevice)) return Optional.empty();
        int program = GL20.glCreateProgram();
        try {
            attach(program, GL20.GL_VERTEX_SHADER, "core/" + vertex + ".vsh");
            attach(program, GL20.GL_FRAGMENT_SHADER, "core/" + fragment + ".fsh");
            GL20.glBindAttribLocation(program, 0, "Position");
            GL20.glBindAttribLocation(program, 1, vertex.endsWith("_ring") || vertex.endsWith("_color") ? "Color" : "UV0");
            GL30.glBindFragDataLocation(program, 0, "fragColor");
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) throw new IOException(GL20.glGetProgramInfoLog(program));
            return Optional.of(new EffectProgram(program));
        } catch (IOException | RuntimeException failure) {
            GL20.glDeleteProgram(program);
            RateLimitedLog.warn("Cannot link effect {}/{}: {}", vertex, fragment, failure.toString());
            return Optional.empty();
        }
    }

    private static void attach(int program, int type, String resource) throws IOException {
        var source = new StringBuilder();
        var manager = Minecraft.getInstance().getResourceManager();
        try (var reader = manager.openAsReader(MolecularManipulator.id("shaders/" + resource))) {
            for (String line; (line = reader.readLine()) != null;) {
                var match = IMPORT.matcher(line.strip());
                if (match.matches()) {
                    try (var include = manager.openAsReader(MolecularManipulator.id("shaders/include/" + match.group(1)))) {
                        include.lines().forEach(value -> source.append(value).append('\n'));
                    }
                } else source.append(line).append('\n');
            }
        }
        int shader = GL20.glCreateShader(type);
        try {
            GL20.glShaderSource(shader, source);
            GL20.glCompileShader(shader);
            if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == 0) throw new IOException(GL20.glGetShaderInfoLog(shader));
            GL20.glAttachShader(program, shader);
        } finally { GL20.glDeleteShader(shader); }
    }

    int getId() { return id; }
    // Bind once before setting uniforms. EffectState restores the previous program after the pass.
    void apply() { GlStateManager._glUseProgram(id); }

    Parameter getUniform(String name) {
        var value = uniforms.computeIfAbsent(name, key -> new Parameter(GL20.glGetUniformLocation(id, key)));
        return value.location < 0 ? null : value;
    }

    Parameter safeGetUniform(String name) {
        var value = getUniform(name);
        return value == null ? Parameter.UNUSED : value;
    }

    record Parameter(int location) {
        static final Parameter UNUSED = new Parameter(-1);
        void set(int value) { GL20.glUniform1i(location, value); }
        void set(float value) { GL20.glUniform1f(location, value); }
        void set(float x, float y) { GL20.glUniform2f(location, x, y); }
        void set(float x, float y, float z) { GL20.glUniform3f(location, x, y, z); }
        void set(float x, float y, float z, float w) { GL20.glUniform4f(location, x, y, z, w); }
        void set(Vector3fc v) { set(v.x(), v.y(), v.z()); }
        void set(float[] values) { GL20.glUniform1fv(location, values); }
        void set(Matrix4fc matrix) {
            try (var stack = MemoryStack.stackPush()) {
                GL20.glUniformMatrix4fv(location, false, matrix.get(stack.mallocFloat(16)));
            }
        }
    }

    static int fbo(RenderTarget target) {
        var gl = (GlDevice) RenderSystem.getDevice().backend;
        return ((GlTexture) target.getColorTexture()).getFbo(gl.directStateAccess(), target.getDepthTexture());
    }

    static void bind(RenderTarget target) {
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo(target));
        GlStateManager._viewport(0, 0, target.width, target.height);
    }

    void setSampler(String name, GpuTexture texture) {
        var uniform = getUniform(name);
        if (uniform == null) return;
        int unit = samplers.computeIfAbsent(name, ignored -> samplers.size());
        var filter = name.equals("SceneColor") || name.equals("Sampler2") ? FilterMode.LINEAR : FilterMode.NEAREST;
        var sampler = (GlSampler) RenderSystem.getSamplerCache().getClampToEdge(filter);
        GlStateManager._activeTexture(GL13.GL_TEXTURE0 + unit);
        GlStateManager._bindTexture(((GlTexture) texture).glId());
        GL33.glBindSampler(unit, sampler.getId());
        uniform.set(unit);
    }

    void setDefaultUniforms() {
        var camera = camera();
        var fog = camera.fogData;
        safeGetUniform("ModelViewMat").set(RenderSystem.getModelViewMatrix());
        safeGetUniform("ProjMat").set(camera.projectionMatrix);
        safeGetUniform("ColorModulator").set(1, 1, 1, 1);
        safeGetUniform("FogStart").set(fog.renderDistanceStart);
        safeGetUniform("FogEnd").set(fog.renderDistanceEnd);
        safeGetUniform("FogShape").set(1);
        safeGetUniform("FogColor").set(fog.color.x, fog.color.y, fog.color.z, fog.color.w);
        if (getUniform("Sampler0") != null) {
            var mc = Minecraft.getInstance();
            setSampler("Sampler0", mc.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).getTexture());
            setSampler("Sampler1", mc.gameRenderer.overlayTexture().getTextureView().texture());
            setSampler("Sampler2", mc.gameRenderer.lightmap().texture());
            safeGetUniform("Light0_Direction").set(.2F, 1F, -.7F);
            safeGetUniform("Light1_Direction").set(-.2F, 1F, .7F);
        }
    }

    void drawRegion(MeshData mesh) {
        try (mesh) {
            if (array == 0) {
                array = GL30.glGenVertexArrays();
                vertices = GL15.glGenBuffers();
            }
            GlStateManager._glBindVertexArray(array);
            GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, vertices);
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, mesh.vertexBuffer(), GL15.GL_STREAM_DRAW);
            GL20.glEnableVertexAttribArray(0);
            GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, 12, 0L);
            GL11.glDrawArrays(GL11.GL_TRIANGLE_FAN, 0, 4);
        }
    }

    @Override public void close() {
        if (array != 0) {
            GL30.glDeleteVertexArrays(array);
            GlStateManager._glDeleteBuffers(vertices);
        }
        GL20.glDeleteProgram(id);
    }
}
