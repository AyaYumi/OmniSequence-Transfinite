package com.atir.molecularmanipulator.crafting.dispatch;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.me.service.CraftingService;
import com.appliedenhancements.api.AelisCycleExecutionApi;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Set;
import org.jetbrains.annotations.Nullable;

/** A CPU lane owns its position. Only AE2's actual registered provider list has indexed access. */
public final class OmniProviderCursor {
    public interface Indexed {
        int omniDispatch$size();
        int omniDispatch$start();
        Object omniDispatch$generation();
        ICraftingProvider omniDispatch$get(int index);
    }

    private CraftingService service;
    private Indexed indexed;
    private Object generation;
    private int index;
    private int remaining;
    private Iterator<ICraftingProvider> snapshot;
    private Set<ICraftingProvider> registered;

    void clear() {
        service = null;
        indexed = null;
        generation = null;
        snapshot = null;
        registered = null;
    }

    void refresh(CraftingService crafting, IPatternDetails pattern) {
        if (service != crafting) clear();
        service = crafting;
        // Match AppliedEnhancements 1.2.0's getUnwrappedProviders scope, including iteration
        // of lazy custom views. The outer cycle scope resumes before extraction and submission.
        try (var ignored = AelisCycleExecutionApi.openDispatchScope(() -> null)) {
            var view = crafting.getProviders(pattern);
            if (view instanceof Indexed current) {
                if (current != indexed || !currentGeneration()) {
                    indexed = current;
                    generation = current.omniDispatch$generation();
                    remaining = current.omniDispatch$size();
                    index = current.omniDispatch$start();
                }
                snapshot = null;
                registered = null;
            } else {
                indexed = null;
                generation = null;
                registered = Collections.newSetFromMap(new IdentityHashMap<>());
                if (snapshot == null) {
                    var ordered = new ArrayList<ICraftingProvider>();
                    for (var provider : view) {
                        registered.add(provider);
                        ordered.add(provider);
                    }
                    snapshot = ordered.iterator();
                } else {
                    view.forEach(registered::add);
                }
            }
        }
    }

    boolean currentGeneration() {
        return indexed == null || indexed.omniDispatch$generation() == generation;
    }

    boolean hasNext() {
        return indexed == null ? snapshot.hasNext() : remaining > 0;
    }

    @Nullable ICraftingProvider next() {
        if (indexed == null) {
            var provider = snapshot.next();
            return registered.contains(provider) ? provider : null;
        }
        var provider = indexed.omniDispatch$get(index);
        if (++index == indexed.omniDispatch$size()) index = 0;
        remaining--;
        return provider;
    }
}
