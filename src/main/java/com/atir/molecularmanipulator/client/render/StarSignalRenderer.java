package com.atir.molecularmanipulator.client.render;

import appeng.client.api.AEKeyRenderer;
import com.atir.molecularmanipulator.MolecularManipulator;
import com.atir.molecularmanipulator.ae2.StarSignalKey;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;

/** Draws the transparent star-core icon with signal pulses sampled from a 64-frame strip. */
public final class StarSignalRenderer implements AEKeyRenderer<StarSignalKey, StarSignalRenderer.State> {
    public static final class State {}
    private static final Identifier TEXTURE =
            MolecularManipulator.id("textures/gui/key/star_signal_flow.png");

    @Override
    public void drawInGui(Minecraft minecraft, GuiGraphicsExtractor graphics, int x, int y,
                          StarSignalKey key) {
        double ticks = minecraft.level != null
                ? minecraft.level.getGameTime() + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true)
                : Util.getMillis() / 50.0;
        int frame = StarSignalAnimation.frameAt(ticks);
        graphics.blit(RenderPipelines.GUI_TEXTURED,
                TEXTURE,
                x,
                y,
                0.0F,
                frame * (float) StarSignalAnimation.FRAME_SIZE,
                StarSignalAnimation.FRAME_SIZE,
                StarSignalAnimation.FRAME_SIZE,
                StarSignalAnimation.FRAME_SIZE,
                StarSignalAnimation.TEXTURE_HEIGHT
        );
    }

    @Override public Class<State> stateClass() { return State.class; }
    @Override public State createState() { return new State(); }
    @Override public void extract(State state, StarSignalKey key, Level level, int seed) {}
    @Override public void submit(PoseStack poses, State state, SubmitNodeCollector nodes, int light) {}
    @Override public List<Component> getTooltip(StarSignalKey key) { return List.of(key.getDisplayName()); }
}
