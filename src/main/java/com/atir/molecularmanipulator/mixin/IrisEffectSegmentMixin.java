package com.atir.molecularmanipulator.mixin;

import com.atir.molecularmanipulator.client.render.GpuEffectSorting;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexSorting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "net.irisshaders.batchedentityrendering.impl.SegmentedBufferBuilder", remap = false)
abstract class IrisEffectSegmentMixin {
    // This version's call is followed by POP. Never change MeshData.sortQuads' public contract.
    @WrapOperation(method = "lambda$getSegments$2", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/MeshData;sortQuads(Lcom/mojang/blaze3d/vertex/ByteBufferBuilder;Lcom/mojang/blaze3d/vertex/VertexSorting;)Lcom/mojang/blaze3d/vertex/MeshData$SortState;"))
    private MeshData.SortState omni$sortSegment(MeshData mesh, ByteBufferBuilder destination, VertexSorting sorting,
            Operation<MeshData.SortState> original) {
        if ((Object) mesh instanceof GpuEffectSorting.Segment segment && segment.omni$trySortIndices(sorting)) return null;
        return original.call(mesh, destination, sorting);
    }
}
