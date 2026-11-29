package com.atir.molecularmanipulator.integration.thunderbolt;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import com.atir.molecularmanipulator.crafting.dispatch.OmniCapacityAdmission;
import com.atir.molecularmanipulator.crafting.dispatch.OmniCapacityRequest;
import com.moakiee.thunderbolt.api.crafting.batch.IBatchCraftingProvider;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.math.BigInteger;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/** Admits AE2LT's adaptive batches and registers the outputs of the accepted prefix. */
final class OmniLightningCapacity {
    private static final BigInteger LONG_MAX = BigInteger.valueOf(Long.MAX_VALUE);
    private static final ClassValue<Boolean> PROVIDERS = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> provider) {
            for (Class<?> type = provider; type != null; type = type.getSuperclass()) {
                if (type.getName().equals("com.moakiee.ae2lt.logic.provider.OverloadedPatternProviderLogic")) {
                    return true;
                }
            }
            return false;
        }
    };

    private OmniLightningCapacity() {
    }

    static boolean isProvider(ICraftingProvider provider) {
        return PROVIDERS.get(provider.getClass());
    }

    static @Nullable OmniCapacityAdmission prepare(OmniCapacityRequest request, Object cpu,
            @Nullable AEKey finalOutput, KeyCounter waiting, boolean nativeFallback) {
        if (!(request.provider() instanceof IBatchCraftingProvider endpoint)) return null;
        if (!request.unitRemainders().isEmpty()) return null;

        var api = OverloadApi.INSTANCE;
        if (api == null) return null;
        var pattern = request.pattern();
        long capacity = endpoint.getBatchCapacity(pattern);
        if (capacity <= 0) return OmniCapacityAdmission.UNAVAILABLE;
        if (capacity == 1) return null;

        // AE2LT advertises adaptive eligibility independently of how many copies its targets can take.
        long maximum = Math.min(capacity, request.maximumCrafts().min(LONG_MAX).longValueExact());
        if (nativeFallback) maximum = limitMirroredOutputs(maximum, request.unitOutputs(), waiting);
        if (maximum <= 0) return OmniCapacityAdmission.UNAVAILABLE;

        // The same AE2LT guard rejects ambiguous overload outputs and ordinary output collisions.
        var registration = api.prepare(cpu, pattern, request.jobId(), finalOutput, waiting);
        if (!api.canDispatch(registration)) return OmniCapacityAdmission.UNAVAILABLE;

        return new ThunderboltBatchAdmission(maximum) {
            private boolean rejected;

            @Override public boolean defersWaiting() { return true; }
            @Override public boolean allowsNativeSingleAfterRejection() { return rejected; }

            @Override long push(long count) {
                long leftover = endpoint.pushBatch(pattern, OmniThunderboltCapacity.copyPrototype(request.unitInputs()), count);
                // A native single can buffer partial inputs that AE2LT rejects in batch mode.
                rejected = leftover == count;
                return leftover;
            }

            @Override void onAccepted(long accepted) {
                api.registerAccepted(registration, accepted);
            }
        };
    }

    private static long limitMirroredOutputs(long maximum, KeyCounter outputs, KeyCounter waiting) {
        for (var output : outputs) {
            long room = Long.MAX_VALUE - waiting.get(output.getKey());
            maximum = Math.min(maximum, room / output.getLongValue());
        }
        return maximum;
    }

    private record OverloadApi(MethodHandle prepare, MethodHandle canDispatch, MethodHandle registerAccepted) {
        private static final OverloadApi INSTANCE = find();

        private static @Nullable OverloadApi find() {
            try {
                var integration = Class.forName("com.moakiee.ae2lt.api.crafting.Ae2LtCraftingIntegration", false,
                        OmniLightningCapacity.class.getClassLoader());
                var method = integration.getMethod("prepareOverload", Object.class, IPatternDetails.class,
                        UUID.class, AEKey.class, KeyCounter.class);
                var type = method.getReturnType();
                var lookup = MethodHandles.publicLookup();
                var prepare = lookup.unreflect(method);
                var canDispatch = lookup.findVirtual(type, "canDispatch", MethodType.methodType(boolean.class));
                var register = lookup.findVirtual(type, "registerAccepted", MethodType.methodType(boolean.class, long.class));
                return new OverloadApi(prepare.asType(prepare.type().changeReturnType(Object.class)),
                        canDispatch.asType(canDispatch.type().changeParameterType(0, Object.class)),
                        register.asType(register.type().changeParameterType(0, Object.class)));
            } catch (ReflectiveOperationException | LinkageError unavailable) {
                return null;
            }
        }

        private Object prepare(Object cpu, IPatternDetails pattern, UUID jobId, @Nullable AEKey finalOutput,
                KeyCounter waiting) {
            try {
                return (Object) prepare.invokeExact(cpu, pattern, jobId, finalOutput, waiting);
            } catch (Throwable failure) {
                throw propagate(failure);
            }
        }

        private boolean canDispatch(Object registration) {
            try {
                return (boolean) canDispatch.invokeExact(registration);
            } catch (Throwable failure) {
                throw propagate(failure);
            }
        }

        private void registerAccepted(Object registration, long count) {
            try {
                if (!(boolean) registerAccepted.invokeExact(registration, count)) {
                    throw new IllegalStateException("AE2LT rejected output registration after accepting a batch");
                }
            } catch (Throwable failure) {
                throw propagate(failure);
            }
        }

        private static RuntimeException propagate(Throwable failure) {
            if (failure instanceof RuntimeException runtime) return runtime;
            if (failure instanceof Error error) throw error;
            return new IllegalStateException("AE2LT overload registration call failed", failure);
        }
    }
}
