package com.atir.molecularmanipulator.client.render;

import com.atir.molecularmanipulator.MolecularManipulator;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;

@EventBusSubscriber(modid = MolecularManipulator.MOD_ID, value = Dist.CLIENT)
public final class CachedBlockOutlineRenderer {
    private static VoxelShape cachedShape;
    private static Edge[] cachedEdges = new Edge[0];

    private CachedBlockOutlineRenderer() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void render(ExtractBlockOutlineRenderStateEvent event) {
        var level = event.getLevel();
        var pos = event.getBlockPos();
        var state = event.getBlockState();
        if (!BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals(MolecularManipulator.MOD_ID)
                || state.isAir() || !level.getWorldBorder().isWithinBounds(pos)) return;

        var shape = state.getShape(level, pos, event.getCollisionContext());
        if (shape != cachedShape) {
            cachedEdges = buildEdges(shape);
            cachedShape = shape;
        }

        var edges = cachedEdges;
        event.addCustomRenderer((outline, buffers, poses, translucent, scene) -> {
            if (outline.isTranslucent() != translucent) return true;
            var camera = scene.cameraRenderState.pos;
            var consumer = buffers.getBuffer(net.minecraft.client.renderer.rendertype.RenderTypes.lines());
            for (var edge : edges) edge.render(poses.last(), consumer, pos.getX() - camera.x,
                    pos.getY() - camera.y, pos.getZ() - camera.z);
            return true;
        });
    }

    private static Edge[] buildEdges(VoxelShape shape) {
        var edges = new ArrayList<Edge>();
        shape.forAllEdges((startX, startY, startZ, endX, endY, endZ) -> {
            float normalX = (float) (endX - startX);
            float normalY = (float) (endY - startY);
            float normalZ = (float) (endZ - startZ);
            float length = Mth.sqrt(normalX * normalX + normalY * normalY + normalZ * normalZ);
            edges.add(new Edge(startX, startY, startZ, endX, endY, endZ,
                    normalX / length, normalY / length, normalZ / length));
        });
        return edges.toArray(Edge[]::new);
    }

    private record Edge(double startX, double startY, double startZ,
            double endX, double endY, double endZ, float normalX, float normalY, float normalZ) {
        private void render(PoseStack.Pose pose, VertexConsumer consumer,
                double offsetX, double offsetY, double offsetZ) {
            consumer.addVertex(pose, (float) (startX + offsetX), (float) (startY + offsetY), (float) (startZ + offsetZ))
                    .setColor(0F, 0F, 0F, .4F).setNormal(pose, normalX, normalY, normalZ).setLineWidth(2F);
            consumer.addVertex(pose, (float) (endX + offsetX), (float) (endY + offsetY), (float) (endZ + offsetZ))
                    .setColor(0F, 0F, 0F, .4F).setNormal(pose, normalX, normalY, normalZ).setLineWidth(2F);
        }
    }
}
