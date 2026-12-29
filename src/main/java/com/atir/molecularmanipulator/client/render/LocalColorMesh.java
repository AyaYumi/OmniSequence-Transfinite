package com.atir.molecularmanipulator.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.function.BiConsumer;

public final class LocalColorMesh {
    private final float[] positions;
    private final int[] colors;
    private final ByteBuffer template;

    private LocalColorMesh(Builder builder) {
        if (builder.awaitingColor || (builder.count & 3) != 0) throw new IllegalStateException("Incomplete cached quad");
        positions = Arrays.copyOf(builder.positions, builder.count * 3);
        colors = Arrays.copyOf(builder.colors, builder.count);
        if (NativeEffects.AVAILABLE && colors.length >= 128 && colors.length <= 1_048_576) {
            template = NativeEffects.direct(colors.length * 16);
            for (int i = 0; i < colors.length; i++) {
                template.putFloat(positions[i*3]).putFloat(positions[i*3+1]).putFloat(positions[i*3+2])
                        .putInt(NativeEffects.rgba(colors[i]));
            }
            template.flip();
        } else template = null;
    }

    public static LocalColorMesh bake(BiConsumer<PoseStack.Pose, VertexConsumer> emit) {
        var builder = new Builder();
        emit.accept(new PoseStack().last(), builder);
        return new LocalColorMesh(builder);
    }

    public void submit(PoseStack.Pose pose, VertexConsumer out) {
        submit(pose, out, -1, 0);
    }

    public void tinted(PoseStack.Pose pose, VertexConsumer out, int color) {
        submit(pose, out, 0, color);
    }

    public void withPalette(PoseStack.Pose pose, VertexConsumer out, int[] palette) {
        if (NativeEffects.palette(pose.pose(), out, template, colors.length, palette)) return;
        for (int vertex = 0; vertex < colors.length; vertex++) {
            int offset = vertex * 3;
            int color = colors[vertex];
            out.addVertex(pose, positions[offset], positions[offset + 1], positions[offset + 2])
                    .setColor((color & 0xFF000000) | (palette[color & 0xFFFFFF] & 0xFFFFFF));
        }
    }

    void withOpacity(PoseStack.Pose pose, VertexConsumer out, int alpha) {
        submit(pose, out, 0xFFFFFF, OmniRenderGeometry.argb(0, alpha));
    }

    private void submit(PoseStack.Pose pose, VertexConsumer out, int mask, int tint) {
        if (NativeEffects.mesh(pose.pose(), out, template, colors.length, mask, tint)) return;
        for (int vertex = 0; vertex < colors.length; vertex++) {
            int offset = vertex * 3;
            out.addVertex(pose, positions[offset], positions[offset + 1], positions[offset + 2])
                    .setColor((colors[vertex] & mask) | tint);
        }
    }

    private static final class Builder implements VertexConsumer {
        private float[] positions = new float[384];
        private int[] colors = new int[128];
        private int count;
        private boolean awaitingColor;

        @Override public VertexConsumer addVertex(PoseStack.Pose identity, float posX, float posY, float posZ) {
            return addVertex(posX, posY, posZ);
        }

        @Override public VertexConsumer addVertex(float posX, float posY, float posZ) {
            if (awaitingColor) throw new IllegalStateException("Previous cached vertex has no color");
            if (count == colors.length) {
                positions = Arrays.copyOf(positions, positions.length * 2);
                colors = Arrays.copyOf(colors, colors.length * 2);
            }
            int offset = count * 3;
            positions[offset] = posX;
            positions[offset + 1] = posY;
            positions[offset + 2] = posZ;
            awaitingColor = true;
            return this;
        }

        @Override public VertexConsumer setColor(int color) {
            if (!awaitingColor) throw new IllegalStateException("Cached color has no position");
            colors[count++] = color;
            awaitingColor = false;
            return this;
        }

        @Override public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return setColor((alpha & 255) << 24 | (red & 255) << 16 | (green & 255) << 8 | blue & 255);
        }

        @Override public VertexConsumer setUv(float first, float second) { throw new UnsupportedOperationException(); }
        @Override public VertexConsumer setUv1(int first, int second) { throw new UnsupportedOperationException(); }
        @Override public VertexConsumer setUv2(int first, int second) { throw new UnsupportedOperationException(); }
        @Override public VertexConsumer setLineWidth(float width) { return this; }
        @Override public VertexConsumer setNormal(float normalX, float normalY, float normalZ) { throw new UnsupportedOperationException(); }
    }
}
