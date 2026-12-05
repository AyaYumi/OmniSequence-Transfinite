package com.atir.molecularmanipulator.mixin;

import appeng.me.service.StorageService;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = StorageService.class, remap = false)
public interface StorageServiceAccessor {
    @Accessor("cachedStacksNeedUpdate")
    boolean molecularmanipulator$willRefreshInventory();
}
