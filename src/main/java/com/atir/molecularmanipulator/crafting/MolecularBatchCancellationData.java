package com.atir.molecularmanipulator.crafting;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Persistent cancellation tombstones. They intentionally outlive unloaded
 * providers so a canceled CPU job cannot resume after a server restart.
 */
public final class MolecularBatchCancellationData extends SavedData {
    private static final String DATA_NAME =
            "molecularmanipulator_reusable_batch_cancellations";
    private static final String ENTRIES_TAG = "entries";
    private static final String ID_TAG = "id";
    private static final SavedDataType<MolecularBatchCancellationData> FACTORY = new SavedDataType<>(
            com.atir.molecularmanipulator.MolecularManipulator.id(DATA_NAME), MolecularBatchCancellationData::new,
            CompoundTag.CODEC.xmap(tag -> MolecularBatchCancellationData.load(tag, net.minecraft.core.RegistryAccess.EMPTY),
                    data -> data.save(new CompoundTag(), net.minecraft.core.RegistryAccess.EMPTY)));

    private final Set<UUID> canceledCrafts = new HashSet<>();
    private Object revision = new Object();

    /** A new data instance or any change invalidates providers, even within the same tick. */
    public static Object revision(Level level) {
        return level instanceof ServerLevel server ? get(server).revision : null;
    }

    public static void markCanceled(Level level, UUID craftingId) {
        if (level instanceof ServerLevel serverLevel && craftingId != null) {
            var data = get(serverLevel);
            if (data.canceledCrafts.add(craftingId)) {
                data.revision = new Object();
                data.setDirty();
            }
        }
    }

    /** Explicitly resumes a persisted CPU job before its providers load. */
    public static void resumePersisted(Level level, UUID craftingId) {
        if (level instanceof ServerLevel serverLevel && craftingId != null) {
            var data = get(serverLevel);
            if (data.canceledCrafts.remove(craftingId)) {
                data.revision = new Object();
                data.setDirty();
            }
        }
    }

    public static boolean isCanceled(Level level, UUID craftingId) {
        return level instanceof ServerLevel serverLevel
                && craftingId != null
                && get(serverLevel).canceledCrafts.contains(craftingId);
    }

    private static MolecularBatchCancellationData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage()
                .computeIfAbsent(FACTORY);
    }

    private static MolecularBatchCancellationData load(CompoundTag tag,
            HolderLookup.Provider registries) {
        var data = new MolecularBatchCancellationData();
        var entries = tag.getListOrEmpty(ENTRIES_TAG);
        for (var entry : entries) {
            var compound = (CompoundTag) entry;
            if (compound.read(ID_TAG, net.minecraft.core.UUIDUtil.CODEC).isPresent()) {
                data.canceledCrafts.add(compound.read(ID_TAG, net.minecraft.core.UUIDUtil.CODEC).orElseThrow());
            }
        }
        return data;
    }

    public CompoundTag save(CompoundTag tag,
            HolderLookup.Provider registries) {
        var entries = new ListTag();
        for (var craftingId : canceledCrafts) {
            var entry = new CompoundTag();
            entry.store(ID_TAG, net.minecraft.core.UUIDUtil.CODEC, craftingId);
            entries.add(entry);
        }
        tag.put(ENTRIES_TAG, entries);
        return tag;
    }
}
