package com.atir.molecularmanipulator.building;

import com.atir.molecularmanipulator.network.BuildingPayloads;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;

/** Lightweight server-side emitter for Star-Signal Matrix construction effects. */
public final class ConstructionEffectEmitter {
    private static final int MAX_FLASH_SAMPLES = 16;

    public record Bounds(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {}

    private ConstructionEffectEmitter() {}

    public static UUID siteId(Level level, BlockPos controller) {
        long high = controller.asLong();
        long low = level.dimension().identifier().toString().hashCode();
        return new UUID(high, low ^ 0x535441524D415452L);
    }

    public static Bounds boundsForLayout(BlockPos origin, Rotation rotation, List<BuildingArchiveStore.Entry> layout) {
        int minX = origin.getX(), minY = origin.getY(), minZ = origin.getZ();
        int maxX = minX, maxY = minY, maxZ = minZ;
        boolean found = false;
        for (var entry : layout) {
            if (entry.state().isAir()) continue;
            var pos = origin.offset(entry.offset().rotate(rotation));
            if (!found) {
                minX = maxX = pos.getX();
                minY = maxY = pos.getY();
                minZ = maxZ = pos.getZ();
                found = true;
            } else {
                minX = Math.min(minX, pos.getX());
                minY = Math.min(minY, pos.getY());
                minZ = Math.min(minZ, pos.getZ());
                maxX = Math.max(maxX, pos.getX());
                maxY = Math.max(maxY, pos.getY());
                maxZ = Math.max(maxZ, pos.getZ());
            }
        }
        return new Bounds(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public static Bounds boundsForPositions(BlockPos fallback, Iterable<BlockPos> positions) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (var pos : positions) {
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
        }
        if (minX == Integer.MAX_VALUE) {
            return new Bounds(fallback.getX(), fallback.getY(), fallback.getZ(),
                    fallback.getX(), fallback.getY(), fallback.getZ());
        }
        return new Bounds(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public static void emit(ServerLevel level, UUID id, BlockPos controller, Bounds bounds,
            byte stage, float progress, List<BlockPos> placedThisTick) {
        if (level == null || bounds == null) return;
        List<BlockPos> sampled = sampleFlashes(placedThisTick);
        float clamped = Math.max(0.0F, Math.min(1.0F, progress));
        BuildingPayloads.broadcastConstructionEffect(level, new BuildingPayloads.ConstructionEffect(
                id, level.dimension().identifier(), controller.immutable(),
                bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX(), bounds.maxY(), bounds.maxZ(),
                stage, clamped, sampled));
    }

    public static void cancel(ServerLevel level, UUID id, BlockPos controller) {
        if (level == null) return;
        BuildingPayloads.broadcastConstructionEffect(level, new BuildingPayloads.ConstructionEffect(
                id, level.dimension().identifier(), controller.immutable(),
                controller.getX(), controller.getY(), controller.getZ(),
                controller.getX(), controller.getY(), controller.getZ(),
                BuildingPayloads.EFFECT_CANCEL, 0.0F, List.of()));
    }

    private static List<BlockPos> sampleFlashes(List<BlockPos> placed) {
        if (placed == null || placed.isEmpty()) return List.of();
        if (placed.size() <= MAX_FLASH_SAMPLES) return List.copyOf(placed);
        var result = new ArrayList<BlockPos>(MAX_FLASH_SAMPLES);
        for (int i = 0; i < MAX_FLASH_SAMPLES; i++) {
            int index = (int) ((long) i * placed.size() / MAX_FLASH_SAMPLES);
            result.add(placed.get(index));
        }
        return List.copyOf(result);
    }
}
