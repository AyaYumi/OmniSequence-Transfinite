package com.atir.molecularmanipulator.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.nio.ByteBuffer;
import java.util.function.Consumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/** Worker-owned world-space geometry; GPU effect layers need only position and color as input. */
public final class PreparedColorVertices implements VertexConsumer, AutoCloseable {
    private static final int COLOR_STRIDE = 16;
    private static final PreparedColorVertices IMMEDIATE = new PreparedColorVertices();
    private static boolean recording;
    private final Vector3f transformed = new Vector3f();
    private final float[] points = new float[18 * 3];
    private final int[] colors = new int[18];
    private ByteBuffer storage;
    private int count, stride = COLOR_STRIDE, nextStride = COLOR_STRIDE;
    private long materials, nextMaterials;

    /** Render-thread only. Never retain a builder past this single POSITION_COLOR pass. */
    static void render(VertexConsumer target, Consumer<VertexConsumer> emit) {
        if (recording || !VanillaEffectBatch.available() && !SodiumVertexBatch.available()) {
            emit.accept(target);
            return;
        }
        recording = true;
        try {
            IMMEDIATE.captureTarget(target);
            emit.accept(IMMEDIATE.begin());
            IMMEDIATE.submit(target);
        } finally { recording = false; }
    }

    static void clearImmediate() { IMMEDIATE.close(); }

    public VertexConsumer begin() {
        count = 0;
        stride = nextStride;
        materials = nextMaterials;
        return this;
    }

    int stride() { return stride; }
    long materials() { return materials; }
    void advance(int vertices) { count += vertices; }

    ByteBuffer reserve(int vertices) {
        int bytes = Math.multiplyExact(Math.addExact(count, vertices), stride);
        if (storage == null || bytes > storage.capacity()) {
            if (bytes > 1 << 30) throw new IllegalStateException("Effect mesh too large");
            int capacity = Math.max(65536, Integer.highestOneBit(bytes - 1) << 1);
            storage = storage == null ? MemoryUtil.memAlloc(capacity) : MemoryUtil.memRealloc(storage, capacity);
        }
        return storage;
    }

    @Override public VertexConsumer addVertex(float x, float y, float z) {
        if (storage == null || (count + 1) * stride > storage.capacity()) reserve(1);
        long pointer = MemoryUtil.memAddress(storage) + (long) count * stride;
        MemoryUtil.memPutFloat(pointer, x);
        MemoryUtil.memPutFloat(pointer + 4, y);
        MemoryUtil.memPutFloat(pointer + 8, z);
        return this;
    }

    @Override public VertexConsumer addVertex(org.joml.Matrix4fc pose, float x, float y, float z) {
        pose.transformPosition(x, y, z, transformed);
        return addVertex(transformed.x, transformed.y, transformed.z);
    }

    @Override public VertexConsumer setColor(int color) {
        long pointer = MemoryUtil.memAddress(storage) + (long) count * stride;
        MemoryUtil.memPutInt(pointer + 12, rgba(color));
        if (stride == 24) MemoryUtil.memPutLong(pointer + 16, materials);
        count++;
        return this;
    }

    private static int rgba(int color) {
        return color & 0xFF00FF00 | color >>> 16 & 255 | (color & 255) << 16;
    }

    /** Reserve the complete face before taking its native address: reserve may relocate storage. */
    void quad(Matrix4f pose, int color, float ax, float ay, float az, float bx, float by, float bz,
            float cx, float cy, float cz, float dx, float dy, float dz) {
        if (storage == null || (count + 4) * stride > storage.capacity()) reserve(4);
        long first = MemoryUtil.memAddress(storage) + (long) count * stride;
        int packed = rgba(color);
        put(first, pose, packed, ax, ay, az);
        put(first + stride, pose, packed, bx, by, bz);
        put(first + 2L * stride, pose, packed, cx, cy, cz);
        put(first + 3L * stride, pose, packed, dx, dy, dz);
        count += 4;
    }

    private void put(long pointer, Matrix4f pose, int packed, float x, float y, float z) {
        pose.transformPosition(x, y, z, transformed);
        MemoryUtil.memPutFloat(pointer, transformed.x);
        MemoryUtil.memPutFloat(pointer + 4, transformed.y);
        MemoryUtil.memPutFloat(pointer + 8, transformed.z);
        MemoryUtil.memPutInt(pointer + 12, packed);
        if (stride == 24) MemoryUtil.memPutLong(pointer + 16, materials);
    }

    // Small indexed primitives are expanded here, not in the builder: each face
    // still has its own centroid, winding, attributes and place in the sort.
    void point(int index, Matrix4f pose, Vec3 value, int color) {
        point(index, pose, value.x, value.y, value.z, color);
    }

    void point(int index, Matrix4f pose, double x, double y, double z, int color) {
        pose.transformPosition((float) x, (float) y, (float) z, transformed);
        points[3 * index] = transformed.x;
        points[3 * index + 1] = transformed.y;
        points[3 * index + 2] = transformed.z;
        colors[index] = rgba(color);
    }

    void indexed(int[] order) {
        if (storage == null || (count + order.length) * stride > storage.capacity()) reserve(order.length);
        long pointer = MemoryUtil.memAddress(storage) + (long) count * stride;
        for (int index : order) {
            MemoryUtil.memPutFloat(pointer, points[3 * index]);
            MemoryUtil.memPutFloat(pointer + 4, points[3 * index + 1]);
            MemoryUtil.memPutFloat(pointer + 8, points[3 * index + 2]);
            MemoryUtil.memPutInt(pointer + 12, colors[index]);
            if (stride == 24) MemoryUtil.memPutLong(pointer + 16, materials);
            pointer += stride;
        }
        count += order.length;
    }

    @Override public VertexConsumer setColor(int r, int g, int b, int a) {
        return setColor(a << 24 | r << 16 | g << 8 | b);
    }

    public void submit(VertexConsumer target) {
        if (count == 0) return;
        if ((count & 3) != 0) throw new IllegalStateException("Incomplete prepared color quad");
        submitPacked(target, storage, count, stride, materials);
        captureTarget(target);
    }

    static void submitPacked(VertexConsumer target, ByteBuffer storage, int count, int stride, long materials) {
        if (stride == COLOR_STRIDE && VanillaEffectBatch.append(target, DefaultVertexFormat.POSITION_COLOR,
                storage, 0, count)) return;
        if (target instanceof SingularityShaderVertices adapter
                && adapter.submitColor(MemoryUtil.memAddress(storage), count, stride, materials)) return;
        var writer = SodiumVertexBatch.of(target);
        if (stride == COLOR_STRIDE && writer != null && writer.format() == DefaultVertexFormat.POSITION_COLOR) {
            try (var stack = MemoryStack.stackPush()) { writer.push(stack, MemoryUtil.memAddress(storage), count); }
            return;
        }
        long pointer = MemoryUtil.memAddress(storage);
        for (int vertex = 0; vertex < count; vertex++, pointer += stride) {
            int color = MemoryUtil.memGetInt(pointer + 12);
            target.addVertex(MemoryUtil.memGetFloat(pointer), MemoryUtil.memGetFloat(pointer + 4),
                    MemoryUtil.memGetFloat(pointer + 8))
                    .setColor(color & 0xFF00FF00 | color >>> 16 & 255 | (color & 255) << 16);
        }
    }

    /** Render-thread observation only; begin() on the next worker uses this verified target hint. */
    void captureTarget(VertexConsumer target) {
        if (target instanceof SingularityShaderVertices adapter) {
            nextStride = adapter.preparedColorStride();
            nextMaterials = adapter.preparedColorMaterials();
        } else nextStride = COLOR_STRIDE;
    }

    public int count() { return count; }
    @Override public void close() {
        if (storage != null) MemoryUtil.memFree(storage);
        storage = null; count = 0; stride = nextStride = COLOR_STRIDE; materials = nextMaterials = 0;
    }
    @Override public VertexConsumer setUv(float u, float v) { return this; }
    @Override public VertexConsumer setUv1(int u, int v) { return this; }
    @Override public VertexConsumer setUv2(int u, int v) { return this; }
    @Override public VertexConsumer setLineWidth(float width) { return this; }
    @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
}
