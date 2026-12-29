package com.atir.molecularmanipulator.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Multi-pass machines share the level's buffer source, flushed after opaque features. */
public interface EffectBlockRenderer<T extends BlockEntity> extends BlockEntityRenderer<T, EffectBlockRenderer.State<T>> {
    final class State<T extends BlockEntity> extends BlockEntityRenderState {
        private T machine;
        private float partialTick;
    }

    @Override default State<T> createRenderState() { return new State<>(); }

    @Override default void extractRenderState(T machine, State<T> state, float partialTick, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay overlay) {
        BlockEntityRenderState.extractBase(machine, state, overlay);
        state.machine = machine;
        state.partialTick = partialTick;
    }

    @Override default void submit(State<T> state, PoseStack poses, SubmitNodeCollector nodes, CameraRenderState camera) {
        if (!state.machine.isRemoved()) {
            render(state.machine, state.partialTick, poses, Minecraft.getInstance().renderBuffers().bufferSource(),
                    state.lightCoords, OverlayTexture.NO_OVERLAY);
        }
    }

    void render(T machine, float partialTick, PoseStack poses, MultiBufferSource buffers, int light, int overlay);
}
