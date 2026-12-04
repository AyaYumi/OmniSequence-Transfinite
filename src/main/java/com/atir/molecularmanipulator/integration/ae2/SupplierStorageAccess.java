package com.atir.molecularmanipulator.integration.ae2;

import appeng.api.storage.MEStorage;
import appeng.api.storage.SupplierStorage;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import org.jetbrains.annotations.Nullable;

/** Resolves the current delegate of AE2 terminal and ME chest views for identity checks. */
public final class SupplierStorageAccess {
    private static final MethodHandle DELEGATE = bind();

    private SupplierStorageAccess() {}

    private static @Nullable MethodHandle bind() {
        try {
            return MethodHandles.privateLookupIn(SupplierStorage.class, MethodHandles.lookup())
                    .findVirtual(SupplierStorage.class, "getDelegate", MethodType.methodType(MEStorage.class));
        } catch (ReflectiveOperationException | SecurityException unavailable) {
            return null;
        }
    }

    public static @Nullable MEStorage delegate(SupplierStorage view) {
        if (DELEGATE == null) return null;
        try {
            return (MEStorage) DELEGATE.invokeExact(view);
        } catch (RuntimeException | Error failure) {
            throw failure;
        } catch (Throwable unavailable) {
            return null;
        }
    }
}
