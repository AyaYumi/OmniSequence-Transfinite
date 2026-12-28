package com.atir.molecularmanipulator.integration.extendedaeplus;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigInteger;

/** Optional ExtendedAE Plus virtual crafting card detection without a compile-time dependency. */
public final class ExtendedAEPlusVirtualCrafting {
    private static final String VIRTUAL_BRIDGE =
            "com.extendedae_plus.compat.PatternProviderLogicVirtualCompatBridge";
    private static final String ENABLED_METHOD = "eap$compatIsVirtualCraftingEnabled";

    private record Access(boolean bridge, Method enabled) { }

    private static final ClassValue<Access> PROVIDERS = new ClassValue<>() {
        @Override
        protected Access computeValue(Class<?> type) {
            if (!hasInterface(type, VIRTUAL_BRIDGE)) return new Access(false, null);
            try {
                return new Access(true, type.getMethod(ENABLED_METHOD));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
                // Fail safe: if the optional bridge is present but unreadable, keep pushPattern in play.
                return new Access(true, null);
            }
        }
    };

    private ExtendedAEPlusVirtualCrafting() {
    }

    public static boolean isVirtualCraftingEnabled(Object provider) {
        if (provider == null) return false;
        var access = PROVIDERS.get(provider.getClass());
        if (!access.bridge()) return false;
        if (access.enabled() == null) return true;
        try {
            return !(access.enabled().invoke(provider) instanceof Boolean enabled) || enabled;
        } catch (IllegalAccessException | InvocationTargetException | RuntimeException | LinkageError unavailable) {
            return true;
        }
    }

    /**
     * Returns the maximum copies a provider may enqueue directly while keeping the final push on
     * {@code PatternProviderLogic.pushPattern} so EAEP's virtual crafting card can complete the job.
     * Returns {@code 0} when the provider should fall back to single-copy {@code pushPattern}.
     */
    public static long batchCap(Object provider, BigInteger requestedCopies, long queueableCopies) {
        if (!isVirtualCraftingEnabled(provider)) return queueableCopies;
        if (requestedCopies == null || requestedCopies.compareTo(BigInteger.ONE) <= 0) return 0L;
        long cap = requestedCopies.bitLength() <= 63 && queueableCopies >= requestedCopies.longValue()
                ? requestedCopies.longValue() - 1L
                : queueableCopies;
        return cap <= 1L ? 0L : cap;
    }

    private static boolean hasInterface(Class<?> type, String name) {
        if (type == null) return false;
        if (name.equals(type.getName())) return true;
        for (var contract : type.getInterfaces()) {
            if (hasInterface(contract, name)) return true;
        }
        return hasInterface(type.getSuperclass(), name);
    }
}
