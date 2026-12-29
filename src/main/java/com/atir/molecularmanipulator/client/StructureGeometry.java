package com.atir.molecularmanipulator.client;

import com.atir.molecularmanipulator.client.render.ctm.MatterConnectedModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;

/** Shared block geometry for free-standing models outside the chunk renderer. */
public final class StructureGeometry {
    private static final Direction[] SIDES = Direction.values();

    private StructureGeometry() {}

    public static List<BakedQuad> quads(BlockState state, long masks) {
        var result = new ArrayList<BakedQuad>();
        var model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
        List<BlockStateModelPart> parts;
        if (model instanceof MatterConnectedModel connected) {
            parts = connected.collectParts(state, masks);
        } else {
            parts = new ArrayList<>();
            model.collectParts(BlockAndTintGetter.EMPTY, BlockPos.ZERO, state, RandomSource.create(42), parts);
        }
        for (var part : parts) {
            for (var side : SIDES) result.addAll(part.getQuads(side));
            result.addAll(part.getQuads(null));
        }
        return List.copyOf(result);
    }

    public static QuadInstance lighting(int light) {
        var instance = new QuadInstance();
        instance.setLightCoords(light);
        instance.setOverlayCoords(OverlayTexture.NO_OVERLAY);
        instance.setColor(-1);
        return instance;
    }

    public static void lineBox(PoseStack pose, VertexConsumer out, AABB bounds,
            float r, float g, float b, float alpha) {
        ShapeRenderer.renderShape(pose, out, Shapes.create(bounds), 0, 0, 0, ARGB.colorFromFloat(alpha, r, g, b), 2f);
    }
}
