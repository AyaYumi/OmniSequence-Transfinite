package com.atir.molecularmanipulator.client.render;

import com.atir.molecularmanipulator.starcomputation.StarOrreryLayout;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.*;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/** Render-thread scratch. The buffer source owns the instance records, not a separate command queue. */
final class StarOrreryGpuAnchors {
    private static final int GLOW = 3;
    private static final int STRIDE = 4 * DefaultVertexFormat.POSITION_TEX.getVertexSize();
    private final Layer[] layers = new Layer[4];
    private final int[][] slots = new int[3][];
    private final int[] counts = new int[3];
    private ShaderInstance checkedShader;
    private boolean compatible;
    private Instances instances;
    private boolean packed;

    StarOrreryGpuAnchors() {
        int capacity = 0;
        for (int ring = 0; ring < StarOrreryLayout.RINGS; ring++) capacity += StarOrreryLayout.slotCount(ring);
        for (int i = 0; i < slots.length; i++) slots[i] = new int[capacity];
    }

    boolean capture(MultiBufferSource buffers, int lit, int effects, Vec3 camera, Matrix4f clip, Matrix4f pose, float time) {
        var shader = OmniShaders.starOrreryAnchor();
        if (lit == 0 || shader == null || SingularityEffectLayers.shadersActive()
                || !(buffers instanceof MultiBufferSource.BufferSource)) return false;
        if (checkedShader != shader) {
            clear();
            checkedShader = shader;
            compatible = supports(shader.getId());
        }
        if (!compatible) return false;
        collect(lit, effects, camera, clip, pose, time);
        return true;
    }

    void collect(int lit, int effects, Vec3 camera, Matrix4f clip, Matrix4f pose, float time) {
        packed = false;
        if (NativeEffects.AVAILABLE && lit >= 4 && STRIDE == 80
                && (VanillaEffectBatch.available() || SodiumVertexBatch.available())) {
            if (instances == null) instances = new Instances(slots[0].length);
            packed = instances.prepare(lit, effects, camera, clip, pose, time);
            if (packed) return;
        }
        var view = new FrustumIntersection(clip);
        java.util.Arrays.fill(counts, 0);
        for (int ring = 0; ring < lit; ring++) {
            for (int slot = 0; slot < StarOrreryLayout.slotCount(ring); slot++) {
                var p = StarOrreryAnchorEffects.marker(ring, slot);
                if (!view.testSphere(p.getX(), p.getY(), p.getZ(), .4F)) continue;
                int detail = StarOrreryAnchorEffects.detailLevel(effects, camera, p);
                slots[detail][counts[detail]++] = ring << 16 | slot;
            }
        }
    }

    static boolean supports(int program) {
        if (!GL.getCapabilities().OpenGL33 || GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) return false;
        for (var name : new String[]{"Position", "Origin", "UV0", "AxisX", "AxisY", "AxisZ", "TintRG", "TintB"}) {
            if (GL20.glGetAttribLocation(program, name) < 0) return false;
        }
        return true;
    }

    void submit(MultiBufferSource buffers, Matrix4f pose, int effects, float time, boolean glow) {
        for (int kind = glow ? GLOW : 0; kind <= (glow ? GLOW : 2); kind++) {
            if (count(kind) == 0) continue;
            if (layers[kind] == null) layers[kind] = new Layer(kind, OmniRenderLayers.anchorBase(glow));
            submitGroup(kind, buffers.getBuffer(layers[kind]), pose, effects, time);
        }
    }

    int count(int kind) { return packed ? instances.count(kind) : counts[Math.min(kind, 2)]; }

    void submitGroup(int kind, VertexConsumer out, Matrix4f pose, int effects, float time) {
        if (packed) {
            instances.submit(kind, out);
            return;
        }
        int group = Math.min(kind, 2);
        for (int i = 0; i < counts[group]; i++) {
            int key = slots[group][i], ring = key >>> 16, slot = key & 65535;
            var p = StarOrreryAnchorEffects.marker(ring, slot);
            float phase = effects == 0 ? 0 : StarOrreryAnchorEffects.scanProgress(ring, slot, time);
            instance(out, pose, p.getX(), p.getY(), p.getZ(), phase, kind, StarOrreryAnchorEffects.tierColor(ring));
        }
    }

    static final class Instances {
        private final int capacity;
        private final int[] ends = new int[StarOrreryLayout.RINGS];
        private final ByteBuffer markers, records, matrices = NativeEffects.direct(160);
        private final Vector4f plane = new Vector4f();

        Instances(int capacity) {
            this.capacity = capacity;
            markers = NativeEffects.direct(capacity * 24);
            records = NativeEffects.direct(16 + 4 * capacity * STRIDE);
            for (int ring = 0; ring < ends.length; ring++) {
                for (int slot = 0; slot < StarOrreryLayout.slotCount(ring); slot++) {
                    var p = StarOrreryAnchorEffects.marker(ring, slot);
                    markers.putFloat(p.getX()).putFloat(p.getY()).putFloat(p.getZ())
                            .putInt(StarOrreryAnchorEffects.tierColor(ring)).putInt(ring).putInt(slot);
                }
                ends[ring] = markers.position() / 24;
            }
            markers.flip();
        }

        boolean prepare(int lit, int effects, Vec3 camera, Matrix4f clip, Matrix4f pose, float time) {
            pose.get(0, matrices);
            for (int i = 0; i < 6; i++) clip.frustumPlane(i, plane).get(64 + i * 16, matrices);
            double near = StarOrreryAnchorEffects.DETAIL_DISTANCE, far = StarOrreryAnchorEffects.DATUM_DISTANCE;
            return NativeEffects.anchors(markers, matrices, records, capacity, ends[lit-1], effects,
                    camera.x, camera.y, camera.z, time / (double) StarOrreryAnchorEffects.CYCLE_SECONDS, near*near, far*far);
        }

        int count(int kind) { return records.getInt(4 * kind); }

        void submit(int kind, VertexConsumer out) {
            int offset = 16 + kind * capacity * STRIDE, vertices = 4 * count(kind);
            if (VanillaEffectBatch.append(out, DefaultVertexFormat.POSITION_TEX, records, offset, vertices)) return;
            var writer = SodiumVertexBatch.of(out);
            if (writer != null && writer.format() == DefaultVertexFormat.POSITION_TEX) {
                try (var stack = MemoryStack.stackPush()) {
                    writer.push(stack, MemoryUtil.memAddress(records) + offset, vertices);
                }
            } else {
                for (int i = 0; i < vertices; i++, offset += 20) {
                    out.addVertex(records.getFloat(offset), records.getFloat(offset+4), records.getFloat(offset+8))
                            .setUv(records.getFloat(offset+12), records.getFloat(offset+16));
                }
            }
        }
    }

    // One unsorted POSITION_TEX quad encodes an affine transform and animation data (80 bytes).
    static void instance(VertexConsumer out, Matrix4f pose, float x, float y, float z, float phase, int kind, int rgb) {
        out.addVertex(pose, x, y, z).setUv(phase, kind);
        out.addVertex(pose.m00(), pose.m01(), pose.m02()).setUv(rgb >> 16 & 255, rgb >> 8 & 255);
        out.addVertex(pose.m10(), pose.m11(), pose.m12()).setUv(rgb & 255, 0);
        out.addVertex(pose.m20(), pose.m21(), pose.m22()).setUv(0, 0);
    }

    void clear() {
        checkedShader = null;
        compatible = false;
        for (int i = 0; i < layers.length; i++) {
            if (layers[i] != null) layers[i].mesh.close();
            layers[i] = null;
        }
    }

    private static final class Layer extends RenderType {
        private final Mesh mesh;

        Layer(int kind, RenderType base) {
            super("star_orrery_anchor_" + kind, DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.QUADS,
                    4096, false, false, base::setupRenderState, base::clearRenderState);
            mesh = new Mesh(kind);
        }

        @Override public void draw(MeshData data) {
            try (data) {
                var shader = OmniShaders.starOrreryAnchor();
                if (shader == null) return;
                setupRenderState();
                try {
                    shader.setDefaultUniforms(VertexFormat.Mode.QUADS, RenderSystem.getModelViewMatrix(),
                            RenderSystem.getProjectionMatrix(), Minecraft.getInstance().getWindow());
                    shader.apply();
                    try { mesh.draw(shader.getId(), data.vertexBuffer()); }
                    finally { shader.clear(); }
                } finally { clearRenderState(); }
            }
        }
    }

    static final class Mesh implements AutoCloseable {
        private final int kind;
        private int vao, template, instances, indices, count;

        Mesh(int kind) { this.kind = kind; }

        private void attribute(int program, String name, int size, int offset) {
            int location = GL20.glGetAttribLocation(program, name);
            GL20.glEnableVertexAttribArray(location);
            GL20.glVertexAttribPointer(location, size, GL11.GL_FLOAT, false, STRIDE, offset);
            GL33.glVertexAttribDivisor(location, 1);
        }

        private void upload(int program) {
            vao = GL30.glGenVertexArrays();
            GL30.glBindVertexArray(vao);
            template = GL15.glGenBuffers();
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, template);
            try (var storage = new ByteBufferBuilder(4096)) {
                var builder = new BufferBuilder(storage, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                StarOrreryAnchorEffects.template(builder, kind);
                try (var data = builder.buildOrThrow()) {
                    count = data.drawState().vertexCount() / 4 * 6;
                    GL15.glBufferData(GL15.GL_ARRAY_BUFFER, data.vertexBuffer(), GL15.GL_STATIC_DRAW);
                }
            }
            int position = GL20.glGetAttribLocation(program, "Position");
            GL20.glEnableVertexAttribArray(position);
            GL20.glVertexAttribPointer(position, 3, GL11.GL_FLOAT, false, DefaultVertexFormat.POSITION_COLOR.getVertexSize(), 0L);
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
            attribute(program, "Origin", 3, 0);
            attribute(program, "UV0", 2, 12);
            attribute(program, "AxisX", 3, 20);
            attribute(program, "TintRG", 2, 32);
            attribute(program, "AxisY", 3, 40);
            attribute(program, "TintB", 1, 52);
            attribute(program, "AxisZ", 3, 60);
        }

        void draw(int program, ByteBuffer records) {
            int previousArray = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
            int previousBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
            try {
                if (vao == 0) upload(program);
                else {
                    GL30.glBindVertexArray(vao);
                    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, instances);
                }
                GL15.glBufferData(GL15.GL_ARRAY_BUFFER, records, GL15.GL_STREAM_DRAW);
                GL31.glDrawElementsInstanced(GL11.GL_TRIANGLES, count, GL11.GL_UNSIGNED_INT, 0L, records.remaining() / STRIDE);
            } finally {
                GL30.glBindVertexArray(previousArray);
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousBuffer);
            }
        }

        @Override public void close() {
            if (vao == 0) return;
            GL30.glDeleteVertexArrays(vao);
            GL15.glDeleteBuffers(template);
            GL15.glDeleteBuffers(instances);
            GL15.glDeleteBuffers(indices);
            vao = 0;
        }
    }
}
