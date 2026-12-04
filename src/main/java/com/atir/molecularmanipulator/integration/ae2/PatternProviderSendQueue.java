package com.atir.molecularmanipulator.integration.ae2;

import net.minecraft.core.Direction;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.crafting.ICraftingService;
import java.util.function.BooleanSupplier;

/** Internal query for materials already owned by an AE2 provider's send queue. */
public interface PatternProviderSendQueue {
    boolean omniDispatch$hasPendingSend(Direction direction);

    boolean omniDispatch$withSingleGuard(ICraftingService source, BooleanSupplier push);

    static boolean withSingleGuard(ICraftingProvider provider, ICraftingService source, BooleanSupplier push) {
        return provider instanceof PatternProviderSendQueue queue
                ? queue.omniDispatch$withSingleGuard(source, push) : push.getAsBoolean();
    }
}
