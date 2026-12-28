package com.extendedae_plus.compat;

import appeng.api.networking.IManagedGridNode;

/** Compile-only test fixture mirroring EAEP's runtime bridge contract. */
public interface PatternProviderLogicVirtualCompatBridge {
    boolean eap$compatIsVirtualCraftingEnabled();

    IManagedGridNode eap$compatGetMainNode();
}
