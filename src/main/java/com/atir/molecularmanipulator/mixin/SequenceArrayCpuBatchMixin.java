package com.atir.molecularmanipulator.mixin;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.energy.IEnergyService;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.execution.CraftingCpuHelper;
import appeng.crafting.inv.ListCraftingInventory;
import com.appliedenhancements.api.AelisBatchExecutionContext;
import com.appliedenhancements.api.AelisCpuExecutionApi;
import com.atir.molecularmanipulator.api.crafting.OmniBatchCraftingApi;
import com.atir.molecularmanipulator.blockentity.MolecularCenterLogic;
import com.atir.molecularmanipulator.crafting.MatterCraftingJobContext;
import com.atir.molecularmanipulator.crafting.MolecularBatchCraftingExtractor;
import com.atir.molecularmanipulator.crafting.MolecularBatchDispatchContext;
import com.atir.molecularmanipulator.crafting.MolecularRemainderContext;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalDoubleRef;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

@Pseudo
@Mixin(targets = {
        "appeng.crafting.execution.CraftingCpuLogic",
        "net.pedroksl.advanced_ae.common.logic.AdvCraftingCPULogic"
}, priority = 800, remap = false)
public abstract class SequenceArrayCpuBatchMixin {
    @Shadow(remap = false) @Final private ListCraftingInventory inventory;
    @Shadow(remap = false) public abstract long getWaitingFor(AEKey key);

    @WrapOperation(method = "executeCrafting", at = @At(value = "INVOKE",
            target = "Lappeng/api/networking/crafting/ICraftingProvider;pushPattern(Lappeng/api/crafting/IPatternDetails;[Lappeng/api/stacks/KeyCounter;)Z"))
    private boolean molecularmanipulator$pushArrayBatch(ICraftingProvider provider, IPatternDetails pattern,
            KeyCounter[] inputs, Operation<Boolean> original, @Local Map.Entry<IPatternDetails, ?> task,
            @Local(argsOnly = true) IEnergyService energy, @Local(argsOnly = true) Level level,
            @Local(ordinal = 0) KeyCounter outputs, @Local(ordinal = 1) KeyCounter remainders,
            @Local LocalDoubleRef patternPower) {
        if (!(provider instanceof MolecularCenterLogic array) || OmniBatchCraftingApi.isOmniManagedCpu(this)
                || task.getKey() != pattern || !(task.getValue() instanceof SequenceArrayTaskProgressAccessor progress)
                || progress.molecularmanipulator$remainingCrafts() < 2 || array.isBlocking()
                || MolecularBatchDispatchContext.current(pattern, inputs) != null
                || AelisCpuExecutionApi.needsNativeCompletion(pattern)
                || AelisBatchExecutionContext.acquire(pattern.getDefinition(), inventory).hasCycleProtection()) {
            return original.call(provider, pattern, inputs);
        }

        long remaining = progress.molecularmanipulator$remainingCrafts();
        long limit = Math.min(remaining, array.molecularmanipulator$getBatchLimit(pattern, outputs));
        var jobId = MatterCraftingJobContext.currentJobId();
        var batch = MolecularBatchCraftingExtractor.expandFromFirst(pattern, inventory, energy, level,
                inputs, outputs, remainders, limit, jobId != null);
        if (batch == null) return original.call(provider, pattern, inputs);

        boolean accepted = false;
        try {
            if (molecularmanipulator$fitsArrayReturns(outputs, remainders)) {
                double power = CraftingCpuHelper.calculatePatternPower(batch.inputs());
                try (var dispatch = MolecularBatchDispatchContext.open(jobId, pattern, batch.inputs(),
                        inputs, batch.craftCount(), batch.reusablePlan());
                        var returns = MolecularRemainderContext.open(pattern, batch.inputs(), remainders)) {
                    accepted = original.call(provider, pattern, batch.inputs());
                }
                if (accepted) {
                    progress.molecularmanipulator$setRemainingCrafts(remaining - batch.craftCount() + 1);
                    patternPower.set(power);
                    return true;
                }
            }
        } finally {
            if (!accepted) batch.rollbackAdditional(inventory, outputs, remainders);
        }
        return original.call(provider, pattern, inputs);
    }

    @Unique
    private boolean molecularmanipulator$fitsArrayReturns(KeyCounter outputs, KeyCounter remainders) {
        for (var output : outputs) {
            long room = Long.MAX_VALUE - getWaitingFor(output.getKey());
            if (output.getLongValue() > room || remainders.get(output.getKey()) > room - output.getLongValue()) {
                return false;
            }
        }
        for (var remainder : remainders) {
            if (remainder.getLongValue() > Long.MAX_VALUE - getWaitingFor(remainder.getKey())) return false;
        }
        return true;
    }
}
