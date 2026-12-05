package com.atir.molecularmanipulator.crafting;

import appeng.api.crafting.IPatternDetails;
import com.appliedenhancements.runtime.ExactScaledTaskReconciliation;
import java.math.BigInteger;
import java.util.Map;

/** Compatibility entry point for callers of the original Forge implementation. */
public final class LegacyAelisTaskReconciliation {
    private LegacyAelisTaskReconciliation() { }

    public static ExactScaledTaskReconciliation.Result reconcile(Map<IPatternDetails, Long> projected,
            Map<IPatternDetails, BigInteger> exact) {
        return ExactScaledTaskReconciliation.reconcile(projected, exact);
    }
}
