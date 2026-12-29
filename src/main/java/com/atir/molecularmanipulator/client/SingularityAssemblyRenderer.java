package com.atir.molecularmanipulator.client;

import com.atir.molecularmanipulator.blockentity.*;
import com.atir.molecularmanipulator.entity.SingularityAssemblyEntity;
import com.atir.molecularmanipulator.client.render.ctm.MatterConnectedModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Connected geometry is shared by every moving assembly of the same version and group. */
public final class SingularityAssemblyRenderer
        extends EntityRenderer<SingularityAssemblyEntity, SingularityAssemblyRenderer.State> {
    private static final Map<Integer, List<Mesh>> MESHES = new HashMap<>();
    private static int generation = -1;
    private record Part(BlockPos position, List<BakedQuad> quads) {}
    private record Mesh(RenderType type, List<Part> parts) {}

    public static final class State extends EntityRenderState {
        private int meshKey = -1;
        private double lift;
        private float rotation;
    }

    public SingularityAssemblyRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(SingularityAssemblyEntity body, State state, float partialTick) {
        super.extractRenderState(body, state, partialTick);
        state.meshKey = -1;
        if (!body.configured()) return;
        state.meshKey = body.structureVersion() * SingularityMotionGeometry.GROUP_COUNT + body.groupId();
        var transform = body.pose(partialTick);
        state.lift = transform.lift();
        state.rotation = (float) -(SingularityMotionGeometry.facingAngle(body.facing()) + transform.angle());
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.meshKey < 0) return;
        int current = MatterConnectedModel.generation();
        if (generation != current) { clear(); generation = current; }
        var meshes = MESHES.computeIfAbsent(state.meshKey, SingularityAssemblyRenderer::build);
        pose.pushPose();
        pose.translate(0, state.lift, 0);
        pose.mulPose(Axis.YP.rotationDegrees(state.rotation));
        pose.translate(-.5, 0, -.5);
        for (var mesh : meshes) {
            collector.submitCustomGeometry(pose, mesh.type, (base, buffer) -> {
                var instance = StructureGeometry.lighting(LightCoordsUtil.pack(0, 15));
                var local = base.copy();
                for (var part : mesh.parts) {
                    local.set(base);
                    local.translate(part.position.getX(), part.position.getY(), part.position.getZ());
                    for (var quad : part.quads) buffer.putBakedQuad(local, quad, instance);
                }
            });
        }
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }

    private static List<Mesh> build(int key) {
        int group = key % SingularityMotionGeometry.GROUP_COUNT, version = key / SingularityMotionGeometry.GROUP_COUNT;
        var states = new HashMap<BlockPos, BlockState>();
        var parts = SingularityMotionGeometry.group(group, version).parts();
        for (var part : parts) states.put(part.pos(), SingularityStructure.state(part, Direction.NORTH));
        var solid = new ArrayList<Part>();
        var glass = new ArrayList<Part>();
        for (var part : parts) {
            var pos = part.pos();
            var state = states.get(pos);
            long masks = MatterConnectedModel.connectionMasks(p -> states.getOrDefault(p, Blocks.AIR.defaultBlockState()), pos, state);
            var target = part.type() == SingularityStructure.Type.GLASS ? glass : solid;
            target.add(new Part(pos, StructureGeometry.quads(state, masks)));
        }
        return List.of(new Mesh(Sheets.cutoutBlockSheet(), solid), new Mesh(Sheets.translucentBlockSheet(), glass));
    }

    static void clear() { MESHES.clear(); generation = -1; }
}
