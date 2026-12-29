package com.atir.molecularmanipulator.integration.eco;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.inv.ListCraftingInventory;
import cn.dancingsnow.neoecoae.crafting.amount.PlannerAmount;
import cn.dancingsnow.neoecoae.crafting.execution.ECOExecutionRuntime;
import cn.dancingsnow.neoecoae.crafting.execution.ECOExecutionRuntime.DispatchCandidate;
import cn.dancingsnow.neoecoae.crafting.execution.ExecutingCraftingJob;
import cn.dancingsnow.neoecoae.crafting.planner.result.ECOExecutionPlan;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;

/** ECO 26.3.3 has no external-CPU runtime factory. Bind its native per-task progress
 * rather than aggregating equal patterns via the public Map overload. */
final class EcoOmniPlanRuntime {
    private static final Class<ECOExecutionRuntime> TYPE = ECOExecutionRuntime.class;
    private static final Constructor<?> NEW_PROGRESS;
    private static final Constructor<ECOExecutionRuntime> NEW_RUNTIME;
    private static final Method SET_EXACT, RESTORE, ALLOWANCE, ACCEPT, PROTECTED_SEEDS, LIMIT, WRITE;

    static {
        try {
            var progress = Class.forName(ExecutingCraftingJob.class.getName() + "$TaskProgress");
            NEW_PROGRESS = progress.getDeclaredConstructor();
            NEW_PROGRESS.setAccessible(true);
            NEW_RUNTIME = TYPE.getDeclaredConstructor(ECOExecutionPlan.class, Map.class, progress.arrayType());
            NEW_RUNTIME.setAccessible(true);
            SET_EXACT = method(progress, "setExact", BigInteger.class, BigInteger.class);
            RESTORE = method(TYPE, "fromNBT", ECOExecutionPlan.class, Map.class, progress.arrayType(),
                    CompoundTag.class, HolderLookup.Provider.class);
            ALLOWANCE = method(TYPE, "exactAllowance", DispatchCandidate.class, BigInteger.class);
            ACCEPT = method(TYPE, "onAcceptedExact", DispatchCandidate.class, BigInteger.class, KeyCounter[].class);
            PROTECTED_SEEDS = method(TYPE, "protectedStartupSeed", DispatchCandidate.class);
            LIMIT = method(TYPE, "limitCycleBatch", DispatchCandidate.class, KeyCounter[].class,
                    ListCraftingInventory.class, long.class);
            WRITE = method(TYPE, "writeToNBT", CompoundTag.class, HolderLookup.Provider.class);
        } catch (ReflectiveOperationException failure) {
            throw new ExceptionInInitializerError(failure);
        }
    }

    private static Method method(Class<?> type, String name, Class<?>... parameters) throws NoSuchMethodException {
        var result = type.getDeclaredMethod(name, parameters);
        result.setAccessible(true);
        return result;
    }

    private static Object invoke(Method method, Object receiver, Object... args) {
        try {
            return method.invoke(receiver, args);
        } catch (InvocationTargetException failure) {
            if (failure.getCause() instanceof RuntimeException invalid) throw invalid;
            if (failure.getCause() instanceof Error error) throw error;
            throw new IllegalStateException(failure.getCause());
        } catch (IllegalAccessException failure) {
            throw new IllegalStateException(failure);
        }
    }

    final ECOExecutionRuntime scheduler;
    private final Object[] progress;

    EcoOmniPlanRuntime(ECOExecutionPlan plan, Map<Integer, IPatternDetails> bindings,
            Map<Integer, BigInteger> totals, Map<Integer, BigInteger> remaining,
            CompoundTag saved, HolderLookup.Provider registries) {
        try {
            progress = (Object[]) Array.newInstance(NEW_PROGRESS.getDeclaringClass(), plan.tasks().size());
            for (var task : plan.tasks()) {
                int id = task.id();
                progress[id] = NEW_PROGRESS.newInstance();
                invoke(SET_EXACT, progress[id], totals.get(id), remaining.get(id));
            }
            scheduler = saved == null ? NEW_RUNTIME.newInstance(plan, bindings, progress)
                    : (ECOExecutionRuntime) invoke(RESTORE, null, plan, bindings, progress, saved, registries);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot bind ECO task progress", failure);
        }
    }

    BigInteger exactAllowance(DispatchCandidate candidate, BigInteger remaining) {
        return (BigInteger) invoke(ALLOWANCE, scheduler, candidate, remaining);
    }

    void accepted(DispatchCandidate candidate, BigInteger count, KeyCounter[] inputs,
            BigInteger total, BigInteger remaining) {
        // ECO refreshes phase completion during acceptance, so update its progress first.
        invoke(SET_EXACT, progress[candidate.taskId()], total, remaining);
        invoke(ACCEPT, scheduler, candidate, count, inputs);
    }

    @SuppressWarnings("unchecked")
    Map<AEKey, BigInteger> exactProtectedStartupSeed(DispatchCandidate candidate) {
        var seeds = (Map<AEKey, PlannerAmount>) invoke(PROTECTED_SEEDS, scheduler, candidate);
        if (seeds.isEmpty()) return Map.of();
        var amounts = new LinkedHashMap<AEKey, BigInteger>();
        seeds.forEach((key, value) -> amounts.put(key, value.toBigInteger()));
        return amounts;
    }

    long limitCycleBatch(DispatchCandidate candidate, KeyCounter[] inputs, ListCraftingInventory stock, long upper) {
        return (long) invoke(LIMIT, scheduler, candidate, inputs, stock, upper);
    }

    void writeToNBT(CompoundTag tag, HolderLookup.Provider registries) {
        invoke(WRITE, scheduler, tag, registries);
    }
}
