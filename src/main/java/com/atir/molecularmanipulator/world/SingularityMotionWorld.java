package com.atir.molecularmanipulator.world;

import com.atir.molecularmanipulator.MolecularManipulator;
import com.atir.molecularmanipulator.blockentity.SingularityStructure;
import com.atir.molecularmanipulator.entity.SingularityAssemblyEntity;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.*;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import java.util.*;

/** Index large bodies independently of vanilla's small-entity section search radius. */
@EventBusSubscriber(modid = MolecularManipulator.MOD_ID)
public final class SingularityMotionWorld {
    private static final Map<Level, BodyIndex> BODIES = Collections.synchronizedMap(new WeakHashMap<>());
    private static final class BodyIndex {
        final Set<SingularityAssemblyEntity> all = new HashSet<>();
        final Long2ObjectOpenHashMap<List<SingularityAssemblyEntity>> regions = new Long2ObjectOpenHashMap<>();
        boolean dirty;
        void invalidate() {
            regions.clear();
            dirty = true;
        }
        // Includes the rotated bounding box of the whole blueprint plus rider tolerances.
        private static final double REACH = Math.ceil(SingularityStructure.WIDTH * Math.sqrt(.5)) + 1;
        private static int region(double coordinate) { return (int) Math.floor(coordinate / 128); }

        void rebuild() {
            dirty = false;
            for (var body : all) {
                if (!body.configured()) continue;
                var origin = body.origin();
                for (int x = region(origin.x - REACH); x <= region(origin.x + REACH); x++) {
                    for (int z = region(origin.z - REACH); z <= region(origin.z + REACH); z++) {
                        regions.computeIfAbsent(ChunkPos.asLong(x, z), ignored -> new ArrayList<>()).add(body);
                    }
                }
            }
        }

        Collection<SingularityAssemblyEntity> nearby(AABB box) {
            int x = region(box.minX), z = region(box.minZ);
            if (x != region(box.maxX) || z != region(box.maxZ)) return all;
            if (dirty) rebuild();
            return regions.getOrDefault(ChunkPos.asLong(x, z), List.of());
        }
    }
    private static final ThreadLocal<SingularityAssemblyEntity> CARRIAGE = new ThreadLocal<>();
    private SingularityMotionWorld() {}
    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof SingularityAssemblyEntity body) {
            var index = BODIES.computeIfAbsent(event.getLevel(), ignored -> new BodyIndex());
            index.all.add(body);
            index.invalidate();
        }
    }
    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof SingularityAssemblyEntity body) {
            var index = BODIES.get(event.getLevel());
            if (index != null && index.all.remove(body)) index.invalidate();
        }
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) { if (event.getLevel() instanceof Level level) BODIES.remove(level); }
    public static Collection<SingularityAssemblyEntity> bodies(Level level) {
        var index = BODIES.get(level);
        return index == null ? Set.of() : index.all;
    }
    public static void originChanged(Level level) {
        var index = BODIES.get(level);
        if (index != null) index.invalidate();
    }
    private static Collection<SingularityAssemblyEntity> nearby(Level level, AABB bounds) {
        var index = BODIES.get(level);
        if (index == null || index.all.isEmpty()) return Set.of();
        return level.isClientSide() ? index.all : index.nearby(bounds);
    }
    public static List<VoxelShape> collisions(Level level, Entity entity, AABB bounds, List<VoxelShape> original) {
        if (entity instanceof SingularityAssemblyEntity) return original;
        List<VoxelShape> result = null;
        for (var body : nearby(level, bounds)) {
            if (body.isRemoved() || !body.configured() || body == CARRIAGE.get() || !body.getBoundingBox().inflate(.2).intersects(bounds)) continue;
            for (var box : body.collisionBoxes(bounds, 0)) {
                if (result == null) result = new ArrayList<>(original);
                result.add(Shapes.create(box));
            }
        }
        return result == null ? original : result;
    }
    public static boolean supported(Entity entity) {
        for (var body : nearby(entity.level(), entity.getBoundingBox())) if (!body.isRemoved() && body.configured() && body.supports(entity, 0)) return true;
        return false;
    }
    @SubscribeEvent public static void carry(EntityTickEvent.Pre event) {
        var rider = event.getEntity();
        if (rider instanceof SingularityAssemblyEntity || rider.isPassenger() || rider.noPhysics || rider.getDeltaMovement().y > .1) return;
        // The local player's ordinary movement packet transports its predicted carriage.
        // Applying the same displacement again on ServerPlayer would double it.
        if (rider instanceof net.minecraft.server.level.ServerPlayer && !(rider instanceof net.neoforged.neoforge.common.util.FakePlayer)) return;
        if (rider.level().isClientSide() && !rider.isControlledByLocalInstance()) return;
        for (var body : nearby(rider.level(), rider.getBoundingBox())) {
            if (body.isRemoved() || !body.configured() || !body.getBoundingBox().inflate(.3).intersects(rider.getBoundingBox()) || !body.supports(rider, -1)) continue;
            var delta = body.carriage(rider);
            if (delta.lengthSqr() > 1 || delta.lengthSqr() < 1e-14) return;
            CARRIAGE.set(body);
            try { rider.move(MoverType.SELF, delta); rider.setOnGround(true); rider.fallDistance = 0; }
            finally { CARRIAGE.remove(); }
            return;
        }
    }
}
