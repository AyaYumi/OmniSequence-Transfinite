package com.atir.molecularmanipulator.client.gui.theme;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** One transparent material sampled in layout space, never stretched to a panel's aspect ratio. */
final class OsqReflectionLayer {
    private static final int FIELD_WIDTH = 512, FIELD_HEIGHT = 640;
    private static final float LIGHT_STRENGTH = 1.25F;

    private OsqReflectionLayer() {}

    static void draw(GuiGraphicsExtractor graphics, Identifier sprite, int x, int y, int width, int height,
            int layoutX, int layoutY, float opacity) {
        int alpha = Math.clamp(Math.round(opacity * LIGHT_STRENGTH * 255), 0, 255);
        OsqSpriteRenderer.drawReflection(graphics, sprite, FIELD_WIDTH, FIELD_HEIGHT,
                layoutX, layoutY, x, y, width, height, (alpha << 24) | 0xFFFFFF);
    }
}
