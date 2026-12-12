package com.atir.molecularmanipulator.client;

import com.atir.molecularmanipulator.client.render.ctm.MatterConnectedModel;
import com.atir.molecularmanipulator.client.SectionedGhostPreviewRenderer.GhostBlock;
import com.atir.molecularmanipulator.client.SectionedGhostPreviewRenderer.SectionKey;
import com.atir.molecularmanipulator.network.BuildingPayloads;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Client-only geometry, never block entities or archived inventories. Updated at tick rate, not frame rate. */
final class StarChartProjection {
    private static final int SWEEP_BUDGET = 1024;
    private final Map<SectionKey, List<GhostBlock>> remaining = new LinkedHashMap<>();
    private final ArrayDeque<SectionKey> sweep = new ArrayDeque<>();
    private final LinkedHashSet<SectionKey> priority = new LinkedHashSet<>();
    private final Map<SectionKey, List<GhostBlock>> changed = new LinkedHashMap<>();
    private List<GhostBlock> visible;
    private AABB bounds;
    private final Connections connections;

    @FunctionalInterface interface Connections {
        long masks(Function<BlockPos, BlockState> states, BlockPos position, BlockState state);
    }
    StarChartProjection() { this(MatterConnectedModel::connectionMasks); }
    StarChartProjection(Connections connections) { this.connections = connections; }

    void replace(List<BuildingPayloads.Placement> placements) {
        clear();
        if (placements.isEmpty()) return;
        var planned = new HashMap<BlockPos, BlockState>();
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (var placement : placements) {
            var pos = placement.position();
            planned.put(pos, Block.stateById(placement.state()));
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
        }
        bounds = new AABB(minX, minY, minZ, maxX + 1D, maxY + 1D, maxZ + 1D);
        Function<BlockPos, BlockState> lookup = pos -> planned.getOrDefault(pos, Blocks.AIR.defaultBlockState());
        for (var placement : placements) {
            var state = planned.get(placement.position());
            if (state.isAir() && !placement.conflict()) continue;
            var pos = placement.position();
            remaining.computeIfAbsent(SectionKey.of(pos), ignored -> new ArrayList<>())
                    .add(new GhostBlock(pos, state, placement.conflict(), connections.masks(lookup, pos, state)));
        }
        remaining.values().forEach(blocks -> blocks.sort(SectionedGhostPreviewRenderer.BLOCK_ORDER));
        sweep.addAll(remaining.keySet());
    }

    void prioritize(List<BlockPos> placements) {
        for (var pos : placements) {
            var key = SectionKey.of(pos);
            if (remaining.containsKey(key)) priority.add(key);
        }
    }

    /** Keep formed/powered property changes from bringing completed ghosts back. Unloaded chunks are not complete. */
    boolean advance(BiPredicate<BlockPos, BlockState> built) {
        changed.clear();
        int budget = SWEEP_BUDGET;
        for (int count = sweep.size(); count > 0 && budget > 0; count--) {
            var key = sweep.removeFirst();
            priority.remove(key);
            budget -= checkSection(key, built);
            if (remaining.containsKey(key)) sweep.addLast(key);
        }
        budget = SWEEP_BUDGET;
        while (!priority.isEmpty() && budget > 0) budget -= checkSection(priority.removeFirst(), built);
        if (!changed.isEmpty()) visible = null;
        return !changed.isEmpty();
    }

    private int checkSection(SectionKey key, BiPredicate<BlockPos, BlockState> built) {
        var blocks = remaining.get(key);
        if (blocks == null) return 0;
        int size = blocks.size();
        if (blocks.removeIf(block -> built.test(block.pos(), block.expectedState()))) {
            if (blocks.isEmpty()) remaining.remove(key);
            changed.put(key, blocks);
        }
        return size;
    }

    void updateAll(SectionedGhostPreviewRenderer cache) {
        cache.updateSections(remaining);
    }

    void updateChanged(SectionedGhostPreviewRenderer cache) {
        changed.forEach(cache::updateSection);
    }

    List<GhostBlock> blocks() {
        if (visible == null) visible = remaining.values().stream().flatMap(List::stream).toList();
        return visible;
    }

    AABB bounds() { return bounds; }
    void clear() {
        remaining.clear();
        changed.clear();
        sweep.clear();
        priority.clear();
        visible = null;
        bounds = null;
    }
}
