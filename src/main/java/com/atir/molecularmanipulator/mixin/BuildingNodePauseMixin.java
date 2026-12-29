package com.atir.molecularmanipulator.mixin;

import appeng.blockentity.grid.AENetworkedBlockEntity;
import appeng.blockentity.grid.AENetworkedInvBlockEntity;
import appeng.me.helpers.IGridConnectedBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.atir.molecularmanipulator.building.BuildingTransfer;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** AE2's first-tick queue is independent of vanilla block-entity tickers. */
@Mixin({AENetworkedBlockEntity.class, AENetworkedInvBlockEntity.class})
public abstract class BuildingNodePauseMixin {
    @Unique private CompoundTag folding$pendingProxy;

    @Inject(method = "loadTag", at = @At("RETURN"))
    private void folding$rememberPendingOwner(ValueInput data, CallbackInfo callback) {
        folding$pendingProxy = data.read("proxy", CompoundTag.CODEC).map(CompoundTag::copy).orElse(null);
    }

    @Inject(method = "saveAdditional", at = @At("RETURN"))
    private void folding$savePendingOwner(ValueOutput data, CallbackInfo callback) {
        // ManagedGridNode.serialize writes nothing until create(). A transfer must be durable BEFORE create().
        if (((IGridConnectedBlockEntity) (Object) this).getMainNode().getNode() == null && folding$pendingProxy != null)
            data.store("proxy", CompoundTag.CODEC, folding$pendingProxy);
    }

    @Inject(method = "onReady", at = @At("HEAD"), cancellable = true)
    private void folding$deferNode(CallbackInfo callback) {
        if (BuildingTransfer.restoring((BlockEntity) (Object) this)) callback.cancel();
    }

    /** Queue initialization once, after all archived contents have been restored. */
    @Mixin(appeng.blockentity.AEBaseBlockEntity.class)
    public abstract static class InitQueue {
        @Inject(method = "scheduleInit", at = @At("HEAD"), cancellable = true)
        private void folding$deferQueue(CallbackInfo callback) {
            if (BuildingTransfer.restoring((appeng.blockentity.AEBaseBlockEntity) (Object) this)) callback.cancel();
        }
    }
}
