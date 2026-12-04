package com.atir.molecularmanipulator.mixin;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.crafting.ICraftingSubmitResult;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.crafting.UnsuitableCpus;
import appeng.crafting.CraftingLink;
import appeng.crafting.execution.CraftingCpuLogic;
import appeng.crafting.execution.CraftingSubmitResult;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.me.service.CraftingService;
import com.atir.molecularmanipulator.blockentity.OmniComputationCoreBlockEntity;
import com.atir.molecularmanipulator.crafting.MolecularExternalScaledPattern;
import com.atir.molecularmanipulator.crafting.MolecularScaledPattern;
import com.atir.molecularmanipulator.integration.ae2.MolecularBatchCraftingProvider;
import com.atir.molecularmanipulator.integration.ae2.OmniCraftingServiceBridge;
import com.atir.molecularmanipulator.crafting.dispatch.OmniCpuDispatchRunner;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.appliedenhancements.api.AelisCpuExecutionApi;
import com.appliedenhancements.api.AelisExactCraftingPlanApi;
import com.appliedenhancements.api.AelisSmartDoublingApi;
import org.apache.commons.lang3.mutable.MutableObject;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

@Mixin(value = CraftingService.class, remap = false)
public abstract class OmniCraftingServiceMixin implements OmniCraftingServiceBridge {
    @Shadow
    @Final
    private Set<CraftingCPUCluster> craftingCPUClusters;

    @Shadow
    @Final
    private IGrid grid;

    @Shadow
    public abstract void addLink(CraftingLink link);

    /** Keep original exact ECO plans away from foreign service hooks that require CraftingPlan. */
    @WrapMethod(method = "submitJob")
    private ICraftingSubmitResult molecularmanipulator$submitOwnedExactPlan(ICraftingPlan plan,
            ICraftingRequester requester, ICraftingCPU target, boolean prioritizePower, IActionSource source,
            Operation<ICraftingSubmitResult> original) {
        if (!plan.simulation() && target instanceof CraftingCPUCluster selected
                && selected.craftingLogic instanceof OmniCpuDispatchRunner runner
                && runner.omniDispatch$isExactPlan(plan)) {
            var owner = OmniComputationCoreBlockEntity.ownerOf(selected);
            if (owner != null && owner.isStructureFormed() && selected.getGrid() == grid) {
                var bridge = (OmniCraftingServiceBridge) this;
                var cpu = selected.isBusy() || !owner.canAcceptNewJob(selected)
                        ? owner.getOrCreateIdleCpu(bridge) : selected;
                if (cpu == null) return CraftingSubmitResult.CPU_BUSY;
                // The CPU still validates the original ECO contract, activity, resources and permissions.
                var result = cpu.submitJob(grid, plan, source, requester);
                owner.ensureSpareAndRegister(bridge);
                return result;
            }
        }
        return original.call(plan, requester, target, prioritizePower, source);
    }

    @Inject(method = "getProviders", at = @At("HEAD"), cancellable = true)
    private void molecularmanipulator$resolveExistingScaledPatternProviders(IPatternDetails pattern,
            CallbackInfoReturnable<Iterable<ICraftingProvider>> callback) {
        try {
            IPatternDetails original = pattern;
            var visited = new java.util.IdentityHashMap<IPatternDetails, Boolean>();
            while (original != null) {
                if (visited.put(original, Boolean.TRUE) != null) return;
                IPatternDetails next = original;
                var appliedScale = AelisSmartDoublingApi.readAppliedScale(original);
                if (appliedScale.isPresent()) {
                    next = appliedScale.get().original();
                } else if (original instanceof MolecularScaledPattern scaled) {
                    next = scaled.base();
                } else {
                    var unwrapped = MolecularExternalScaledPattern.unwrapSmartDoubling(original);
                    if (unwrapped.multiplier() > 1) next = unwrapped.patternDetails();
                }
                if (next == original) break;
                original = next;
            }
            if (original != null && original != pattern) {
                callback.setReturnValue(((CraftingService) (Object) this).getProviders(original));
            }
        } catch (RuntimeException | LinkageError unavailable) {
            // Preserve native provider discovery when an optional wrapper cannot be inspected.
        }
    }

    @Inject(method = "updateCPUClusters", at = @At("RETURN"))
    private void molecularmanipulator$appendOmniCpus(CallbackInfo callback) {
        molecularmanipulator$refreshOmniCpus();
    }

    @Inject(method = "submitJob", at = @At("RETURN"))
    private void molecularmanipulator$keepSpareCpu(ICraftingPlan job, ICraftingRequester requestingMachine,
            ICraftingCPU target, boolean prioritizePower, IActionSource source,
            CallbackInfoReturnable<ICraftingSubmitResult> callback) {
        molecularmanipulator$refreshOmniCpus();
    }

    @Unique
    private static boolean molecularmanipulator$requiresExactExecution(ICraftingPlan plan) {
        return plan != null && !plan.simulation() && AelisExactCraftingPlanApi.getFinalOutputAmount(plan).signum() > 0
                && AelisExactCraftingPlanApi.executionRequirement(plan).requiresExactExecution();
    }

    @Unique
    private static boolean molecularmanipulator$usesNativeLongLedger(CraftingCPUCluster cpu) {
        // Independent executors validate their own plans, including addons using AE2's logic class.
        return cpu.craftingLogic.getClass() == CraftingCpuLogic.class && !AelisCpuExecutionApi.ownsExecution(cpu);
    }

    @Inject(method = "findSuitableCraftingCPU", at = @At("HEAD"))
    private void molecularmanipulator$readExecutionRequirement(ICraftingPlan job, boolean prioritizePower,
            IActionSource source, MutableObject<UnsuitableCpus> unsuitable,
            CallbackInfoReturnable<CraftingCPUCluster> callback, @Share("exactPlan") LocalBooleanRef exactPlan) {
        exactPlan.set(molecularmanipulator$requiresExactExecution(job));
    }

    @WrapOperation(method = "findSuitableCraftingCPU", at = @At(value = "INVOKE",
            target = "Lappeng/me/cluster/implementations/CraftingCPUCluster;canBeAutoSelectedFor(Lappeng/api/networking/security/IActionSource;)Z"))
    private boolean molecularmanipulator$filterExactCpu(CraftingCPUCluster cpu, IActionSource source,
            Operation<Boolean> original, @Share("exactPlan") LocalBooleanRef exactPlan) {
        return original.call(cpu, source) && !(exactPlan.get() && molecularmanipulator$usesNativeLongLedger(cpu));
    }

    @Inject(method = "findSuitableCraftingCPU", at = @At("RETURN"), cancellable = true)
    private void molecularmanipulator$preferOmniForBatchPlans(ICraftingPlan job,
            boolean prioritizePower, IActionSource source,
            MutableObject<UnsuitableCpus> unsuitable,
            CallbackInfoReturnable<CraftingCPUCluster> callback, @Share("exactPlan") LocalBooleanRef exactPlan) {
        var selected = callback.getReturnValue();
        if (job == null || job.simulation()) {
            return;
        }
        if (selected != null && (OmniComputationCoreBlockEntity.ownerOf(selected) != null
                        || selected.isPreferredFor(source))
                || !exactPlan.get() && !molecularmanipulator$hasBatchPlan(job)) {
            return;
        }

        for (var cpu : craftingCPUClusters) {
            var owner = OmniComputationCoreBlockEntity.ownerOf(cpu);
            if (owner != null && owner.canAcceptNewJob(cpu) && cpu.isActive()
                    && !cpu.isBusy() && cpu.getAvailableStorage() >= job.bytes()
                    && cpu.canBeAutoSelectedFor(source)) {
                callback.setReturnValue(cpu);
                return;
            }
        }
    }

    @Unique
    private boolean molecularmanipulator$hasBatchPlan(ICraftingPlan job) {
        try {
            for (var entry : job.patternTimes().entrySet()) {
                if (entry.getValue() == null || entry.getValue() <= 1) {
                    continue;
                }
                for (var provider : ((CraftingService) (Object) this).getProviders(entry.getKey())) {
                    if (MolecularBatchCraftingProvider.supports(provider, entry.getKey())
                            || com.atir.molecularmanipulator.api.crafting.OmniBatchProviderAdapterRegistry.supports(
                                    provider, entry.getKey())) {
                        return true;
                    }
                }
            }
        } catch (RuntimeException exception) {
            return false;
        }
        return false;
    }

    @Inject(method = "submitJob", at = @At("HEAD"), cancellable = true)
    private void molecularmanipulator$redirectBusyOmniCpu(ICraftingPlan job,
            ICraftingRequester requestingMachine, ICraftingCPU target, boolean prioritizePower,
            IActionSource source, CallbackInfoReturnable<ICraftingSubmitResult> callback) {
        if (job.simulation() || !(target instanceof CraftingCPUCluster selected)) {
            return;
        }
        var owner = OmniComputationCoreBlockEntity.ownerOf(selected);
        if (owner == null) {
            if (molecularmanipulator$usesNativeLongLedger(selected) && molecularmanipulator$requiresExactExecution(job)) {
                callback.setReturnValue(CraftingSubmitResult.noSuitableCpu(new UnsuitableCpus(0, 0, 0, 1)));
            }
            return;
        }
        if (!owner.isStructureFormed()
                || !selected.isBusy() && owner.canAcceptNewJob(selected)) {
            return;
        }
        var replacement = owner.getOrCreateIdleCpu((OmniCraftingServiceBridge) this);
        if (replacement == null || replacement == selected) {
            return;
        }
        callback.setReturnValue(replacement.submitJob(grid, job, source, requestingMachine));
        owner.ensureSpareAndRegister((OmniCraftingServiceBridge) this);
    }

    @Override
    public void molecularmanipulator$registerOmniCpu(CraftingCPUCluster cluster) {
        if (cluster == null || cluster.isDestroyed()) {
            return;
        }
        craftingCPUClusters.add(cluster);
        var link = cluster.craftingLogic.getLastLink();
        if (link instanceof CraftingLink craftingLink) {
            addLink(craftingLink);
        }
    }

    @Override
    public void molecularmanipulator$unregisterOmniCpu(CraftingCPUCluster cluster) {
        craftingCPUClusters.remove(cluster);
    }

    private void molecularmanipulator$refreshOmniCpus() {
        var bridge = (OmniCraftingServiceBridge) this;
        for (var controller : grid.getMachines(OmniComputationCoreBlockEntity.class)) {
            if (controller.isStructureFormed()) {
                controller.ensureSpareAndRegister(bridge);
            }
        }
    }

}
