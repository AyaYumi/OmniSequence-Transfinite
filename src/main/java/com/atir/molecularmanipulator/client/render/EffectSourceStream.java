package com.atir.molecularmanipulator.client.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import java.nio.ByteBuffer;
import org.lwjgl.opengl.*;
import org.lwjgl.system.MemoryUtil;

/** Render-thread append-only pages. A busy GPU falls back to the existing orphaned upload. */
final class EffectSourceStream implements AutoCloseable {
    private static final int MAX_SLOT_BYTES = 8 * 1024 * 1024;
    private static final int FLAGS = GL30.GL_MAP_WRITE_BIT | GL44.GL_MAP_PERSISTENT_BIT | GL44.GL_MAP_COHERENT_BIT;
    private final Slot[] slots = {new Slot(), new Slot(), new Slot()};
    private Slot page;
    private int alignment, cursor, sourceOffset, indexOffset, indexCapacity;
    private int next;

    /** Caller restores its GL_SHADER_STORAGE_BUFFER binding. Zero selects its original glBufferData path. */
    int upload(ByteBuffer source, int indexBytes) {
        indexCapacity = 0;
        int size = source.remaining();
        if (!GL.getCapabilities().OpenGL44 || size == 0 || size > MAX_SLOT_BYTES) return 0;
        if (alignment == 0) alignment = GL11.glGetInteger(GL43.GL_SHADER_STORAGE_BUFFER_OFFSET_ALIGNMENT);
        int reserved = indexBytes <= MAX_SLOT_BYTES - size ? indexBytes : 0;
        int bytes = size + reserved;
        if (page != null && cursor > MAX_SLOT_BYTES - bytes) seal();
        if (page == null && !acquire()) return 0;
        sourceOffset = cursor;
        indexOffset = cursor + size;
        indexCapacity = reserved;
        cursor = (cursor + bytes + alignment - 1) / alignment * alignment;
        MemoryUtil.memCopy(MemoryUtil.memAddress(source), MemoryUtil.memAddress(page.mapping) + sourceOffset, size);
        return page.buffer;
    }

    int sourceOffset() { return sourceOffset; }

    private boolean acquire() {
        for (int offset = 0; offset < slots.length; offset++) {
            int index = (next + offset) % slots.length;
            Slot slot = slots[index];
            if (!slot.ready()) continue;
            slot.ensure();
            page = slot;
            cursor = 0;
            next = (index + 1) % slots.length;
            return true;
        }
        return false;
    }

    int uploadIndices(ByteBuffer indices) {
        if (page == null || indexCapacity == 0 || indices.remaining() > indexCapacity) return 0;
        MemoryUtil.memCopy(MemoryUtil.memAddress(indices), MemoryUtil.memAddress(page.mapping) + indexOffset,
                indices.remaining());
        indexCapacity = 0;
        return page.buffer;
    }

    int indexOffset() { return indexOffset; }

    GpuBuffer indexBuffer() {
        if (page.indices == null) {
            page.indices = new ComputeLayer.GeneratedBuffer(GpuBuffer.USAGE_INDEX, MAX_SLOT_BYTES, page.buffer);
        }
        return page.indices;
    }

    // The next upload happens after the previous draw. One fence covers all readers of this page.
    void seal() {
        if (page != null) {
            page.fence = GL32.glFenceSync(GL32.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
            if (page.fence == 0) throw new IllegalStateException("Cannot fence effect source page");
            page = null;
        }
    }

    @Override public void close() {
        if (alignment == 0) return;
        page = null;
        alignment = cursor = next = indexCapacity = 0;
        int previous = GL11.glGetInteger(GL43.GL_SHADER_STORAGE_BUFFER_BINDING);
        try { for (Slot slot : slots) slot.close(); }
        finally { GL15.glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, previous); }
    }

    private static final class Slot implements AutoCloseable {
        int buffer;
        GpuBuffer indices;
        ByteBuffer mapping;
        long fence;

        boolean ready() {
            if (fence == 0) return true;
            int state = GL32.glClientWaitSync(fence, 0, 0);
            if (state != GL32.GL_ALREADY_SIGNALED && state != GL32.GL_CONDITION_SATISFIED) return false;
            GL32.glDeleteSync(fence); fence = 0;
            return true;
        }

        void ensure() {
            if (mapping != null) return;
            buffer = GL15.glGenBuffers();
            GL15.glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, buffer);
            GL44.glBufferStorage(GL43.GL_SHADER_STORAGE_BUFFER, MAX_SLOT_BYTES, FLAGS);
            mapping = GL30.glMapBufferRange(GL43.GL_SHADER_STORAGE_BUFFER, 0, MAX_SLOT_BYTES, FLAGS);
            if (mapping == null) {
                close();
                throw new IllegalStateException("Cannot map effect source stream");
            }
        }

        @Override public void close() {
            if (fence != 0) { GL32.glDeleteSync(fence); fence = 0; }
            if (buffer == 0) return;
            GL15.glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, buffer);
            if (mapping != null) { GL15.glUnmapBuffer(GL43.GL_SHADER_STORAGE_BUFFER); mapping = null; }
            if (indices == null) GL15.glDeleteBuffers(buffer);
            else { indices.close(); indices = null; }
            buffer = 0;
        }
    }
}
