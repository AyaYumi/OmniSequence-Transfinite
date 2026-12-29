package com.atir.molecularmanipulator.client;

import net.minecraft.client.input.InputWithModifiers;
import com.atir.molecularmanipulator.blockentity.MachineEffectSettings;
import com.atir.molecularmanipulator.config.ModConfig;
import com.atir.molecularmanipulator.client.gui.theme.OsqLayout;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** OSQ action button: three explicit tiers; Shift-activation clears the machine override. */
public final class MachineEffectButton extends OsqUi.SkinButton {
    private static final String PREFIX = "gui.molecularmanipulator.effects.";
    private final IntSupplier override;
    private final IntConsumer request;
    private int displayedOverride = Integer.MIN_VALUE;
    private int displayedLevel = Integer.MIN_VALUE;

    MachineEffectButton(OsqUi ui, OsqLayout.Entry box, int left, int top,
            IntSupplier override, IntConsumer request) {
        ui.super(box, left, top, null, () -> {});
        this.override = override;
        this.request = request;
        refresh();
    }

    @Override
    public void onPress(InputWithModifiers input) {
        request.accept(net.minecraft.client.Minecraft.getInstance().hasShiftDown() ? MachineEffectSettings.INHERIT
                : MachineEffectSettings.nextLevel(override.getAsInt(), ModConfig.DYNAMIC_EFFECT_LEVEL.get()));
    }

    /** Reads the authoritative menu field; a rejected request never produces a false local state. */
    public void refresh() {
        int currentOverride = override.getAsInt();
        int currentLevel = MachineEffectSettings.resolve(currentOverride, ModConfig.DYNAMIC_EFFECT_LEVEL.get());
        if (currentOverride == displayedOverride && currentLevel == displayedLevel) return;
        displayedOverride = currentOverride;
        displayedLevel = currentLevel;
        var level = Component.translatable(PREFIX + "level." + currentLevel);
        setMessage(Component.translatable(PREFIX + "button", level));
        var source = Component.translatable(PREFIX + (currentOverride == MachineEffectSettings.INHERIT
                ? "inherited" : "overridden"));
        setTooltip(Tooltip.create(source.copy().append("\n").append(Component.translatable(PREFIX + "tooltip"))));
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        refresh();
        super.extractContents(graphics, mouseX, mouseY, partialTick);
    }
}
