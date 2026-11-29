package com.atir.molecularmanipulator.client;

import appeng.api.client.AEKeyRendering;
import appeng.api.stacks.GenericStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Draws an AE resource without turning it into a fake Minecraft item. */
public final class AEStackIcon {
    private AEStackIcon() {}

    public static void draw(GuiGraphics graphics, GenericStack stack, int x, int y) {
        AEKeyRendering.drawInGui(Minecraft.getInstance(), graphics, x, y, stack.what());
        drawAmount(graphics, stack.amount(), x, y);
    }

    public static void drawAmount(GuiGraphics graphics, long amount, int x, int y) {
        if (amount <= 1) return;
        var font = Minecraft.getInstance().font;
        var count = DisplayNumbers.compact(amount);
        int width = font.width(count);
        float scale = Math.min(1.0F, 16.0F / Math.max(1, width));
        graphics.pose().pushPose();
        graphics.pose().translate(x + 16, y + 15, 200);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, count, -width, -8, 0xFFFFFF, true);
        graphics.pose().popPose();
    }
}
