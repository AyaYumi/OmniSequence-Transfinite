package com.atir.molecularmanipulator.mixin;

import appeng.api.networking.crafting.ICraftingProvider;
import com.atir.molecularmanipulator.crafting.dispatch.OmniProviderCursor;
import java.util.Iterator;
import java.util.List;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(targets = "appeng.me.service.helpers.NetworkCraftingProviders$CraftingProviderList", remap = false)
public abstract class CraftingProviderListMixin implements OmniProviderCursor.Indexed {
    @Shadow @Final private List<ICraftingProvider> providers;
    @Shadow private Iterator<ICraftingProvider> cycleIterator;
    @Unique private int molecularmanipulator$nextStart;

    @Override public int omniDispatch$size() { return providers.size(); }
    @Override public ICraftingProvider omniDispatch$get(int index) { return providers.get(index); }
    // AE2 replaces this iterator on every add/remove, including multiple changes in a tick.
    @Override public Object omniDispatch$generation() { return cycleIterator; }

    @Override public int omniDispatch$start() {
        int size = providers.size();
        if (molecularmanipulator$nextStart >= size) molecularmanipulator$nextStart = 0;
        return molecularmanipulator$nextStart++;
    }
}
