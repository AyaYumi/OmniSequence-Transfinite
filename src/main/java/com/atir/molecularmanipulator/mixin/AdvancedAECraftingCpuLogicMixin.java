package com.atir.molecularmanipulator.mixin;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.energy.IEnergyService;
import appeng.api.stacks.KeyCounter;
import appeng.api.stacks.AEKey;
import appeng.crafting.execution.CraftingCpuHelper;
import appeng.crafting.inv.ICraftingInventory;
import appeng.me.service.CraftingService;
import com.appliedenhancements.api.AelisBatchExecutionContext;
import com.atir.molecularmanipulator.api.crafting.OmniPostAccountingOutputAdapterRegistry;
import com.atir.molecularmanipulator.crafting.AdvancedAEBatchDispatch;
import com.atir.molecularmanipulator.crafting.AdvancedAEBatchDispatch.TaskAdjustment;
import com.atir.molecularmanipulator.crafting.MolecularBatchCancellationData;
import com.atir.molecularmanipulator.crafting.MolecularBatchCraftingExtractor;
import com.atir.molecularmanipulator.crafting.MolecularBatchCraftingExtractor.BatchExtraction;
import com.atir.molecularmanipulator.crafting.MolecularBatchDispatchContext;
import com.atir.molecularmanipulator.crafting.MolecularBatchDispatchSafety;
import com.atir.molecularmanipulator.crafting.MolecularRotatingTaskEntries;
import com.atir.molecularmanipulator.diagnostics.RateLimitedLog;
import com.atir.molecularmanipulator.integration.ae2.MolecularBalancedBatchProvider;
import com.atir.molecularmanipulator.integration.ae2.MolecularBatchCraftingProvider;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

@Pseudo
@Mixin(targets = "net.pedroksl.advanced_ae.common.logic.AdvCraftingCPULogic", remap = false)
public abstract class AdvancedAECraftingCpuLogicMixin {
    @Unique private AelisBatchExecutionContext molecularmanipulator$cycleBatch;
    @Unique
    private final AdvancedAEBatchDispatch molecularmanipulator$apiDispatch = new AdvancedAEBatchDispatch();

    @Shadow
    public abstract long getWaitingFor(AEKey key);

    @Unique
    private static volatile Field molecularmanipulator$jobField;
    @Unique
    private static volatile Field molecularmanipulator$tasksField;
    @Unique
    private static volatile Field molecularmanipulator$taskValueField;
    @Unique
    private static volatile Field molecularmanipulator$cpuField;
    @Unique
    private static volatile Method molecularmanipulator$getLastLinkMethod;
    @Unique
    private static volatile Method molecularmanipulator$cpuGetLevelMethod;
    @Unique
    private static volatile boolean molecularmanipulator$reflectionAvailable = true;
    @Unique
    private static volatile boolean molecularmanipulator$reflectionFailureLogged;

    @Unique
    private CraftingService molecularmanipulator$craftingService;
    @Unique
    private IEnergyService molecularmanipulator$energyService;
    @Unique
    private IPatternDetails molecularmanipulator$batchPattern;
    @Unique
    private BatchExtraction molecularmanipulator$batchExtraction;
    @Unique
    private final Set<ICraftingProvider>
            molecularmanipulator$acceptedBatchOutputProviders =
                    Collections.newSetFromMap(new IdentityHashMap<>());
    @Unique
    private Level molecularmanipulator$lastLevel;
    @Unique
    private final Map<ICraftingProvider, Set<IPatternDetails>>
            molecularmanipulator$reusableSingleOnly =
                    new IdentityHashMap<>();
    @Unique
    private Object molecularmanipulator$reusableSingleOnlyJob;
    @Unique
    private int molecularmanipulator$taskRotation;

    @Inject(method = "executeCrafting", at = @At("HEAD"))
    private void molecularmanipulator$beginBatchContext(int maxPatterns, CraftingService craftingService,
            IEnergyService energyService, Level level, CallbackInfoReturnable<Integer> callback) {
        molecularmanipulator$craftingService = craftingService;
        molecularmanipulator$energyService = energyService;
        molecularmanipulator$lastLevel = level;
        molecularmanipulator$refreshReusableSingleOnlyJob();
        molecularmanipulator$clearBatch();
        molecularmanipulator$acceptedBatchOutputProviders.clear();
        molecularmanipulator$apiDispatch.begin(level, molecularmanipulator$getCurrentJob());
    }

    @Inject(method = "executeCrafting", at = @At("RETURN"), cancellable = true)
    private void molecularmanipulator$endBatchContext(int maxPatterns, CraftingService craftingService,
            IEnergyService energyService, Level level, CallbackInfoReturnable<Integer> callback) {
        boolean flushedAcceptedBatch =
                molecularmanipulator$flushAcceptedBatchOutputs();
        if (flushedAcceptedBatch
                && molecularmanipulator$getCurrentJob() == null) {
            callback.setReturnValue(0);
        }
        molecularmanipulator$craftingService = null;
        molecularmanipulator$energyService = null;
        molecularmanipulator$clearBatch();
        molecularmanipulator$acceptedBatchOutputProviders.clear();
    }

    @Inject(method = "cancel", at = @At("HEAD"))
    private void molecularmanipulator$recordReusableBatchCancellation(
            CallbackInfo callback) {
        var link = molecularmanipulator$getLastLink();
        var level = molecularmanipulator$resolveLevel();
        if (link != null && level != null) {
            MolecularBatchCancellationData.markCanceled(
                    level, link.getCraftingID());
        }
        molecularmanipulator$reusableSingleOnly.clear();
        molecularmanipulator$reusableSingleOnlyJob = null;
    }

    @Inject(method = {"cancel", "finishJob"}, at = @At("RETURN"))
    private void molecularmanipulator$releaseCompletedBatchJob(CallbackInfo callback) {
        molecularmanipulator$clearBatch();
        molecularmanipulator$apiDispatch.endJob();
    }

    // The extraction slice is shared by the tick, so tasks at the front must not always be tried first.
    @WrapOperation(method = "executeCrafting", at = @At(value = "INVOKE",
            target = "Ljava/util/Map;entrySet()Ljava/util/Set;", ordinal = 0))
    private Set<Map.Entry<IPatternDetails, Object>> molecularmanipulator$rotateTaskEntries(
            Map<IPatternDetails, Object> tasks, Operation<Set<Map.Entry<IPatternDetails, Object>>> original) {
        return MolecularRotatingTaskEntries.rotate(tasks, original.call(tasks),
                molecularmanipulator$taskRotation++);
    }

    @WrapOperation(method = "executeCrafting", at = @At(value = "INVOKE",
            target = "Lappeng/crafting/execution/CraftingCpuHelper;extractPatternInputs(Lappeng/api/crafting/IPatternDetails;Lappeng/crafting/inv/ICraftingInventory;Lnet/minecraft/world/level/Level;Lappeng/api/stacks/KeyCounter;Lappeng/api/stacks/KeyCounter;)[Lappeng/api/stacks/KeyCounter;"))
    private KeyCounter[] molecularmanipulator$extractBatch(IPatternDetails patternDetails,
            ICraftingInventory inventory, Level level, KeyCounter expectedOutputs,
            KeyCounter expectedContainerItems, Operation<KeyCounter[]> original) {
        molecularmanipulator$clearBatch();
        if (!molecularmanipulator$apiDispatch.allowExtraction()) {
            return null;
        }
        molecularmanipulator$cycleBatch = AelisBatchExecutionContext.acquire(patternDetails.getDefinition(), inventory);
        inventory = molecularmanipulator$cycleBatch.inventory();
        if (inventory == null) return null;
        var firstInputs = original.call(patternDetails, inventory, level, expectedOutputs,
                expectedContainerItems);
        if (firstInputs == null) {
            return null;
        }

        var craftingService = molecularmanipulator$craftingService;
        var energyService = molecularmanipulator$energyService;
        if (craftingService == null || energyService == null) {
            return firstInputs;
        }

        long remainingCrafts = Math.min(molecularmanipulator$getRemainingCrafts(patternDetails),
                molecularmanipulator$cycleBatch.maximumCrafts());
        long waitingLimit = AdvancedAEBatchDispatch.waitingLimit(expectedOutputs, expectedContainerItems, this::getWaitingFor);
        if (waitingLimit == 0) {
            CraftingCpuHelper.reinjectPatternInputs(inventory, firstInputs);
            expectedOutputs.reset();
            expectedContainerItems.reset();
            return null;
        }
        remainingCrafts = Math.min(remainingCrafts, waitingLimit);
        var apiExtraction = molecularmanipulator$apiDispatch.prepare(
                craftingService.getProviders(patternDetails), patternDetails, inventory, energyService,
                level, firstInputs, expectedOutputs, expectedContainerItems, remainingCrafts);
        if (apiExtraction != null) {
            molecularmanipulator$batchPattern = patternDetails;
            molecularmanipulator$batchExtraction = apiExtraction;
            return apiExtraction.inputs();
        }
        long batchLimit = molecularmanipulator$getAvailableBatchLimit(
                craftingService, patternDetails, firstInputs);
        long maxCrafts = Math.min(remainingCrafts, batchLimit);
        if (maxCrafts <= 1) {
            return firstInputs;
        }

        var extraction = MolecularBatchCraftingExtractor.expandFromFirst(patternDetails, inventory,
                energyService, level, firstInputs, expectedOutputs,
                expectedContainerItems, maxCrafts, false);
        if (extraction == null) {
            long reusableBatchLimit =
                    molecularmanipulator$getAvailableReusableBatchLimit(
                            craftingService, patternDetails, firstInputs);
            long reusableMaxCrafts = Math.min(
                    remainingCrafts, reusableBatchLimit);
            if (reusableMaxCrafts > 1 && !molecularmanipulator$cycleBatch.hasCycleProtection()) {
                extraction = MolecularBatchCraftingExtractor.expandFromFirst(
                        patternDetails, inventory, energyService, level,
                        firstInputs, expectedOutputs, expectedContainerItems,
                        reusableMaxCrafts, true);
            }
        }
        if (extraction == null) {
            return firstInputs;
        }

        molecularmanipulator$batchPattern = patternDetails;
        molecularmanipulator$batchExtraction = extraction;
        return extraction.inputs();
    }

    @WrapOperation(method = "executeCrafting", at = @At(value = "INVOKE",
            target = "Lappeng/me/service/CraftingService;getProviders(Lappeng/api/crafting/IPatternDetails;)Ljava/lang/Iterable;"))
    private Iterable<ICraftingProvider> molecularmanipulator$selectApiProvider(CraftingService service,
            IPatternDetails pattern, Operation<Iterable<ICraftingProvider>> original) {
        var provider = molecularmanipulator$apiDispatch.provider();
        return provider == null ? original.call(service, pattern) : Collections.singletonList(provider);
    }

    @WrapOperation(method = "executeCrafting", at = @At(value = "INVOKE",
            target = "Lappeng/api/networking/crafting/ICraftingProvider;isBusy()Z"))
    private boolean molecularmanipulator$honorApiReservation(ICraftingProvider provider, Operation<Boolean> original) {
        // Capacity reservations may themselves make a provider busy.
        return molecularmanipulator$apiDispatch.provider() == provider ? false : original.call(provider);
    }

    @WrapOperation(method = "executeCrafting", at = @At(value = "INVOKE",
            target = "Lappeng/api/networking/crafting/ICraftingProvider;pushPattern(Lappeng/api/crafting/IPatternDetails;[Lappeng/api/stacks/KeyCounter;)Z"))
    private boolean molecularmanipulator$pushBatch(ICraftingProvider provider, IPatternDetails patternDetails,
            KeyCounter[] inputs, Operation<Boolean> original) {
        var context = molecularmanipulator$cycleBatch;
        if (context == null || !context.hasCycleProtection()) {
            return molecularmanipulator$pushBatchWithinCycle(provider, patternDetails, inputs, original);
        }
        var extraction = molecularmanipulator$batchExtraction;
        long crafts = extraction != null && molecularmanipulator$batchPattern == patternDetails
                && extraction.inputs() == inputs ? extraction.craftCount() : 1;
        AelisBatchExecutionContext.Dispatch dispatch;
        try {
            dispatch = context.beginDispatch(inputs, crafts);
        } catch (IllegalStateException invalidBatch) {
            RateLimitedLog.warn("Rejected invalid cyclic AdvancedAE batch", invalidBatch);
            return false;
        }
        try (dispatch) {
            boolean accepted = molecularmanipulator$pushBatchWithinCycle(provider, patternDetails, inputs, original);
            if (accepted) dispatch.accepted();
            return accepted;
        }
    }

    @Unique
    private boolean molecularmanipulator$pushBatchWithinCycle(ICraftingProvider provider, IPatternDetails patternDetails,
            KeyCounter[] inputs, Operation<Boolean> original) {
        var extraction = molecularmanipulator$batchExtraction;
        if (extraction == null || molecularmanipulator$batchPattern != patternDetails
                || extraction.inputs() != inputs) {
            if (molecularmanipulator$apiDispatch.isBackpressured(provider, patternDetails)) return false;
            return original.call(provider, patternDetails, inputs);
        }

        boolean apiBatch = molecularmanipulator$apiDispatch.provider() == provider;
        if (molecularmanipulator$apiDispatch.provider() != null && !apiBatch) return false;
        if (!apiBatch && (!MolecularBatchCraftingProvider.supports(provider, patternDetails)
                || MolecularBatchCraftingProvider.getBatchLimit(
                        provider, patternDetails, extraction.firstInputs()) < extraction.craftCount())) {
            return false;
        }

        java.util.UUID reusableCraftingId = null;
        if (extraction.reusablePlan() != null) {
            if (!MolecularBatchCraftingProvider.supportsReusable(
                    provider, patternDetails)
                    || molecularmanipulator$isReusableSingleOnly(
                            provider, patternDetails)) {
                return false;
            }
            var link = molecularmanipulator$getLastLink();
            if (link == null || link.isCanceled() || link.isDone()) {
                return false;
            }
            reusableCraftingId = link.getCraftingID();
        }

        var taskAdjustment = molecularmanipulator$prepareBatchTask(
                patternDetails, extraction.craftCount());
        if (taskAdjustment == null) {
            return false;
        }

        boolean accepted = false;
        MolecularBatchDispatchContext.Scope batchScope = null;
        try {
            if (apiBatch) {
                accepted = molecularmanipulator$apiDispatch.commit(molecularmanipulator$getLastLink());
                return accepted;
            }
            batchScope = MolecularBatchDispatchContext.open(
                    reusableCraftingId, patternDetails, inputs,
                    extraction.firstInputs(), extraction.craftCount(),
                    extraction.reusablePlan());
            if (provider instanceof MolecularBalancedBatchProvider balancedProvider) {
                balancedProvider.molecularmanipulator$beginBalancedBatch(extraction.firstInputs());
                try {
                    accepted = original.call(provider, patternDetails, inputs);
                } finally {
                    try {
                        balancedProvider.molecularmanipulator$endBalancedBatch();
                    } catch (RuntimeException cleanupException) {
                        RateLimitedLog.warn(
                                "AdvancedAE balanced batch cleanup failed after provider dispatch",
                                cleanupException);
                    }
                }
            } else {
                accepted = original.call(provider, patternDetails, inputs);
            }
        } finally {
            if (batchScope != null) {
                batchScope.close();
            }
            if (accepted && extraction.craftCount() > 1) {
                molecularmanipulator$acceptedBatchOutputProviders.add(provider);
            }
            if (!accepted) {
                molecularmanipulator$restoreBatchTask(taskAdjustment);
            }
        }
        if (accepted) {
            molecularmanipulator$clearBatch();
        } else if (extraction.reusablePlan() != null) {
            // Full reusable-state validation happens inside the target. Once
            // it rejects a candidate, use AdvancedAE's ordinary one-recipe
            // route for this provider/pattern pair instead of retrying the
            // same aggregate indefinitely.
            molecularmanipulator$markReusableSingleOnly(
                    provider, patternDetails);
        }
        return accepted;
    }

    @Unique
    private long molecularmanipulator$getAvailableBatchLimit(CraftingService craftingService,
            IPatternDetails patternDetails, KeyCounter[] firstInputs) {
        return MolecularBatchDispatchSafety.getAvailableBatchLimit(
                craftingService, patternDetails, firstInputs,
                provider -> MolecularBatchCraftingProvider.supports(provider, patternDetails));
    }

    @Unique
    private long molecularmanipulator$getAvailableReusableBatchLimit(
            CraftingService craftingService, IPatternDetails patternDetails,
            KeyCounter[] firstInputs) {
        return MolecularBatchDispatchSafety.getAvailableBatchLimit(
                craftingService, patternDetails, firstInputs,
                provider -> MolecularBatchCraftingProvider.supportsReusable(
                        provider, patternDetails)
                        && !molecularmanipulator$isReusableSingleOnly(
                                provider, patternDetails));
    }

    @Unique
    private boolean molecularmanipulator$isReusableSingleOnly(
            ICraftingProvider provider, IPatternDetails patternDetails) {
        var patterns = molecularmanipulator$reusableSingleOnly.get(provider);
        return patterns != null && patterns.contains(patternDetails);
    }

    @Unique
    private void molecularmanipulator$markReusableSingleOnly(
            ICraftingProvider provider, IPatternDetails patternDetails) {
        molecularmanipulator$reusableSingleOnly.computeIfAbsent(
                provider,
                ignored -> Collections.newSetFromMap(new IdentityHashMap<>()))
                .add(patternDetails);
    }

    @Unique
    private long molecularmanipulator$getRemainingCrafts(IPatternDetails patternDetails) {
        var task = molecularmanipulator$getTask(patternDetails);
        if (task == null) {
            return 0;
        }
        try {
            return molecularmanipulator$getTaskValueField(task).getLong(task);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            molecularmanipulator$disableReflection(exception);
            return 0;
        }
    }

    @Unique
    private TaskAdjustment molecularmanipulator$prepareBatchTask(
            IPatternDetails patternDetails, long craftCount) {
        if (craftCount <= 1) {
            return null;
        }
        var task = molecularmanipulator$getTask(patternDetails);
        if (task == null) {
            return null;
        }
        try {
            var valueField = molecularmanipulator$getTaskValueField(task);
            long currentValue = valueField.getLong(task);
            if (currentValue < craftCount) {
                return null;
            }
            valueField.setLong(task, currentValue - craftCount + 1);
            return new TaskAdjustment(task, valueField, currentValue);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            molecularmanipulator$disableReflection(exception);
            return null;
        }
    }

    @Unique
    private void molecularmanipulator$restoreBatchTask(
            TaskAdjustment adjustment) {
        try {
            adjustment.valueField().setLong(
                    adjustment.task(), adjustment.originalValue());
        } catch (ReflectiveOperationException | RuntimeException exception) {
            molecularmanipulator$disableReflection(exception);
        }
    }

    @Unique
    private Object molecularmanipulator$getTask(IPatternDetails patternDetails) {
        try {
            var job = molecularmanipulator$getCurrentJob();
            if (job == null) {
                return null;
            }
            var tasksField = molecularmanipulator$tasksField;
            if (tasksField == null) {
                tasksField = job.getClass().getDeclaredField("tasks");
                tasksField.setAccessible(true);
                molecularmanipulator$tasksField = tasksField;
            }
            var tasks = (Map<?, ?>) tasksField.get(job);
            return tasks.get(patternDetails);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            molecularmanipulator$disableReflection(exception);
            return null;
        }
    }

    @Unique
    private ICraftingLink molecularmanipulator$getLastLink() {
        try {
            var method = molecularmanipulator$getLastLinkMethod;
            if (method == null) {
                method = getClass().getMethod("getLastLink");
                molecularmanipulator$getLastLinkMethod = method;
            }
            return (ICraftingLink) method.invoke(this);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            molecularmanipulator$disableReflection(exception);
            return null;
        }
    }

    @Unique
    private Object molecularmanipulator$getCurrentJob() {
        if (!molecularmanipulator$reflectionAvailable) {
            return null;
        }
        try {
            var jobField = molecularmanipulator$jobField;
            if (jobField == null) {
                jobField = getClass().getDeclaredField("job");
                jobField.setAccessible(true);
                molecularmanipulator$jobField = jobField;
            }
            return jobField.get(this);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            molecularmanipulator$disableReflection(exception);
            return null;
        }
    }

    @Unique
    private void molecularmanipulator$refreshReusableSingleOnlyJob() {
        var currentJob = molecularmanipulator$getCurrentJob();
        if (molecularmanipulator$reusableSingleOnlyJob == currentJob) {
            return;
        }
        molecularmanipulator$reusableSingleOnly.clear();
        molecularmanipulator$reusableSingleOnlyJob = currentJob;
    }

    @Unique
    private Level molecularmanipulator$resolveLevel() {
        if (molecularmanipulator$lastLevel != null) {
            return molecularmanipulator$lastLevel;
        }
        try {
            var cpuField = molecularmanipulator$cpuField;
            if (cpuField == null) {
                cpuField = getClass().getDeclaredField("cpu");
                cpuField.setAccessible(true);
                molecularmanipulator$cpuField = cpuField;
            }
            Object cpu = cpuField.get(this);
            if (cpu == null) {
                return null;
            }

            var getLevelMethod = molecularmanipulator$cpuGetLevelMethod;
            if (getLevelMethod == null) {
                getLevelMethod = cpu.getClass().getMethod("getLevel");
                molecularmanipulator$cpuGetLevelMethod = getLevelMethod;
            }
            Object level = getLevelMethod.invoke(cpu);
            return level instanceof Level resolvedLevel
                    ? resolvedLevel
                    : null;
        } catch (ReflectiveOperationException | RuntimeException exception) {
            molecularmanipulator$disableReflection(exception);
            return null;
        }
    }

    @Unique
    private static Field molecularmanipulator$getTaskValueField(Object task) throws NoSuchFieldException {
        var valueField = molecularmanipulator$taskValueField;
        if (valueField == null) {
            valueField = task.getClass().getDeclaredField("value");
            valueField.setAccessible(true);
            molecularmanipulator$taskValueField = valueField;
        }
        return valueField;
    }

    @Unique
    private static void molecularmanipulator$disableReflection(Exception exception) {
        molecularmanipulator$reflectionAvailable = false;
        if (!molecularmanipulator$reflectionFailureLogged) {
            molecularmanipulator$reflectionFailureLogged = true;
            com.atir.molecularmanipulator.diagnostics.RateLimitedLog.error("AdvancedAE quantum CPU batching was disabled", exception);
        }
    }

    @Unique
    private void molecularmanipulator$clearBatch() {
        molecularmanipulator$cycleBatch = null;
        molecularmanipulator$apiDispatch.close();
        molecularmanipulator$batchPattern = null;
        molecularmanipulator$batchExtraction = null;
    }

    @Unique
    private boolean molecularmanipulator$flushAcceptedBatchOutputs() {
        if (molecularmanipulator$acceptedBatchOutputProviders.isEmpty()) {
            return false;
        }
        boolean flushed = false;
        for (var provider : molecularmanipulator$acceptedBatchOutputProviders) {
            try {
                flushed |= OmniPostAccountingOutputAdapterRegistry
                        .flushAfterCpuAccounting(provider);
            } catch (RuntimeException exception) {
                RateLimitedLog.warn(
                        "Molecular batch output could not be returned immediately; retaining it for the normal retry",
                        exception);
            }
        }
        return flushed;
    }
}
