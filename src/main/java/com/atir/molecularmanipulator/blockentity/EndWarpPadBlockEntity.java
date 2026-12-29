package com.atir.molecularmanipulator.blockentity;

import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import com.atir.molecularmanipulator.block.WarpPadGeometry;
import com.atir.molecularmanipulator.diagnostics.RateLimitedLog;
import com.atir.molecularmanipulator.registry.WarpContent;
import com.atir.molecularmanipulator.network.WarpScreenPayload;
import com.atir.molecularmanipulator.world.WarpAnimation;
import com.atir.molecularmanipulator.world.WarpCoordinates;
import com.atir.molecularmanipulator.world.EndWarpTravel;
import java.util.UUID;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Server-owned symbols and the reusable ender-pearl catalyst in one pad core. */
public final class EndWarpPadBlockEntity extends BlockEntity {
    public static final int GLYPH_COUNT = WarpCoordinates.GLYPH_COUNT;
    private static final String RETURN_TAG = "Return";
    private static final String PEARL_TAG = "Pearl";
    private static final String[] GLYPH_TAGS = {"Glyph0", "Glyph1", "Glyph2"};
    private boolean returning;
    private boolean pearl;
    private final int[] glyphs = {0, 0, 0};
    private UUID chargingPlayer;
    private int animationPhase;
    private long animationStartedAt;
    private long chargeStartedAt;
    private boolean coordinatesInitialized;

    public EndWarpPadBlockEntity(BlockPos pos, BlockState state) {
        super(WarpContent.WARP_PAD_BE.get(), pos, state);
    }

    public static int partForOffset(int dx, int dy, int dz) {
        if (dx < -1 || dx > 1 || dy < -1 || dy > 1 || dz < -1 || dz > 1) {
            throw new IllegalArgumentException("Warp pad part offset must be within -1..1");
        }
        return WarpPadGeometry.partIndex(dx, dy, dz);
    }

    public boolean returning() { return returning; }
    public boolean hasPearl() { return pearl; }
    public int glyph(int index) { return glyphs[index]; }
    public boolean isCharging() { return chargingPlayer != null; }
    public int animationPhase() { return animationPhase; }
    public float animationAge(float partialTick) {
        return level == null ? 0 : level.getGameTime() - animationStartedAt + partialTick;
    }

    public boolean glyphsMatchDestination() {
        if (!(level instanceof ServerLevel server)) return false;
        for (int index = 0; index < glyphs.length; index++) {
            if (glyphs[index] != WarpCoordinates.glyph(server.getSeed(), index)) return false;
        }
        return true;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!(level instanceof ServerLevel server)) return;
        if (!coordinatesInitialized) {
            if (returning) {
                for (int index = 0; index < glyphs.length; index++) {
                    glyphs[index] = WarpCoordinates.glyph(server.getSeed(), index);
                }
            }
            coordinatesInitialized = true;
            sync();
        }
        if (worldPosition.equals(EndWarpTravel.sourcePad())) {
            WarpCoordinates.applyInscriptions(server, server.getSeed(), null);
        }
    }

    public InteractionResult useEmptyHand(Player player, Vec3 worldHit) {
        var canonical = canonicalHit(worldHit);
        if (canonical == null) return InteractionResult.PASS;
        int key = WarpPadGeometry.keyAt(canonical);
        if (key >= 0) {
            if (level == null || level.isClientSide()) return InteractionResult.SUCCESS;
            cancelActiveCharge();
            glyphs[key] = Math.floorMod(glyphs[key] + (player.isShiftKeyDown() ? -1 : 1), GLYPH_COUNT);
            sync();
            player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(
                    "message.molecularmanipulator.end_warp.glyph", key + 1, glyphs[key] + 1));
            level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, .55F,
                    .8F + glyphs[key] * .09F);
            return InteractionResult.SUCCESS;
        }
        if (WarpPadGeometry.pearlAt(canonical)) {
            if (level == null || level.isClientSide()) return InteractionResult.SUCCESS;
            if (!pearl) return InteractionResult.PASS;
            cancelActiveCharge();
            pearl = false;
            givePearl(player);
            sync();
            level.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, .7F, 1.2F);
            player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(
                    "message.molecularmanipulator.end_warp.pearl_removed"));
            return InteractionResult.SUCCESS;
        }
        if (WarpPadGeometry.activationAt(canonical)) {
            if (level == null || level.isClientSide()) return InteractionResult.SUCCESS;
            confirm(player);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    public InteractionResult usePearl(Player player, InteractionHand hand, Vec3 worldHit) {
        var canonical = canonicalHit(worldHit);
        if (canonical == null || !WarpPadGeometry.pearlAt(canonical)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level == null || level.isClientSide()) return InteractionResult.SUCCESS;
        if (pearl) {
            player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(
                    "message.molecularmanipulator.end_warp.pearl_present"));
            return InteractionResult.SUCCESS;
        }
        pearl = true;
        if (!player.getAbilities().instabuild) player.getItemInHand(hand).shrink(1);
        sync();
        level.playSound(null, worldPosition, SoundEvents.END_PORTAL_FRAME_FILL, SoundSource.BLOCKS, .8F, 1.0F);
        player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(
                "message.molecularmanipulator.end_warp.pearl_inserted"));
        return InteractionResult.SUCCESS;
    }

    private Vec3 canonicalHit(Vec3 worldHit) {
        if (level == null) return null;
        var state = getBlockState();
        var facing = state.getValue(HorizontalDirectionalBlock.FACING);
        return WarpPadGeometry.canonicalPoint(worldHit.subtract(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ()), facing);
    }

    private void confirm(Player player) {
        if (!(player instanceof ServerPlayer traveller) || !(level instanceof ServerLevel server)) return;
        if (chargingPlayer != null) return;
        var problem = activationProblem(traveller, server);
        if (problem != null) { message(player, problem); return; }
        chargingPlayer = traveller.getUUID();
        animate(WarpAnimation.PREPARING);
        PacketDistributor.sendToPlayer(traveller, new WarpScreenPayload(animationPhase, animationStartedAt));
        server.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, .55F, 1.3F);
        message(player, "preparing");
    }

    private String activationProblem(ServerPlayer player, ServerLevel server) {
        if (!player.isAlive() || player.isSpectator()) return "unavailable";
        if (!player.getMainHandItem().isEmpty()) return "empty_hand";
        if (!Level.END.equals(server.dimension())) return "end_only";
        var feet = canonicalHit(player.position());
        if (feet == null || Math.abs(feet.y - WarpPadGeometry.STANDING_OFFSET.y) > .2
                || Math.abs(feet.x - .5) > .85 || Math.abs(feet.z - .5) > .85) return "stand_on_pad";
        if (!pearl) return "need_pearl";
        return glyphsMatchDestination() ? null : "wrong_coordinates";
    }

    private record Arrival(EndWarpPadBlockEntity pad, Vec3 position) {}

    private Arrival resolveArrival(ServerLevel server, ServerPlayer player) {
        var target = EndWarpTravel.destination(server, returning);
        if (target == null) return null;
        if (!(server.getBlockEntity(target) instanceof EndWarpPadBlockEntity destination)
                || destination == this || destination.returning() == returning) {
            message(player, "destination_missing");
            return null;
        }
        var arrival = Vec3.atLowerCornerOf(target).add(WarpPadGeometry.worldPoint(WarpPadGeometry.STANDING_OFFSET,
                destination.getBlockState().getValue(HorizontalDirectionalBlock.FACING)));
        var box = player.getBoundingBox().move(arrival.subtract(player.position())).deflate(.001);
        if (!server.noCollision(player, box) || server.noCollision(player, box.move(0, -.05, 0))) {
            message(player, "destination_blocked");
            return null;
        }
        return new Arrival(destination, arrival);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, EndWarpPadBlockEntity pad) {
        if (!(level instanceof ServerLevel server)) return;
        if (pad.chargingPlayer == null) {
            if (pad.animationPhase == WarpAnimation.ARRIVING
                    && pad.animationAge(0) >= WarpAnimation.ARRIVAL_TICKS) pad.animate(WarpAnimation.IDLE);
            return;
        }
        var player = server.getServer().getPlayerList().getPlayer(pad.chargingPlayer);
        if (player == null || player.level() != server || pad.activationProblem(player, server) != null) {
            pad.cancelCharge(player, true);
            return;
        }
        if (pad.animationPhase == WarpAnimation.PREPARING) {
            try {
                if (!EndWarpTravel.prepare(server, pad.returning)) return;
                if (pad.resolveArrival(server, player) == null) { pad.cancelCharge(player, false); return; }
                pad.animate(WarpAnimation.CHARGING);
                pad.chargeStartedAt = pad.animationStartedAt;
                PacketDistributor.sendToPlayer(player, new WarpScreenPayload(pad.animationPhase, pad.animationStartedAt));
                message(player, "charging");
            } catch (RuntimeException error) {
                pad.failed(player, error);
            }
            return;
        }
        int age = (int)(server.getGameTime() - pad.chargeStartedAt);
        if (age == 3 || age == 9 || age == 15) {
            server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS,
                    .7F, .8F + (age - 3) / 6 * .2F);
        }
        if (age < WarpAnimation.CHARGE_TICKS) return;
        try {
            // Recheck the destination at the actual transfer, after the charging delay.
            var arrival = pad.resolveArrival(server, player);
            if (arrival == null) { pad.cancelCharge(player, false); return; }
            server.sendParticles(net.minecraft.core.particles.ParticleTypes.PORTAL,
                    player.getX(), player.getY() + .6, player.getZ(), 48, .45, .7, .45, .15);
            server.playSound(null, pos, SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 1.0F, .8F);
            pad.chargingPlayer = null;
            pad.animate(WarpAnimation.IDLE);
            player.stopRiding();
            var point = arrival.position();
            player.teleportTo(server, point.x, point.y, point.z,
                    java.util.Set.of(), player.getYRot(), player.getXRot(), true);
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
            player.hurtMarked = true;
            // Keep another traveller's outgoing lock and its visual timeline intact.
            if (!arrival.pad().isCharging()) arrival.pad().animate(WarpAnimation.ARRIVING);
            PacketDistributor.sendToPlayer(player, new WarpScreenPayload(
                    WarpAnimation.ARRIVING, server.getGameTime()));
            server.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                    point.x, point.y + .4, point.z, 48, .5, .65, .5, .04);
            server.playSound(null, arrival.pad().getBlockPos(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 1.0F, 1.1F);
        } catch (RuntimeException error) {
            pad.failed(player, error);
        }
    }

    private void animate(int phase) {
        animationPhase = phase;
        animationStartedAt = level.getGameTime();
        sync();
    }

    private void cancelActiveCharge() {
        if (chargingPlayer != null && level instanceof ServerLevel server) {
            cancelCharge(server.getServer().getPlayerList().getPlayer(chargingPlayer), true);
        }
    }

    private void cancelCharge(ServerPlayer player, boolean explain) {
        chargingPlayer = null;
        animate(WarpAnimation.IDLE);
        if (player != null) {
            PacketDistributor.sendToPlayer(player, new WarpScreenPayload(WarpAnimation.IDLE, 0));
            if (explain) message(player, "cancelled");
        }
    }

    private void failed(ServerPlayer player, RuntimeException error) {
        RateLimitedLog.error("End warp failed at {}", worldPosition, error);
        cancelCharge(player, false);
        message(player, "unavailable");
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (pearl && level != null) net.minecraft.world.level.block.Block.popResource(level, pos,
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ENDER_PEARL));
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    public void setRemoved() {
        if (chargingPlayer != null && level instanceof ServerLevel server) {
            var player = server.getServer().getPlayerList().getPlayer(chargingPlayer);
            if (player != null) {
                PacketDistributor.sendToPlayer(player, new WarpScreenPayload(WarpAnimation.IDLE, 0));
                message(player, "cancelled");
            }
            chargingPlayer = null;
        }
        super.setRemoved();
    }

    private static void message(Player player, String key) {
        player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(
                "message.molecularmanipulator.end_warp." + key));
    }

    private void givePearl(Player player) {
        var stack = new ItemStack(Items.ENDER_PEARL);
        if (!player.addItem(stack)) player.drop(stack, false);
    }

    private void sync() {
        setChanged();
        if (level instanceof ServerLevel server) server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(ValueOutput tag) {
        super.saveAdditional(tag);
        tag.putBoolean(RETURN_TAG, returning);
        tag.putBoolean(PEARL_TAG, pearl);
        tag.putBoolean("CoordinatesInitialized", coordinatesInitialized);
        for (int i = 0; i < glyphs.length; i++) tag.putInt(GLYPH_TAGS[i], glyphs[i]);
    }

    @Override
    protected void loadAdditional(ValueInput tag) {
        // A live /data reload must also release the traveller's screen transition.
        cancelActiveCharge();
        super.loadAdditional(tag);
        returning = tag.getBooleanOr(RETURN_TAG, false);
        pearl = tag.getBooleanOr(PEARL_TAG, false);
        coordinatesInitialized = tag.getBooleanOr("CoordinatesInitialized", false);
        for (int i = 0; i < glyphs.length; i++) glyphs[i] = Math.floorMod(tag.getIntOr(GLYPH_TAGS[i], 0), GLYPH_COUNT);
        chargingPlayer = null;
        animationPhase = tag.getIntOr("AnimationPhase", 0);
        animationStartedAt = level != null && level.isClientSide() ? level.getGameTime() : tag.getLongOr("AnimationStartedAt", 0L);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = saveWithoutMetadata(registries);
        tag.putInt("AnimationPhase", animationPhase);
        tag.putLong("AnimationStartedAt", animationStartedAt);
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
