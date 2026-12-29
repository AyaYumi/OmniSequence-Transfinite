package com.atir.molecularmanipulator.entity;

import com.atir.molecularmanipulator.blockentity.*;
import com.atir.molecularmanipulator.world.SingularityMotionWorld;
import net.minecraft.core.*;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import java.util.*;

/** A kinematic body. Its controller owns the blocks; this regenerable entity owns collision and rendering. */
public final class SingularityAssemblyEntity extends Entity {
    private static final EntityDataAccessor<BlockPos> CONTROLLER = SynchedEntityData.defineId(SingularityAssemblyEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Direction> FACING = SynchedEntityData.defineId(SingularityAssemblyEntity.class, EntityDataSerializers.DIRECTION);
    private static final EntityDataAccessor<Integer> GROUP = SynchedEntityData.defineId(SingularityAssemblyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> TOKEN_HIGH = SynchedEntityData.defineId(SingularityAssemblyEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> TOKEN_LOW = SynchedEntityData.defineId(SingularityAssemblyEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(SingularityAssemblyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> PHASE = SynchedEntityData.defineId(SingularityAssemblyEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> EPOCH = SynchedEntityData.defineId(SingularityAssemblyEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> LAYOUT = SynchedEntityData.defineId(SingularityAssemblyEntity.class, EntityDataSerializers.INT);
    private final Map<BlockPos, List<AABB>> collisionCache = new HashMap<>();
    private long cachedTick = Long.MIN_VALUE;
    public SingularityAssemblyEntity(EntityType<? extends SingularityAssemblyEntity> type, Level level) {
        super(type, level); noPhysics = true; setNoGravity(true);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(CONTROLLER, BlockPos.ZERO);
        builder.define(FACING, Direction.NORTH);
        builder.define(GROUP, 0);
        builder.define(TOKEN_HIGH, 0L);
        builder.define(TOKEN_LOW, 0L);
        builder.define(MODE, 0);
        builder.define(PHASE, 0L);
        builder.define(EPOCH, 0L);
        builder.define(LAYOUT, 0);
    }
    public void configure(BlockPos controller, Direction facing, int group, UUID token, int mode, long phase, long epoch) {
        configure(controller, facing, group, token, mode, phase, epoch, SingularityStructure.VERSION);
    }
    public void configure(BlockPos controller, Direction facing, int group, UUID token, int mode, long phase, long epoch, int version) {
        if (isAddedToLevel() && (!configured() || !controller.equals(controller()) || facing != facing() || version != structureVersion())) {
            SingularityMotionWorld.originChanged(level());
        }
        entityData.set(CONTROLLER, controller.immutable());
        entityData.set(FACING, facing);
        entityData.set(GROUP, group);
        entityData.set(TOKEN_HIGH, token.getMostSignificantBits());
        entityData.set(TOKEN_LOW, token.getLeastSignificantBits());
        entityData.set(MODE, mode);
        entityData.set(PHASE, phase);
        entityData.set(EPOCH, epoch);
        entityData.set(LAYOUT, version);
        var origin = origin();
        setPos(origin.x, origin.y, origin.z);
        updateBounds();
        collisionCache.clear();
    }
    public boolean configured() { return entityData.get(LAYOUT) != 0; }
    public BlockPos controller() { return entityData.get(CONTROLLER); }
    public Direction facing() { return entityData.get(FACING); }
    public int groupId() { return Math.clamp(entityData.get(GROUP), 0, SingularityMotionGeometry.GROUP_COUNT - 1); }
    public UUID token() { return new UUID(entityData.get(TOKEN_HIGH), entityData.get(TOKEN_LOW)); }
    public int motionMode() { return entityData.get(MODE); }
    public double motionAge(double partialTick) {
        return entityData.get(PHASE) + (motionMode() == 1
                ? Math.max(0, level().getGameTime() + partialTick - entityData.get(EPOCH)) : 0);
    }
    public int structureVersion() { return configured() ? entityData.get(LAYOUT) : SingularityStructure.LEGACY_VERSION; }
    public Vec3 origin() { return SingularityMotionGeometry.origin(controller(), facing(), structureVersion()); }
    public SingularityMotionGeometry.Pose pose(double partialTick) {
        long phase = entityData.get(PHASE);
        double elapsed = Math.max(0, level().getGameTime() + partialTick - entityData.get(EPOCH));
        return switch (motionMode()) {
            case 1 -> SingularityMotionGeometry.runningPose(groupId(), phase + elapsed);
            case 3 -> SingularityMotionGeometry.dockingPose(groupId(), phase, elapsed);
            case 4 -> SingularityMotionGeometry.dockingPose(groupId(), phase, entityData.get(EPOCH));
            default -> SingularityMotionGeometry.runningPose(groupId(), phase);
        };
    }
    public Vec3 toWorld(Vec3 local, SingularityMotionGeometry.Pose pose) {
        return SingularityMotionGeometry.frame(origin(), facing(), pose).apply(local);
    }
    public Vec3 toLocal(Vec3 world, SingularityMotionGeometry.Pose pose) {
        return SingularityMotionGeometry.inverse(origin(), facing(), pose).apply(world);
    }
    @Override protected AABB makeBoundingBox(Vec3 position) {
        // Position packets call setPos/lerpTo between client ticks. The registered
        // 1x1 size is only a spawn placeholder; rebuilding from it hides whole
        // rings/towers until the next tick. Preserve the physical component here.
        // Entity's constructor calls this before synchronized data exists.
        if (entityData == null || !configured()) return super.makeBoundingBox(position);
        var version = structureVersion(); var facing = facing();
        var frame = SingularityMotionGeometry.frame(
                SingularityMotionGeometry.origin(controller(), facing, version), facing, pose(0));
        return frame.apply(SingularityMotionGeometry.group(groupId(), version).bounds()).inflate(.05);
    }
    private void updateBounds() {
        if (configured()) setBoundingBox(makeBoundingBox());
    }
    @Override public void tick() {
        super.tick();
        if (!configured()) return;
        if (!level().isClientSide() && level().hasChunkAt(controller())) {
            if (!(level().getBlockEntity(controller()) instanceof SingularityBlockEntity owner) || !owner.motion().owns(groupId(), token())) { discard(); return; }
        }
        updateBounds();
    }
    /**
     * Assembly bodies are kinematic: their bounding box spans an entire ring or
     * tower for rendering and rider collision. Vanilla would scan every block in
     * that AABB for fluid height/current on every base tick even though this
     * noPhysics body never moves itself. Keep the synchronized bounds and let
     * ordinary entity ticks run, but do not treat far-away fluid as contact.
     */
    @Override protected boolean updateFluidInteraction() {
        return !configured() && super.updateFluidInteraction();
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (collisionCache != null && (key == CONTROLLER || key == FACING || key == GROUP || key == LAYOUT
                || key == MODE || key == PHASE || key == EPOCH)) {
            collisionCache.clear();
            updateBounds();
        }
    }
    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean canBeCollidedWith(Entity other) { return false; }
    @Override public boolean hurtServer(ServerLevel level, net.minecraft.world.damagesource.DamageSource source, float damage) { return false; }
    @Override protected void readAdditionalSaveData(ValueInput tag) { }
    @Override protected void addAdditionalSaveData(ValueOutput tag) { }

    public List<AABB> collisionBoxes(AABB query, double partialTick) {
        if (!configured()) return List.of();
        var pose = pose(partialTick); var version = structureVersion();
        var group = SingularityMotionGeometry.group(groupId(), version);
        var facing = facing();
        var origin = SingularityMotionGeometry.origin(controller(), facing, version);
        var local = SingularityMotionGeometry.inverse(origin, facing, pose).apply(query.inflate(.01));
        if (!group.bounds().inflate(.01).intersects(local)) return List.of();
        if (cachedTick != level().getGameTime()) { cachedTick = level().getGameTime(); collisionCache.clear(); }
        var frame = SingularityMotionGeometry.frame(origin, facing, pose);
        var result = new ArrayList<AABB>();
        for (var pos : BlockPos.betweenClosed((int) Math.floor(local.minX), (int) Math.floor(local.minY), (int) Math.floor(local.minZ),
                (int) Math.floor(local.maxX), (int) Math.floor(local.maxY), (int) Math.floor(local.maxZ))) {
            var part = group.index().get(pos); if (part == null) continue;
            List<AABB> boxes;
            if (partialTick == 0) boxes = collisionCache.computeIfAbsent(part.pos(), ignored -> transformedBoxes(part, pose, frame));
            else boxes = transformedBoxes(part, pose, frame);
            for (var box : boxes) if (box.intersects(query)) result.add(box);
        }
        return result;
    }
    private List<AABB> transformedBoxes(SingularityStructure.Part part, SingularityMotionGeometry.Pose pose, SingularityMotionGeometry.Frame frame) {
        var result = new ArrayList<AABB>();
        var shape = SingularityStructure.state(part, Direction.NORTH).getCollisionShape(level(), part.pos());
        boolean axisAligned = Math.abs(pose.angle() % 90) < 1.0e-8;
        // Fine conservative cells bound the rotated edges without filling the ring's hollow centre.
        int steps = axisAligned ? 1 : 4;
        for (var box : shape.toAabbs()) for (int x = 0; x < steps; x++) for (int z = 0; z < steps; z++) {
            double dx = (box.maxX - box.minX) / steps, dz = (box.maxZ - box.minZ) / steps;
            var cell = new AABB(box.minX + dx * x, box.minY, box.minZ + dz * z,
                    box.minX + dx * (x + 1), box.maxY, box.minZ + dz * (z + 1)).move(part.x(), part.y(), part.z());
            result.add(frame.apply(cell));
        }
        return List.copyOf(result);
    }
    public boolean supports(Entity rider, double partialTick) {
        var body = rider.getBoundingBox();
        var feet = new AABB(body.minX + .03, body.minY - .14, body.minZ + .03, body.maxX - .03, body.minY + .02, body.maxZ - .03);
        for (var box : collisionBoxes(feet, partialTick)) if (Math.abs(box.maxY - body.minY) < .14) return true;
        return false;
    }
    public Vec3 carriage(Entity rider) {
        var origin = origin(); var facing = facing();
        var before = SingularityMotionGeometry.inverse(origin, facing, pose(-1)).apply(rider.position());
        return SingularityMotionGeometry.frame(origin, facing, pose(0)).apply(before).subtract(rider.position());
    }
}
