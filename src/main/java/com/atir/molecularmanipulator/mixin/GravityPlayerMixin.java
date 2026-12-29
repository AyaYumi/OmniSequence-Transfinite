package com.atir.molecularmanipulator.mixin;

import com.atir.molecularmanipulator.world.gravity.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(Player.class)
public abstract class GravityPlayerMixin implements GravityPlayerAccess {
    @Unique private boolean omnisequence$localMotion;
    @Unique private BlockPos omnisequence$source;
    @Unique private BlockPos omnisequence$candidate;
    @Unique private int omnisequence$candidateTicks;

    @Override public Direction omnisequence$gravity() {
        var down = ((Player) (Object) this).getExistingDataOrNull(GravityAttachment.DOWN);
        return down == null ? Direction.DOWN : down;
    }
    @Override public void omnisequence$gravity(Direction direction) {
        var player = (Player) (Object) this;
        if (omnisequence$gravity() == direction) return;
        player.setData(GravityAttachment.DOWN, direction);
        // Rebuild through Entity.makeBoundingBox so another active gravity frame can supply its own bounds.
        player.setPos(player.position());
    }
    @Override public boolean omnisequence$localMotion() { return omnisequence$localMotion; }
    @Override public void omnisequence$localMotion(boolean local) { omnisequence$localMotion = local; }
    @Override public BlockPos omnisequence$gravitySource() { return omnisequence$source; }
    @Override public void omnisequence$gravitySource(BlockPos source) { omnisequence$source = source; }
    @Override public BlockPos omnisequence$gravityCandidate() { return omnisequence$candidate; }
    @Override public int omnisequence$gravityCandidateTicks() { return omnisequence$candidateTicks; }
    @Override public void omnisequence$gravityCandidate(BlockPos source, int ticks) {
        omnisequence$candidate = source;
        omnisequence$candidateTicks = ticks;
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void omnisequence$validateField(CallbackInfo ci) { GravityController.tick((Player) (Object) this); }

    @Inject(method = "canPlayerFitWithinBlocksAndEntitiesWhen", at = @At("HEAD"), cancellable = true)
    private void omnisequence$pose(Pose pose, CallbackInfoReturnable<Boolean> cir) {
        var player = (Player) (Object) this;
        if (GravityController.rotated(player)) cir.setReturnValue(player.level().noCollision(player,
                GravityFrame.bounds(omnisequence$gravity(), player.position(), player.getDimensions(pose)).deflate(1.0E-7)));
    }

    @Inject(method = "maybeBackOffFromEdge", at = @At("HEAD"), cancellable = true)
    private void omnisequence$sneak(Vec3 motion, MoverType mover, CallbackInfoReturnable<Vec3> cir) {
        var player = (Player) (Object) this;
        if (GravityController.rotated(player)) cir.setReturnValue(
                mover == MoverType.SELF || mover == MoverType.PLAYER ? GravityCollision.sneak(player, motion) : motion);
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void omnisequence$save(ValueOutput tag, CallbackInfo ci) {
        tag.putByte("OmniGravityDirection", (byte) omnisequence$gravity().get3DDataValue());
        if (omnisequence$source != null) tag.putLong("OmniGravitySource", omnisequence$source.asLong());
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void omnisequence$load(ValueInput tag, CallbackInfo ci) {
        omnisequence$gravity(Direction.from3DDataValue(tag.getByteOr("OmniGravityDirection", (byte) 0)));
        omnisequence$source = tag.getLong("OmniGravitySource").map(BlockPos::of).orElse(null);
    }
}
