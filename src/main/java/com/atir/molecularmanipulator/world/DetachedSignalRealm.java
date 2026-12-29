package com.atir.molecularmanipulator.world;

import com.atir.molecularmanipulator.MolecularManipulator;
import com.atir.molecularmanipulator.network.DetachedSignalTimePayload;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.level.storage.WorldData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** A real, buildable void dimension. Its persistent clock never changes any other dimension's time. */
@EventBusSubscriber(modid = MolecularManipulator.MOD_ID)
public final class DetachedSignalRealm {
    public static final Identifier EFFECTS = MolecularManipulator.id("detached_signal_realm");
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, EFFECTS);
    public static final BlockPos ANCHOR = new BlockPos(0, 64, 0);
    public static final long MIDNIGHT = 18000L;
    private static final String DATA_NAME = "molecularmanipulator_detached_signal_realm";
    private static final String RETURN_TAG = "molecularmanipulator_detached_signal_return";
    private static final SavedDataType<Clock> CLOCK_FACTORY = new SavedDataType<>(
            com.atir.molecularmanipulator.MolecularManipulator.id(DATA_NAME), Clock::new,
            CompoundTag.CODEC.xmap(tag -> Clock.load(tag, net.minecraft.core.RegistryAccess.EMPTY),
                    data -> data.save(new CompoundTag(), net.minecraft.core.RegistryAccess.EMPTY)));

    private DetachedSignalRealm() {}

    public static boolean isRealm(Level level) {
        return level != null && DIMENSION.equals(level.dimension());
    }

    public static void initialize(ServerLevel level) {
        ((LevelData) level.getLevelData()).clock = level.getDataStorage().computeIfAbsent(CLOCK_FACTORY);
    }

    /** Make one shared plan per global server tick, used by both the world and player connections. */
    public static void prepareTime(ServerLevel level) {
        if (!isRealm(level)) return;
        var data = (LevelData) level.getLevelData();
        data.localTicks = 1;
        if (!level.tickRateManager().runsNormally()) return;
        boolean previous = data.timeFlow.accelerated();
        data.localTicks = data.timeFlow.advance();
        if (previous != data.timeFlow.accelerated()) {
            PacketDistributor.sendToPlayersInDimension(level, new DetachedSignalTimePayload(data.timeFlow.accelerated()));
        }
    }

    public static int localTicks(ServerLevel level) {
        return isRealm(level) ? ((LevelData) level.getLevelData()).localTicks : 1;
    }

    public static float timeScale(ServerLevel level) {
        return isRealm(level) ? ((LevelData) level.getLevelData()).timeFlow.scale() : 1F;
    }

    private static void syncTime(ServerPlayer player) {
        if (isRealm(player.level())) {
            var data = (LevelData) player.level().getLevelData();
            PacketDistributor.sendToPlayer(player, new DetachedSignalTimePayload(data.timeFlow.accelerated()));
        }
    }

    /** Called once for each local world tick, not once for each global server tick. */
    public static void advanceTime(ServerLevel level) {
        var data = (LevelData) level.getLevelData();
        data.setGameTime(data.getGameTime() + 1L);
    }

    public static boolean isAdditionalTick(ServerLevel level) {
        return isRealm(level) && ((LevelData) level.getLevelData()).additionalTick;
    }

    public static void setAdditionalTick(ServerLevel level, boolean additional) {
        ((LevelData) level.getLevelData()).additionalTick = additional;
    }

    public static void ensureAnchor(ServerLevel level) {
        var clock = ((LevelData) level.getLevelData()).clock;
        if (clock.anchorCreated) return;
        level.getChunkAt(ANCHOR);
        // Only the initial empty world gets a block; revisiting never rebuilds or erases a base.
        if (level.getBlockState(ANCHOR).isAir()) level.setBlockAndUpdate(ANCHOR, Blocks.BEDROCK.defaultBlockState());
        clock.anchorCreated = true;
        clock.setDirty();
    }

    private static boolean inVoid(ServerPlayer player) {
        // Intercept before vanilla's minBuildHeight - 64 void damage, including low-health players.
        return player.isAlive() && !player.isSpectator() && player.getY() < player.level().getMinY() - 32D;
    }

    /** Any source dimension qualifies; its own minimum build height defines where its void begins. */
    public static boolean canEnter(ServerPlayer player) {
        return inVoid(player) && !isRealm(player.level()) && LanternSimulation.isActive(player)
                && !SimulationLanternLights.illuminates(player.level(), player.getEyePosition());
    }

    public static boolean enter(ServerPlayer player) {
        var destination = player.level().getServer().getLevel(DIMENSION);
        if (destination == null || isRealm(player.level())) return false;
        // Changing dimensions ends the simulation and discards its transient last footing.
        var source = player.level().dimension();
        var point = LanternSimulation.returnPoint(player);
        ensureAnchor(destination);
        // Preserve later player construction, including anything above the original one-block anchor.
        int y = Math.max(ANCHOR.getY() + 1, destination.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                ANCHOR.getX(), ANCHOR.getZ()));
        player.stopRiding();
        player.teleportTo(destination, .5D, y, .5D, java.util.Set.of(), player.getYRot(), player.getXRot(), true);
        if (!isRealm(player.level())) return false;
        rememberSource(player, source, point);
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        player.connection.send(new ClientboundSetTitlesAnimationPacket(15, 70, 25));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable(
                "dimension.molecularmanipulator.detached_signal_realm.subtitle")));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable(
                "dimension.molecularmanipulator.detached_signal_realm")));
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                SoundEvents.AMBIENT_CAVE, SoundSource.AMBIENT,
                player.getX(), player.getY(), player.getZ(), .55F, .7F, player.getRandom().nextLong()));
        return true;
    }

    @SubscribeEvent
    public static void beforePlayerTick(PlayerTickEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer player) tryVoidTravel(player);
    }

    // Balm runs Forgiving Void at normal entity-tick priority, before the connection ticks the player.
    public static void beforeForgivingVoid(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer player && tryVoidTravel(player)) {
            event.setCanceled(true); // Do not tick the transferred player in the source level.
        }
    }

    private static boolean tryVoidTravel(ServerPlayer player) {
        if (!isRealm(player.level())) return canEnter(player) && enter(player);
        if (!inVoid(player)) return false;
        disconnectSignal(player);
        return true;
    }

    @SubscribeEvent
    public static void voidDamage(LivingIncomingDamageEvent event) {
        // A single unusually fast movement can cross both thresholds between player ticks.
        if (event.getEntity() instanceof ServerPlayer player && isRealm(player.level()) && inVoid(player)
                && event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD)) {
            event.setCanceled(true);
            disconnectSignal(player);
        }
    }

    private static void rememberSource(ServerPlayer player, ResourceKey<Level> source, BlockPos point) {
        var data = new CompoundTag();
        data.putString("Dimension", source.identifier().toString());
        if (point != null) data.putLong("Position", point.asLong());
        player.getPersistentData().put(RETURN_TAG, data);
    }

    private static void disconnectSignal(ServerPlayer player) {
        var data = player.getPersistentData().getCompoundOrEmpty(RETURN_TAG);
        var id = Identifier.tryParse(data.getStringOr("Dimension", ""));
        var source = id == null || EFFECTS.equals(id) ? null : player.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, id));
        BlockPos landing = null;
        if (source != null) {
            if (data.contains("Position")) landing = safeLanding(source, BlockPos.of(data.getLongOr("Position", 0L)));
            if (landing == null && player.getRespawnConfig() != null
                    && source.dimension().equals(player.getRespawnConfig().respawnData().dimension())) {
                landing = safeLanding(source, player.getRespawnConfig().respawnData().pos());
            }
            if (landing == null) landing = safeLanding(source, source.getRespawnData().pos());
        }
        if (landing == null && source != player.level().getServer().overworld()) {
            source = player.level().getServer().overworld();
            landing = safeLanding(source, source.getRespawnData().pos());
        }
        player.stopRiding();
        if (landing != null) {
            player.teleportTo(source, landing.getX() + .5D, landing.getY(), landing.getZ() + .5D,
                    java.util.Set.of(), player.getYRot(), player.getXRot(), true);
        }
        if (isRealm(player.level())) {
            // Empty custom overworld or a canceled transfer: arrest the fall without erasing the return point.
            int y = Math.max(ANCHOR.getY() + 1, player.level().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
            player.teleportTo(.5D, y, .5D);
        } else {
            player.connection.send(new ClientboundSetTitlesAnimationPacket(5, 35, 15));
            player.connection.send(new ClientboundSetSubtitleTextPacket(Component.empty()));
            player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable(
                    "dimension.molecularmanipulator.detached_signal_realm.disconnected")));
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.BEACON_DEACTIVATE), SoundSource.PLAYERS,
                player.getX(), player.getY(), player.getZ(), .5F, .75F, player.getRandom().nextLong()));
        }
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        player.hurtMarked = true;
    }

    private static BlockPos safeLanding(ServerLevel level, BlockPos center) {
        if (!level.getWorldBorder().isWithinBounds(center)) return null;
        // Load only the target chunk. A missing ledge must not generate a ring of neighboring chunks.
        level.getChunkAt(center);
        for (var pos : BlockPos.withinManhattan(center, 4, 2, 4)) {
            if (level.hasChunkAt(pos) && safeFeet(level, pos)) return pos.immutable();
        }
        boolean ceiling = level.dimensionType().hasCeiling();
        for (var column : BlockPos.spiralAround(center, 4, Direction.EAST, Direction.SOUTH)) {
            if (!level.hasChunkAt(column) || !level.getWorldBorder().isWithinBounds(column)) continue;
            // A Nether heightmap would strand the player on the bedrock roof.
            int top = ceiling ? level.getMinY() + level.dimensionType().logicalHeight() - 2
                    : level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ());
            int bottom = ceiling ? level.getMinY() + 1 : top;
            for (int y = top; y >= bottom; y--) {
                var feet = column.atY(y);
                if (safeFeet(level, feet)) return feet.immutable();
            }
        }
        return null;
    }

    private static boolean safeFeet(ServerLevel level, BlockPos feet) {
        if (feet.getY() <= level.getMinY() || feet.getY() + 1 >= level.getMaxY() + 1
                || !level.getWorldBorder().isWithinBounds(feet) || !level.isEmptyBlock(feet)
                || !level.isEmptyBlock(feet.above())) return false;
        var below = feet.below();
        var floor = level.getBlockState(below);
        return floor.isFaceSturdy(level, below, Direction.UP) && floor.getFluidState().isEmpty()
                && !EntityType.PLAYER.isBlockDangerous(floor) && !floor.is(Blocks.MAGMA_BLOCK);
    }

    @SubscribeEvent
    public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (isRealm(player.level())) {
            // Also cover command/portal arrivals, which have no lantern session or known footing.
            rememberSource(player, event.getFrom(), null);
            ensureAnchor(player.level());
            syncTime(player);
        } else if (DIMENSION.equals(event.getFrom())) {
            player.getPersistentData().remove(RETURN_TAG);
        }
    }

    @SubscribeEvent
    public static void loggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) syncTime(player);
    }

    @SubscribeEvent
    public static void respawned(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) syncTime(player);
    }

    /** Vanilla's other dimensions share overworld time; this dimension intentionally does not. */
    public static final class LevelData extends DerivedLevelData {
        private Clock clock;
        private final DetachedSignalTime timeFlow = new DetachedSignalTime(new Random());
        private int localTicks = 1;
        private boolean additionalTick;

        public LevelData(WorldData worldData, ServerLevelData wrapped) {
            super(worldData, wrapped);
        }

        @Override public long getGameTime() { return clock == null ? 0L : clock.time; }
        @Override public void setGameTime(long time) {
            clock.time = time;
            clock.setDirty();
        }
        @Override public RespawnData getRespawnData() {
            return RespawnData.of(DIMENSION, ANCHOR.above(), 0F, 0F);
        }
    }

    private static final class Clock extends SavedData {
        private long time;
        private boolean anchorCreated;

        private static Clock load(CompoundTag tag, HolderLookup.Provider registries) {
            var clock = new Clock();
            clock.time = tag.getLongOr("Time", 0L);
            clock.anchorCreated = tag.getBooleanOr("AnchorCreated", false);
            return clock;
        }

        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putLong("Time", time);
            tag.putBoolean("AnchorCreated", anchorCreated);
            return tag;
        }
    }
}
