package com.atir.molecularmanipulator.mixin;

import com.atir.molecularmanipulator.client.GravityRenderState;
import com.atir.molecularmanipulator.world.gravity.GravityFrame;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
public abstract class GravityPlayerRendererMixin {
    @Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V",
            at = @At("HEAD"))
    private void omnisequence$body(AvatarRenderState state, PoseStack pose, float bodyRot, float scale, CallbackInfo ci) {
        var down = state.getRenderData(GravityRenderState.DOWN);
        if (down != null) pose.mulPose(GravityFrame.rotation(down));
    }
}
