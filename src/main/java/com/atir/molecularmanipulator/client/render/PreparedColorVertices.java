package com.atir.molecularmanipulator.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.nio.ByteBuffer;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;

/** A worker writes one pass. Its render thread submits the completed quads after joining. */
final class PreparedColorVertices implements ColorVertexConsumer, AutoCloseable {
    private static final int STRIDE = 16;
    private final Vector3f transformed = new Vector3f();
    private ByteBuffer storage;
    private int count;

    VertexConsumer begin() {
        count = 0;
        return this;
    }

    @Override public VertexConsumer vertex(Matrix4f matrix, float x, float y, float z) {
        matrix.transformPosition(x, y, z, transformed);
        return vertex(transformed.x, transformed.y, transformed.z);
    }

    @Override public VertexConsumer vertex(double x, double y, double z) {
        if (storage == null) storage = MemoryUtil.memAlloc(65536);
        int offset = count * STRIDE;
        if (offset == storage.capacity()) storage = MemoryUtil.memRealloc(storage, Math.multiplyExact(offset, 2));
        storage.putFloat(offset, (float) x);
        storage.putFloat(offset + 4, (float) y);
        storage.putFloat(offset + 8, (float) z);
        return this;
    }

    @Override public VertexConsumer color(int red, int green, int blue, int alpha) {
        int offset = count * STRIDE + 12;
        storage.put(offset, (byte) red);
        storage.put(offset + 1, (byte) green);
        storage.put(offset + 2, (byte) blue);
        storage.put(offset + 3, (byte) alpha);
        return this;
    }

    @Override public void endVertex() { count++; }
    int count() { return count; }

    void submit(VertexConsumer target) {
        if (count == 0 || EmbeddiumColorBatch.submit(target, storage, count)) return;
        for (int i = 0; i < count; i++) {
            int p = i * STRIDE;
            target.vertex(storage.getFloat(p), storage.getFloat(p + 4), storage.getFloat(p + 8))
                    .color(storage.get(p + 12) & 255, storage.get(p + 13) & 255,
                            storage.get(p + 14) & 255, storage.get(p + 15) & 255).endVertex();
        }
    }

    @Override public void close() {
        if (storage != null) MemoryUtil.memFree(storage);
        storage = null;
        count = 0;
    }
}
