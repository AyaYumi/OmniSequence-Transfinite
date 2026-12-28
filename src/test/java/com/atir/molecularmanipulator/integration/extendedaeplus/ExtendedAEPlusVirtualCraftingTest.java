package com.atir.molecularmanipulator.integration.extendedaeplus;

import static org.junit.jupiter.api.Assertions.*;

import appeng.api.networking.IManagedGridNode;
import com.extendedae_plus.compat.PatternProviderLogicVirtualCompatBridge;
import java.math.BigInteger;
import org.junit.jupiter.api.Test;

class ExtendedAEPlusVirtualCraftingTest {
    @Test
    void detectsDynamicVirtualCraftingStateAndFailsSafe() {
        assertFalse(ExtendedAEPlusVirtualCrafting.isVirtualCraftingEnabled(null));
        assertFalse(ExtendedAEPlusVirtualCrafting.isVirtualCraftingEnabled(new Object()));

        var provider = new ToggleProvider();
        assertFalse(ExtendedAEPlusVirtualCrafting.isVirtualCraftingEnabled(provider));
        provider.enabled = true;
        assertTrue(ExtendedAEPlusVirtualCrafting.isVirtualCraftingEnabled(provider));
        provider.enabled = false;
        assertFalse(ExtendedAEPlusVirtualCrafting.isVirtualCraftingEnabled(provider));

        var throwing = new PatternProviderLogicVirtualCompatBridge() {
            @Override public boolean eap$compatIsVirtualCraftingEnabled() {
                throw new IllegalStateException("broken");
            }
            @Override public IManagedGridNode eap$compatGetMainNode() { return null; }
        };
        assertTrue(ExtendedAEPlusVirtualCrafting.isVirtualCraftingEnabled(throwing));
    }

    @Test
    void batchCapLeavesFinalCopyForPushPatternWhilePreservingLargeBatches() {
        var ordinary = new Object();
        assertEquals(1L, ExtendedAEPlusVirtualCrafting.batchCap(ordinary, BigInteger.ONE, 1L));
        assertEquals(100L, ExtendedAEPlusVirtualCrafting.batchCap(ordinary, BigInteger.valueOf(100), 100L));

        var virtual = new ToggleProvider();
        virtual.enabled = true;
        assertEquals(0L, ExtendedAEPlusVirtualCrafting.batchCap(virtual, BigInteger.ONE, 1L));
        assertEquals(0L, ExtendedAEPlusVirtualCrafting.batchCap(virtual, BigInteger.TWO, 2L));
        assertEquals(2L, ExtendedAEPlusVirtualCrafting.batchCap(virtual, BigInteger.valueOf(3), 3L));
        assertEquals(99L, ExtendedAEPlusVirtualCrafting.batchCap(virtual, BigInteger.valueOf(100), 100L));
        assertEquals(64L, ExtendedAEPlusVirtualCrafting.batchCap(virtual, BigInteger.valueOf(100), 64L));
        assertEquals(1_000_000L, ExtendedAEPlusVirtualCrafting.batchCap(
                virtual, BigInteger.ONE.shiftLeft(100), 1_000_000L));
    }

    private static final class ToggleProvider implements PatternProviderLogicVirtualCompatBridge {
        boolean enabled;

        @Override public boolean eap$compatIsVirtualCraftingEnabled() { return enabled; }
        @Override public IManagedGridNode eap$compatGetMainNode() { return null; }
    }
}
