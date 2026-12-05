package com.atir.molecularmanipulator.client.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.ByteBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/** Native append for a direct Embeddium builder already writing POSITION_COLOR. */
final class EmbeddiumColorBatch {
    private static final Api API = Api.load();
    private EmbeddiumColorBatch() {}

    static boolean submit(VertexConsumer target, ByteBuffer vertices, int count) {
        if (API == null) return false;
        try {
            Object builder = target;
            if (target.getClass() == API.delegateType) builder = API.originalBuilder.invokeExact(target);
            if (!(builder instanceof BufferBuilder) || !API.builderType.isInstance(builder)) return false;
            Object format = API.format.invokeExact(builder);
            if (format != API.positionColor) return false;
            Object writer = API.writer.invokeExact(target);
            if (writer == null) return false;
            try (var stack = MemoryStack.stackPush()) {
                API.push.invokeExact(writer, stack, MemoryUtil.memAddress(vertices), count, format);
            }
            return true;
        } catch (Throwable failure) {
            throw new IllegalStateException("Cannot submit prepared color vertices", failure);
        }
    }

    private record Api(Class<?> builderType, Class<?> delegateType, MethodHandle originalBuilder,
                       Object positionColor, MethodHandle format, MethodHandle writer, MethodHandle push) {
        static Api load() {
            try {
                var builder = Class.forName("me.jellysquid.mods.sodium.client.render.vertex.buffer.ExtendedBufferBuilder");
                var delegate = Class.forName("me.jellysquid.mods.sodium.client.render.vertex.buffer.SodiumBufferBuilder");
                var api = Class.forName("net.caffeinemc.mods.sodium.api.vertex.buffer.VertexBufferWriter");
                var formats = Class.forName("net.caffeinemc.mods.sodium.api.vertex.format.VertexFormatRegistry");
                var desc = Class.forName("net.caffeinemc.mods.sodium.api.vertex.format.VertexFormatDescription");
                var color = formats.getMethod("get", VertexFormat.class).invoke(formats.getMethod("instance").invoke(null),
                        DefaultVertexFormat.POSITION_COLOR);
                var lookup = MethodHandles.publicLookup();
                return new Api(builder, delegate, lookup.unreflect(delegate.getMethod("getOriginalBufferBuilder"))
                        .asType(MethodType.methodType(Object.class, VertexConsumer.class)),
                        color, lookup.unreflect(builder.getMethod("sodium$getFormatDescription"))
                        .asType(MethodType.methodType(Object.class, Object.class)),
                        lookup.unreflect(api.getMethod("tryOf", VertexConsumer.class))
                                .asType(MethodType.methodType(Object.class, VertexConsumer.class)),
                        lookup.unreflect(api.getMethod("push", MemoryStack.class, long.class, int.class, desc))
                                .asType(MethodType.methodType(void.class, Object.class, MemoryStack.class,
                                        long.class, int.class, Object.class)));
            } catch (ReflectiveOperationException | LinkageError unavailable) {
                return null;
            }
        }
    }
}
