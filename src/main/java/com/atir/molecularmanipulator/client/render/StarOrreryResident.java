package com.atir.molecularmanipulator.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import java.nio.ByteBuffer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.lwjgl.opengl.*;
import org.lwjgl.system.MemoryUtil;

/** Main-view opaque and rail batches. Nothing retains a machine or its mutable pose. */
final class StarOrreryResident {
    private static final Map<ModelResourceLocation, Mesh> MODELS = new LinkedHashMap<>();
    private static final Mesh[] RAILS = new Mesh[StarOrreryEffects.RINGS * 4];
    private static final Matrix4f TRANSFORM = new Matrix4f();
    private static final Quaternionf PLANE = new Quaternionf();
    private static boolean collecting, supported, hasModels, hasRails;
    private static ShaderInstance modelShader, railShader;

    static void begin() {
        discard();
        collecting = true;
    }

    static boolean accepts(MultiBufferSource buffers) {
        if (!collecting || buffers != Minecraft.getInstance().renderBuffers().bufferSource()
                || SingularityEffectLayers.shadersActive() || !GL.getCapabilities().OpenGL33) return false;
        var model = OmniShaders.starOrreryModel();
        var rail = OmniShaders.starOrreryRing();
        if (model == null || rail == null) return false;
        if (model != modelShader || rail != railShader) {
            clear();
            collecting = true;
            modelShader = model;
            railShader = rail;
            supported = usable(model.getId(), false) && usable(rail.getId(), true);
        }
        return supported;
    }

    static boolean usable(int program, boolean rail) {
        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) return false;
        for (String name : new String[]{"Position", "Transform", "Params", rail ? "Color" : "UV0"})
            if (GL20.glGetAttribLocation(program, name) < 0) return false;
        return rail ? GL20.glGetUniformLocation(program, "Ranges") >= 0
                : GL20.glGetAttribLocation(program, "Normal") >= 0 && GL20.glGetAttribLocation(program, "Light") >= 0;
    }

    static void model(ModelResourceLocation key, List<BakedQuad> quads, Matrix4f pose, int light) {
        hasModels = true;
        var mesh = MODELS.computeIfAbsent(key, ignored -> new Mesh(quads));
        mesh.add(pose, light & 65535, light >>> 16, 0);
    }

    static void rails(Matrix4f pose, int rings, float time, boolean detailed) {
        hasRails = true;
        for (int ring = 0; ring < rings; ring++) {
            TRANSFORM.set(pose).rotate(StarOrreryMotion.planeRotation(PLANE, ring, rings, time));
            float spin = -StarOrreryEffects.beltSpin(ring, time);
            float cells = spin + StarOrreryEffects.cellDrift(ring, time);
            float panels = spin - Math.signum(StarOrreryEffects.beltSpeed(ring)) * time * .48F;
            for (int pass = 0; pass < 2; pass++) {
                int index = ring * 4 + (detailed ? 2 : 0) + pass;
                if (RAILS[index] == null) RAILS[index] = new Mesh(ring, detailed, pass == 1);
                RAILS[index].add(TRANSFORM, cells, panels, spin);
            }
        }
    }

    static void flush() {
        collecting = false;
        if (!hasModels && !hasRails) return;
        int vao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int buffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        var previousShader = RenderSystem.getShader();
        try {
            if (hasModels) draw(Sheets.cutoutBlockSheet(), modelShader, -1);
            if (hasRails) {
                draw(OmniRenderLayers.anchorBase(false), railShader, 0);
                draw(OmniRenderLayers.anchorBase(true), railShader, 1);
            }
        } finally {
            RenderSystem.setShader(() -> previousShader);
            GL30.glBindVertexArray(vao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, buffer);
            discard();
        }
    }

    private static void draw(RenderType base, ShaderInstance shader, int pass) {
        base.setupRenderState();
        try {
            shader.setDefaultUniforms(VertexFormat.Mode.QUADS, RenderSystem.getModelViewMatrix(),
                    RenderSystem.getProjectionMatrix(), Minecraft.getInstance().getWindow());
            shader.apply();
            try {
                if (pass < 0) {
                    for (var mesh : MODELS.values()) mesh.draw(shader.getId());
                } else {
                    for (int i = pass; i < RAILS.length; i += 2) if (RAILS[i] != null) RAILS[i].draw(shader.getId());
                }
            } finally {
                shader.clear();
            }
        } finally { base.clearRenderState(); }
    }

    private static void discard() {
        collecting = false;
        if (hasModels) for (var mesh : MODELS.values()) mesh.reset();
        if (hasRails) for (var mesh : RAILS) if (mesh != null) mesh.reset();
        hasModels = hasRails = false;
    }

    static void clear() {
        collecting = supported = hasModels = hasRails = false;
        modelShader = railShader = null;
        MODELS.values().forEach(Mesh::close);
        MODELS.clear();
        for (int i = 0; i < RAILS.length; i++) {
            if (RAILS[i] != null) RAILS[i].close();
            RAILS[i] = null;
        }
    }

    static final class Mesh implements AutoCloseable {
        private static final int STRIDE = 19 * Float.BYTES;
        private final int ring;
        private final boolean detailed, glow;
        private List<BakedQuad> quads;
        private ByteBuffer records = MemoryUtil.memAlloc(STRIDE * 4);
        private int vao, source, indices, instances, count, ranges;

        Mesh(List<BakedQuad> quads) {
            this(-1, false, false);
            this.quads = quads;
        }
        Mesh(int ring, boolean detailed, boolean glow) {
            this.ring = ring;
            this.detailed = detailed;
            this.glow = glow;
        }
        void add(Matrix4f pose, float x, float y, float z) {
            if (records.remaining() < STRIDE) records = MemoryUtil.memRealloc(records, records.capacity() * 2);
            pose.get(records);
            records.position(records.position() + 64);
            records.putFloat(x).putFloat(y).putFloat(z);
        }
        void reset() { records.clear(); }

        private static void attribute(int loc, int size, int type, boolean normalized, int stride, int offset) {
            GL20.glEnableVertexAttribArray(loc);
            GL20.glVertexAttribPointer(loc, size, type, normalized, stride, (long) offset);
        }

        private void upload(int program) {
            vao = GL30.glGenVertexArrays();
            GL30.glBindVertexArray(vao);
            source = GL15.glGenBuffers();
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, source);
            boolean rail = ring >= 0;
            var format = rail ? DefaultVertexFormat.POSITION_COLOR : DefaultVertexFormat.NEW_ENTITY;
            try (var storage = new ByteBufferBuilder(65536)) {
                var builder = new BufferBuilder(storage, VertexFormat.Mode.QUADS, format);
                var pose = new PoseStack();
                if (rail) StarOrreryEffects.renderRing(pose, builder, ring, 0, detailed, glow);
                else {
                    float[] white = {1, 1, 1, 1};
                    int[] dark = new int[4];
                    for (var quad : quads) builder.putBulkData(pose.last(), quad, white, 1, 1, 1, 1,
                            dark, OverlayTexture.NO_OVERLAY, false);
                }
                try (var data = builder.buildOrThrow()) {
                    count = data.drawState().vertexCount() / 4 * 6;
                    GL15.glBufferData(GL15.GL_ARRAY_BUFFER, data.vertexBuffer(), GL15.GL_STATIC_DRAW);
                }
            }
            int stride = format.getVertexSize();
            attribute(GL20.glGetAttribLocation(program, "Position"), 3, GL11.GL_FLOAT, false, stride, 0);
            if (rail) {
                ranges = GL20.glGetUniformLocation(program, "Ranges");
                attribute(GL20.glGetAttribLocation(program, "Color"), 4, GL11.GL_UNSIGNED_BYTE, true, stride, 12);
            } else {
                attribute(GL20.glGetAttribLocation(program, "UV0"), 2, GL11.GL_FLOAT, false, stride, format.getOffset(VertexFormatElement.UV0));
                attribute(GL20.glGetAttribLocation(program, "Normal"), 3, GL11.GL_BYTE, true, stride, format.getOffset(VertexFormatElement.NORMAL));
                attribute(GL20.glGetAttribLocation(program, "Light"), 2, GL11.GL_UNSIGNED_SHORT, false, stride, format.getOffset(VertexFormatElement.UV2));
            }
            indices = GL15.glGenBuffers();
            GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, indices);
            int[] triangles = new int[count];
            for (int i = 0, v = 0; i < count; i += 6, v += 4) {
                triangles[i] = triangles[i + 3] = v;
                triangles[i + 1] = v + 1;
                triangles[i + 2] = triangles[i + 4] = v + 2;
                triangles[i + 5] = v + 3;
            }
            GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, triangles, GL15.GL_STATIC_DRAW);
            instances = GL15.glGenBuffers();
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, instances);
            int transform = GL20.glGetAttribLocation(program, "Transform");
            for (int i = 0; i < 4; i++) {
                attribute(transform + i, 4, GL11.GL_FLOAT, false, STRIDE, i * 16);
                GL33.glVertexAttribDivisor(transform + i, 1);
            }
            int params = GL20.glGetAttribLocation(program, "Params");
            attribute(params, 3, GL11.GL_FLOAT, false, STRIDE, 64);
            GL33.glVertexAttribDivisor(params, 1);
        }

        void draw(int program) {
            if (records.position() == 0) return;
            if (vao == 0) upload(program);
            GL30.glBindVertexArray(vao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, instances);
            if (ring >= 0) GL20.glUniform3i(ranges, StarOrreryEffects.railEnd(ring, detailed),
                    StarOrreryEffects.cellsEnd(ring, detailed), StarOrreryEffects.panelsEnd(ring, detailed));
            records.flip();
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, records, GL15.GL_STREAM_DRAW);
            GL31.glDrawElementsInstanced(GL11.GL_TRIANGLES, count, GL11.GL_UNSIGNED_INT, 0L, records.remaining() / STRIDE);
            reset();
        }
        @Override public void close() {
            MemoryUtil.memFree(records);
            if (vao == 0) return;
            GL30.glDeleteVertexArrays(vao);
            GL15.glDeleteBuffers(source);
            GL15.glDeleteBuffers(indices);
            GL15.glDeleteBuffers(instances);
        }
    }
}
