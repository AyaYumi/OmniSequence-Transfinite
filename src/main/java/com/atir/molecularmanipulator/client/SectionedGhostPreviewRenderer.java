package com.atir.molecularmanipulator.client;

import com.atir.molecularmanipulator.client.render.OmniShaders;
import com.atir.molecularmanipulator.client.render.SingularityEffectLayers;
import com.atir.molecularmanipulator.client.render.ctm.MatterConnectedModel;
import com.atir.molecularmanipulator.config.ModConfig;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Caches ghost block models in static 16x16x16 section VBOs.
 *
 * <p>The supplied block list is compared section by section. Unchanged sections retain their
 * GPU buffers, while changed and removed sections are rebuilt or closed on the render thread.</p>
 */
final class SectionedGhostPreviewRenderer implements AutoCloseable {
    private static final double BOUNDS_INFLATION = 0.003;
    private static final float MODEL_SCALE = 1.003F;
    private static final int MAX_SECTION_BUILDS_PER_FRAME = 2;
    private static final long BUILD_BUDGET_NANOS = 1_500_000L;
    private static int frameBuilds;
    private static long frameBuildNanos;
    static final Comparator<GhostBlock> BLOCK_ORDER =
            Comparator.comparingLong(block -> block.pos().asLong());

    private final int projectionAlpha;
    private final boolean repair;
    private final Map<SectionKey, SectionMesh> sections = new HashMap<>();
    private record PendingSection(AABB bounds, List<GhostBlock> blocks) {}
    private final Map<SectionKey, PendingSection> pendingSections = new LinkedHashMap<>();
    private final List<SectionMesh> visibleSections = new ArrayList<>();
    private Vec3 sortCamera = Vec3.ZERO;
    private final Comparator<SectionMesh> farToNear =
            (left, right) -> Double.compare(right.distanceToSqr(sortCamera), left.distanceToSqr(sortCamera));

    SectionedGhostPreviewRenderer(int projectionAlpha) {
        this(projectionAlpha, false);
    }

    SectionedGhostPreviewRenderer(int projectionAlpha, boolean repair) {
        this.projectionAlpha = projectionAlpha;
        this.repair = repair;
    }

    boolean isEmpty() {
        return sections.isEmpty() && pendingSections.isEmpty();
    }

    static void beginFrame() {
        frameBuilds = 0;
        frameBuildNanos = 0;
    }

    void update(List<GhostBlock> blocks) {
        RenderSystem.assertOnRenderThread();
        Map<SectionKey, List<GhostBlock>> nextSections = new LinkedHashMap<>();
        for (var block : blocks) {
            nextSections.computeIfAbsent(SectionKey.of(block.pos()), ignored -> new ArrayList<>())
                    .add(block);
        }
        nextSections.values().forEach(section -> section.sort(BLOCK_ORDER));
        updateSections(nextSections);
    }

    void updateSections(Map<SectionKey, List<GhostBlock>> nextSections) {
        RenderSystem.assertOnRenderThread();
        var existingIterator = sections.entrySet().iterator();
        while (existingIterator.hasNext()) {
            var existing = existingIterator.next();
            if (!nextSections.containsKey(existing.getKey())) {
                existing.getValue().close();
                existingIterator.remove();
            }
        }
        pendingSections.keySet().removeIf(key -> !nextSections.containsKey(key));

        nextSections.forEach(this::updateSection);
    }

    void updateSection(SectionKey key, List<GhostBlock> blocks) {
        RenderSystem.assertOnRenderThread();
        var existing = sections.get(key);
        if (existing != null && existing.blocks().equals(blocks)) return;
        if (existing != null) {
            sections.remove(key);
            existing.close();
        }
        if (blocks.isEmpty()) {
            pendingSections.remove(key);
            return;
        }
        var pending = pendingSections.get(key);
        if (pending != null && pending.blocks().equals(blocks)) return;
        var bounds = pending == null ? key.bounds() : pending.bounds();
        pendingSections.put(key, new PendingSection(bounds, List.copyOf(blocks)));
    }

    void render(RenderLevelStageEvent event) {
        RenderSystem.assertOnRenderThread();
        if (!pendingSections.isEmpty()) buildPendingSections(event);
        if (sections.isEmpty()) {
            return;
        }

        sortCamera = event.getCamera().getPosition();
        visibleSections.clear();
        for (var section : sections.values()) {
            if (event.getFrustum().isVisible(section.bounds())) {
                visibleSections.add(section);
            }
        }
        if (visibleSections.isEmpty()) {
            return;
        }
        visibleSections.sort(farToNear);

        renderMeshes(event, RenderType.translucent(), false);
        renderMeshes(event, RenderType.lines(), true);
    }

    private void buildPendingSections(RenderLevelStageEvent event) {
        var iterator = pendingSections.entrySet().iterator();
        while (iterator.hasNext() && frameBuilds < MAX_SECTION_BUILDS_PER_FRAME && frameBuildNanos < BUILD_BUDGET_NANOS) {
            var pending = iterator.next();
            if (!event.getFrustum().isVisible(pending.getValue().bounds())) continue;
            long start = System.nanoTime();
            var replacement = buildSection(pending.getKey(), pending.getValue().blocks());
            var existing = sections.put(pending.getKey(), replacement);
            iterator.remove();
            if (existing != null) {
                existing.close();
            }
            frameBuilds++;
            frameBuildNanos += System.nanoTime() - start;
        }
    }

    private void renderMeshes(RenderLevelStageEvent event, RenderType renderType, boolean conflicts) {
        boolean hasMesh = false;
        for (var section : visibleSections) {
            if (section.buffer(conflicts) != null) {
                hasMesh = true;
                break;
            }
        }
        if (!hasMesh) {
            return;
        }

        renderType.setupRenderState();
        try {
            var hologram = !conflicts && !SingularityEffectLayers.shadersActive()
                    && ModConfig.DYNAMIC_EFFECT_LEVEL.get() > 0
                    ? OmniShaders.hologramBlueprint() : null;
            var shader = hologram != null ? hologram : RenderSystem.getShader();
            if (shader == null) {
                return;
            }
            if (shader.CHUNK_OFFSET != null) {
                shader.CHUNK_OFFSET.set(0.0F, 0.0F, 0.0F);
            }
            var sectionOriginUniform = hologram != null ? hologram.getUniform("SectionOrigin") : null;
            var camera = event.getCamera().getPosition();
            for (var section : visibleSections) {
                var buffer = section.buffer(conflicts);
                if (buffer == null) {
                    continue;
                }
                if (sectionOriginUniform != null) {
                    sectionOriginUniform.set(
                            (float) section.originX(),
                            (float) section.originY(),
                            (float) section.originZ());
                }
                Matrix4f modelView = new Matrix4f(event.getModelViewMatrix())
                        .translate(
                                (float) (section.originX() - camera.x),
                                (float) (section.originY() - camera.y),
                                (float) (section.originZ() - camera.z));
                buffer.bind();
                buffer.drawWithShader(modelView, event.getProjectionMatrix(), shader);
            }
        } finally {
            VertexBuffer.unbind();
            renderType.clearRenderState();
        }
    }

    private SectionMesh buildSection(SectionKey key, List<GhostBlock> blocks) {
        RenderSystem.assertOnRenderThread();
        int originX = SectionPos.sectionToBlockCoord(key.x());
        int originY = SectionPos.sectionToBlockCoord(key.y());
        int originZ = SectionPos.sectionToBlockCoord(key.z());

        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (var block : blocks) {
            var pos = block.pos();
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
        }
        var blockBuffer = buildBlockBuffer(blocks, originX, originY, originZ);
        VertexBuffer conflictBuffer;
        try {
            conflictBuffer = buildConflictBuffer(blocks, originX, originY, originZ);
        } catch (RuntimeException | Error exception) {
            if (blockBuffer != null) {
                blockBuffer.close();
            }
            throw exception;
        }
        var bounds = new AABB(
                minX, minY, minZ,
                maxX + 1.0, maxY + 1.0, maxZ + 1.0).inflate(BOUNDS_INFLATION);
        return new SectionMesh(
                blocks, bounds,
                (minX + maxX + 1.0) * 0.5,
                (minY + maxY + 1.0) * 0.5,
                (minZ + maxZ + 1.0) * 0.5,
                originX, originY, originZ, blockBuffer, conflictBuffer);
    }

    private VertexBuffer buildBlockBuffer(
            List<GhostBlock> blocks, int originX, int originY, int originZ) {
        var renderType = RenderType.translucent();
        var builder = Tesselator.getInstance().begin(renderType.mode(), renderType.format());
        var dispatcher = Minecraft.getInstance().getBlockRenderer();
        var models = new IdentityHashMap<BlockState, BakedModel>();
        var poseStack = new PoseStack();
        for (var block : blocks) {
            if (repair && block.conflict()) continue;
            var pos = block.pos();
            poseStack.pushPose();
            poseStack.translate(
                    pos.getX() - originX + 0.5,
                    pos.getY() - originY + 0.5,
                    pos.getZ() - originZ + 0.5);
            poseStack.scale(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE);
            poseStack.translate(-0.5, -0.5, -0.5);
            var model = models.computeIfAbsent(block.expectedState(), dispatcher::getBlockModel);
            dispatcher.getModelRenderer().renderModel(
                    poseStack.last(), builder, block.expectedState(), model,
                    1.0F, 1.0F, 1.0F, LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, MatterConnectedModel.modelData(block.connectedMasks()), null);
            poseStack.popPose();
        }
        var mesh = builder.build();
        if (mesh == null) return null;
        try {
            var format = mesh.drawState().format();
            int colorOffset = format.getOffset(VertexFormatElement.COLOR);
            if (colorOffset >= 0) {
                var vertices = mesh.vertexBuffer();
                int stride = format.getVertexSize();
                for (int offset = vertices.position() + colorOffset + 3; offset < vertices.limit(); offset += stride) {
                    if (repair) {
                        vertices.put(offset - 3, (byte) 128);
                        vertices.put(offset - 2, (byte) 215);
                        vertices.put(offset - 1, (byte) 255);
                    }
                    if (Byte.toUnsignedInt(vertices.get(offset)) > projectionAlpha) vertices.put(offset, (byte) projectionAlpha);
                }
            }
        } catch (RuntimeException | Error failure) {
            mesh.close();
            throw failure;
        }
        return upload(mesh);
    }

    private static VertexBuffer buildConflictBuffer(
            List<GhostBlock> blocks, int originX, int originY, int originZ) {
        boolean hasConflicts = false;
        for (var block : blocks) {
            if (block.conflict()) {
                hasConflicts = true;
                break;
            }
        }
        if (!hasConflicts) {
            return null;
        }

        var renderType = RenderType.lines();
        var builder = Tesselator.getInstance().begin(renderType.mode(), renderType.format());
        var poseStack = new PoseStack();
        for (var block : blocks) {
            if (!block.conflict()) {
                continue;
            }
            var pos = block.pos();
            double x = pos.getX() - originX;
            double y = pos.getY() - originY;
            double z = pos.getZ() - originZ;
            LevelRenderer.renderLineBox(
                    poseStack, builder,
                    new AABB(x, y, z, x + 1.0, y + 1.0, z + 1.0)
                            .inflate(BOUNDS_INFLATION),
                    1.0F, 0.12F, 0.12F, 0.9F);
        }
        return upload(builder.build());
    }

    private static VertexBuffer upload(com.mojang.blaze3d.vertex.MeshData meshData) {
        if (meshData == null) {
            return null;
        }
        VertexBuffer buffer;
        try {
            buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        } catch (RuntimeException | Error exception) {
            meshData.close();
            throw exception;
        }
        try {
            try {
                buffer.bind();
            } catch (RuntimeException | Error exception) {
                meshData.close();
                throw exception;
            }
            buffer.upload(meshData);
            return buffer;
        } catch (RuntimeException | Error exception) {
            buffer.close();
            throw exception;
        } finally {
            VertexBuffer.unbind();
        }
    }

    @Override
    public void close() {
        if (!RenderSystem.isOnRenderThread()) {
            RenderSystem.recordRenderCall(this::close);
            return;
        }
        for (var section : sections.values()) {
            section.close();
        }
        sections.clear();
        pendingSections.clear();
        visibleSections.clear();
    }

    record GhostBlock(BlockPos pos, BlockState expectedState, boolean conflict, long connectedMasks) {
        GhostBlock(BlockPos pos, BlockState expectedState, boolean conflict) {
            this(pos, expectedState, conflict, 0L);
        }

        GhostBlock {
            pos = pos.immutable();
        }
    }

    record SectionKey(int x, int y, int z) {
        AABB bounds() {
            return new AABB(x * 16, y * 16, z * 16, x * 16 + 16, y * 16 + 16, z * 16 + 16).inflate(BOUNDS_INFLATION);
        }

        static SectionKey of(BlockPos pos) {
            return new SectionKey(
                    SectionPos.blockToSectionCoord(pos.getX()),
                    SectionPos.blockToSectionCoord(pos.getY()),
                    SectionPos.blockToSectionCoord(pos.getZ()));
        }
    }

    private record SectionMesh(
            List<GhostBlock> blocks,
            AABB bounds,
            double centerX,
            double centerY,
            double centerZ,
            int originX,
            int originY,
            int originZ,
            VertexBuffer blockBuffer,
            VertexBuffer conflictBuffer) implements AutoCloseable {
        double distanceToSqr(Vec3 point) {
            double x = centerX - point.x;
            double y = centerY - point.y;
            double z = centerZ - point.z;
            return x * x + y * y + z * z;
        }

        VertexBuffer buffer(boolean conflicts) {
            return conflicts ? conflictBuffer : blockBuffer;
        }

        @Override
        public void close() {
            RenderSystem.assertOnRenderThread();
            if (blockBuffer != null) {
                blockBuffer.close();
            }
            if (conflictBuffer != null) {
                conflictBuffer.close();
            }
        }
    }
}
