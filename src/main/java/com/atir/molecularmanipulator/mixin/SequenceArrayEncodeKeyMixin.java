package com.atir.molecularmanipulator.mixin;

import appeng.menu.me.items.PatternEncodingTermMenu;
import com.atir.molecularmanipulator.integration.ae2.SequenceArrayPatternUpload;
import appeng.menu.guisync.ClientActionKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = PatternEncodingTermMenu.class, remap = false)
public abstract class SequenceArrayEncodeKeyMixin {
    @ModifyArg(method = "encode", at = @At(value = "INVOKE",
            target = "Lappeng/menu/me/items/PatternEncodingTermMenu;sendClientAction(Lappeng/menu/guisync/ClientActionKey;)V"), index = 0)
    private ClientActionKey<Void> molecularmanipulator$selectEncodeAction(ClientActionKey<Void> action) {
        return net.minecraft.client.Minecraft.getInstance().hasShiftDown() ? SequenceArrayPatternUpload.ENCODE_WITHOUT_UPLOAD : action;
    }
}
