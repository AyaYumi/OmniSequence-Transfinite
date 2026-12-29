package com.atir.molecularmanipulator.client;

import appeng.client.gui.widgets.AE2Button;
import net.minecraft.network.chat.Component;

/** AE2's native text clip now follows the current GUI pose. */
class ResponsiveAE2Button extends AE2Button {
    ResponsiveAE2Button(int x, int y, int width, int height, Component label, OnPress onPress) {
        super(x, y, width, height, label, onPress);
    }
}
