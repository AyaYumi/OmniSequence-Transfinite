package com.atir.molecularmanipulator.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;

/** A sink for machine geometry emitted exclusively as POSITION_COLOR quads. */
interface ColorVertexConsumer extends VertexConsumer {
    @Override default VertexConsumer uv(float u, float v) { throw new UnsupportedOperationException(); }
    @Override default VertexConsumer uv2(int u, int v) { throw new UnsupportedOperationException(); }
    @Override default VertexConsumer overlayCoords(int u, int v) { throw new UnsupportedOperationException(); }
    @Override default VertexConsumer normal(float x, float y, float z) { throw new UnsupportedOperationException(); }
    @Override default void defaultColor(int r, int g, int b, int a) { throw new UnsupportedOperationException(); }
    @Override default void unsetDefaultColor() { throw new UnsupportedOperationException(); }
}
