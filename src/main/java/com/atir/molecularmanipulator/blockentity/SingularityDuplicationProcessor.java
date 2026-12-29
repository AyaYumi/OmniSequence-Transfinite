package com.atir.molecularmanipulator.blockentity;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import com.atir.molecularmanipulator.config.ModConfig;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Copies one sample item for one bucket, retaining any interrupted output or fluid refund. */
public final class SingularityDuplicationProcessor {
    public static final int MATTER_PER_ITEM = AEFluidKey.AMOUNT_BUCKET;
    private static final RegistryAccess ITEM_REGISTRY_ACCESS =
            RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    private final Runnable saveChanges;
    private final SingularityItemBlacklist blacklist = new SingularityItemBlacklist();
    private ItemStack pendingOutput = ItemStack.EMPTY;
    private int pendingRefund;

    public SingularityDuplicationProcessor(Runnable saveChanges) {
        this.saveChanges = saveChanges;
    }

    /** Flush already owned contents before applying the current rules to a new copy. */
    public void tick(MEStorage storage, AEFluidKey matter, IActionSource source, ItemStack sample) {
        if (!flush(storage, matter, source) || sample.isEmpty() || isBlocked(sample)) return;
        var output = AEItemKey.of(sample);
        if (storage.insert(output, 1, Actionable.SIMULATE, source) < 1) return;
        if (storage.extract(matter, MATTER_PER_ITEM, Actionable.SIMULATE, source) < MATTER_PER_ITEM) return;

        long extracted = storage.extract(matter, MATTER_PER_ITEM, Actionable.MODULATE, source);
        if (extracted < MATTER_PER_ITEM) {
            // Storage-bus inventories can change between simulation and extraction.
            // Retain an unaccepted refund instead of spending part of a bucket.
            pendingRefund = (int) extracted;
            if (pendingRefund > 0) {
                saveChanges.run();
                flush(storage, matter, source);
            }
            return;
        }
        pendingOutput = sample.copyWithCount(1);
        saveChanges.run();
        flush(storage, matter, source);
    }

    private boolean isBlocked(ItemStack sample) {
        if (!sample.isComponentsPatchEmpty() && configuredOrDefault(ModConfig.SINGULARITY_DUPLICATION_BLOCK_NBT_ITEMS)) {
            return true;
        }
        blacklist.refresh(ITEM_REGISTRY_ACCESS, ModConfig.SINGULARITY_DUPLICATION_ITEM_BLACKLIST.get(),
                configuredOrDefault(ModConfig.SINGULARITY_DUPLICATION_TAG_BLACKLIST),
                configuredOrDefault(ModConfig.SINGULARITY_DUPLICATION_MOD_BLACKLIST),
                configuredOrDefault(ModConfig.SINGULARITY_DUPLICATION_REGEX_BLACKLIST));
        return blacklist.matches(sample.getItem());
    }

    private static <T> T configuredOrDefault(ModConfigSpec.ConfigValue<T> option) {
        try {
            return option.get();
        } catch (IllegalStateException unloaded) {
            return option.getDefault();
        }
    }

    private boolean flush(MEStorage storage, AEFluidKey matter, IActionSource source) {
        if (pendingRefund > 0) {
            int inserted = (int) storage.insert(matter, pendingRefund, Actionable.MODULATE, source);
            if (inserted > 0) {
                pendingRefund -= inserted;
                saveChanges.run();
            }
            if (pendingRefund > 0) return false;
        }
        if (!pendingOutput.isEmpty()) {
            int inserted = (int) storage.insert(AEItemKey.of(pendingOutput), pendingOutput.getCount(), Actionable.MODULATE, source);
            if (inserted > 0) {
                pendingOutput.shrink(inserted);
                saveChanges.run();
            }
            if (!pendingOutput.isEmpty()) return false;
        }
        return true;
    }

    public boolean hasContents() {
        return pendingRefund > 0 || !pendingOutput.isEmpty();
    }

    public CompoundTag save(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        tag.putInt("refund", pendingRefund);
        tag.put("output", MachineData.saveStack(registries, pendingOutput));
        return tag;
    }

    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        pendingRefund = Math.clamp(tag.getIntOr("refund", 0), 0, MATTER_PER_ITEM - 1);
        pendingOutput = MachineData.loadStack(registries, tag.getCompoundOrEmpty("output"));
    }

    public void clear() {
        pendingOutput = ItemStack.EMPTY;
        pendingRefund = 0;
    }
}
