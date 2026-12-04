package com.atir.molecularmanipulator.mixin;

import appeng.helpers.IPatternTerminalMenuHost;
import appeng.menu.me.common.MEStorageMenu;
import appeng.menu.me.items.PatternEncodingTermMenu;
import com.atir.molecularmanipulator.integration.ae2.SequenceArrayPatternUpload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Upload only on a successful encoding action; never poll terminals or the grid each tick. */
@Mixin(value = PatternEncodingTermMenu.class, remap = false)
public abstract class SequenceArrayPatternUploadMixin extends MEStorageMenu implements SequenceArrayPatternUpload.EncodingMenu {
    @Unique
    private boolean molecularmanipulator$suppressUpload;

    private SequenceArrayPatternUploadMixin(MenuType<?> type, int id, Inventory inventory,
            IPatternTerminalMenuHost host, boolean bindInventory) {
        super(type, id, inventory, host, bindInventory);
    }

    @Shadow public abstract void encode();

    @Inject(method = "<init>(Lnet/minecraft/world/inventory/MenuType;ILnet/minecraft/world/entity/player/Inventory;Lappeng/helpers/IPatternTerminalMenuHost;Z)V",
            at = @At("RETURN"))
    private void molecularmanipulator$registerLocalEncode(CallbackInfo callback) {
        registerClientAction(SequenceArrayPatternUpload.ENCODE_WITHOUT_UPLOAD, () -> {
            molecularmanipulator$suppressUpload = true;
            try {
                encode();
            } finally {
                molecularmanipulator$suppressUpload = false;
            }
        });
    }

    @Override
    public boolean molecularmanipulator$isUploadSuppressed() {
        return molecularmanipulator$suppressUpload;
    }

    @Inject(method = "encode", at = @At("TAIL"))
    private void molecularmanipulator$uploadToEnabledSequenceArray(CallbackInfo callback) {
        var menu = (PatternEncodingTermMenu) (Object) this;
        if (!molecularmanipulator$suppressUpload && !menu.isClientSide() && menu.getPlayer() instanceof ServerPlayer player) {
            SequenceArrayPatternUpload.uploadFromEncodingMenu(player, menu);
        }
    }
}
