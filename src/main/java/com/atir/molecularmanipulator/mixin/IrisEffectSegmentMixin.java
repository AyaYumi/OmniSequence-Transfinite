package com.atir.molecularmanipulator.mixin;

import com.atir.molecularmanipulator.client.render.GpuEffectSorting;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexSorting;
import org.spongepowered.asm.mixin.Mixin;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.injection.At;

// Iris 1.11 submits through the vanilla buffer source. Chain with Sodium's wrapper.
@Mixin(value = MultiBufferSource.BufferSource.class, priority = 1100)
abstract class IrisEffectSegmentMixin {
    // This version's call is followed by POP. Never change MeshData.sortQuads' public contract.
    @WrapOperation(method = "endBatch(Lnet/minecraft/client/renderer/rendertype/RenderType;Lcom/mojang/blaze3d/vertex/BufferBuilder;)V",
            at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/MeshData;sortQuads(Lcom/mojang/blaze3d/vertex/ByteBufferBuilder;Lcom/mojang/blaze3d/vertex/VertexSorting;)Lcom/mojang/blaze3d/vertex/MeshData$SortState;"))
    private MeshData.SortState omni$sortSegment(MeshData mesh, ByteBufferBuilder destination, VertexSorting sorting,
            Operation<MeshData.SortState> original) {
        if ((Object) mesh instanceof GpuEffectSorting.Segment segment && segment.omni$trySortIndices(sorting)) return null;
        return original.call(mesh, destination, sorting);
    }
}
