package com.atir.molecularmanipulator.client.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.ref.Reference;
import java.nio.ByteBuffer;
import org.lwjgl.system.MemoryUtil;

/** Bulk append for plain, complete effect quads only. Sodium has its own writer. */
final class VanillaEffectBatch {
    private static final Access ACCESS = access();
    private record Access(VarHandle buffer, VarHandle format, VarHandle mode, VarHandle building,
            VarHandle remaining, VarHandle count, VarHandle pointer) {}

    private static Access access() {
        if (!NativeEffects.AVAILABLE || SodiumVertexBatch.available()) return null;
        try {
            var type = BufferBuilder.class;
            var lookup = MethodHandles.privateLookupIn(type, MethodHandles.lookup());
            return new Access(lookup.findVarHandle(type, "buffer", ByteBufferBuilder.class),
                    lookup.findVarHandle(type, "format", VertexFormat.class),
                    lookup.findVarHandle(type, "mode", VertexFormat.Mode.class),
                    lookup.findVarHandle(type, "building", boolean.class),
                    lookup.findVarHandle(type, "elementsToFill", int.class),
                    lookup.findVarHandle(type, "vertices", int.class),
                    lookup.findVarHandle(type, "vertexPointer", long.class));
        } catch (ReflectiveOperationException | SecurityException incompatible) {
            return null;
        }
    }

    static boolean available() { return ACCESS != null; }

    static boolean append(VertexConsumer out, VertexFormat format, ByteBuffer source, int offset, int vertices) {
        if (ACCESS == null || out.getClass() != BufferBuilder.class || vertices <= 0 || (vertices & 3) != 0
                || !(format == DefaultVertexFormat.POSITION_COLOR && format.getVertexSize() == 16
                        || format == DefaultVertexFormat.POSITION_TEX && format.getVertexSize() == 20)
                || ACCESS.format.get(out) != format || ACCESS.mode.get(out) != VertexFormat.Mode.QUADS
                || !(boolean) ACCESS.building.get(out) || (int) ACCESS.remaining.get(out) != 0) return false;
        int previous = (int) ACCESS.count.get(out);
        if ((previous & 3) != 0) return false;
        int total = Math.addExact(previous, vertices);
        int bytes = Math.multiplyExact(vertices, format.getVertexSize());
        if (!source.isDirect() || offset < 0 || offset > source.limit() - bytes) return false;
        // reserve can relocate the builder. Publish the new last vertex only after the copy.
        long start = ((ByteBufferBuilder) ACCESS.buffer.get(out)).reserve(bytes);
        MemoryUtil.memCopy(MemoryUtil.memAddress(source, offset), start, bytes);
        Reference.reachabilityFence(source);
        ACCESS.pointer.set(out, start + bytes - format.getVertexSize());
        ACCESS.count.set(out, total);
        return true;
    }
}
