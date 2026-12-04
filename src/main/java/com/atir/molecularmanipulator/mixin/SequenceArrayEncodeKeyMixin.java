package com.atir.molecularmanipulator.mixin;

import appeng.menu.me.items.PatternEncodingTermMenu;
import com.atir.molecularmanipulator.integration.ae2.SequenceArrayPatternUpload;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = PatternEncodingTermMenu.class, remap = false)
public abstract class SequenceArrayEncodeKeyMixin {
    @ModifyArg(method = "encode", at = @At(value = "INVOKE",
            target = "Lappeng/menu/me/items/PatternEncodingTermMenu;sendClientAction(Ljava/lang/String;)V"), index = 0)
    private String molecularmanipulator$selectEncodeAction(String action) {
        return Screen.hasShiftDown() ? SequenceArrayPatternUpload.ENCODE_WITHOUT_UPLOAD : action;
    }
}
