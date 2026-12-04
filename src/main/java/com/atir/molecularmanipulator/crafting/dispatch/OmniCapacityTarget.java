package com.atir.molecularmanipulator.crafting.dispatch;

import org.jetbrains.annotations.Nullable;
import appeng.api.networking.crafting.ICraftingService;

/** Capacity admission for a provider's own inventory-backed target. */
public interface OmniCapacityTarget {
    @Nullable OmniCapacityAdmission omniDispatch$prepareTarget(OmniCapacityRequest request);

    default @Nullable OmniCapacityAdmission omniDispatch$prepareTarget(OmniCapacityRequest request,
            ICraftingService source) {
        return omniDispatch$prepareTarget(request);
    }

    /** Optional Thunderbolt endpoint without a class-loading dependency on the mod. */
    interface Thunderbolt {
        @Nullable OmniCapacityAdmission omniDispatch$prepareThunderbolt(OmniCapacityRequest request, boolean lightningOnly);
    }
}
