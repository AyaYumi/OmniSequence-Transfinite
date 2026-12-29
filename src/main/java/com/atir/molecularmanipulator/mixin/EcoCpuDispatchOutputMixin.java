package com.atir.molecularmanipulator.mixin;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import cn.dancingsnow.neoecoae.blocks.entity.crafting.ECOCraftingWorkerBlockEntity;
import cn.dancingsnow.neoecoae.crafting.execution.worker.ECOCraftingThread;
import com.atir.molecularmanipulator.integration.eco.EcoCpuDispatchOutput;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.math.BigInteger;
import java.util.UUID;
import java.util.function.BiFunction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** In 26.3.3 the worker ejects directly into storage. Route live Omni jobs by UUID,
 * leaving ECO in control of persistence, retries and cancellation refunds. */
@Mixin(value = ECOCraftingThread.class, remap = false)
public abstract class EcoCpuDispatchOutputMixin {
    @Shadow @Final private ECOCraftingWorkerBlockEntity worker;
    @Shadow private UUID craftingJobId;

    @Unique
    private BigInteger molecularmanipulator$routeEcoOutput(AEKey key, BigInteger amount, Actionable mode) {
        if (craftingJobId == null) return null;
        var grid = worker.getMainNode().getGrid();
        return grid == null ? null : EcoCpuDispatchOutput.insert(grid.getCraftingService().getCpus(),
                craftingJobId, key, amount, mode);
    }

    @WrapOperation(method = "ejectAllAndCollectRemainder", at = @At(value = "INVOKE",
            target = "Lappeng/api/storage/MEStorage;insert(Lappeng/api/stacks/AEKey;JLappeng/api/config/Actionable;Lappeng/api/networking/security/IActionSource;)J"))
    private long molecularmanipulator$receiveEco(MEStorage storage, AEKey key, long amount,
            Actionable mode, IActionSource source, Operation<Long> original) {
        var accepted = molecularmanipulator$routeEcoOutput(key, BigInteger.valueOf(amount), mode);
        return accepted == null ? original.call(storage, key, amount, mode, source) : accepted.longValueExact();
    }

    @ModifyArg(method = "ejectOutputs", index = 1, at = @At(value = "INVOKE",
            target = "Lcn/dancingsnow/neoecoae/crafting/execution/worker/ECOExactVirtualLedger;drainExact(ZLjava/util/function/BiFunction;Ljava/lang/Runnable;)Z"))
    private BiFunction<AEKey, BigInteger, BigInteger> molecularmanipulator$receiveExactEco(
            BiFunction<AEKey, BigInteger, BigInteger> original) {
        return (key, amount) -> {
            var accepted = molecularmanipulator$routeEcoOutput(key, amount, Actionable.MODULATE);
            return accepted == null ? original.apply(key, amount) : accepted;
        };
    }
}
