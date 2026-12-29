package com.atir.molecularmanipulator.starcomputation;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jetbrains.annotations.Nullable;

/** Permanent, server-wide unlocks keyed by the UUID bound through FtbTeamOwnership at placement. */
public final class StarComputationResearchData extends SavedData {
    private static final String DATA_NAME = "molecularmanipulator_star_computation_research";
    private static final String TEAMS_TAG = "teams";
    private static final String TEAM_TAG = "team";
    private static final String MASK_TAG = "unlock_mask";
    private static final String NODES_TAG = "unlocked_nodes";
    /** Never reorder: these names are the ID representation of the five permanent legacy bits. */
    public static final List<Identifier> LEGACY_NODE_IDS = StarComputationRecipes.NODES.stream()
            .map(node -> Identifier.fromNamespaceAndPath("molecularmanipulator", node.id())).toList();
    public static final SavedDataType<StarComputationResearchData> FACTORY = new SavedDataType<>(
            com.atir.molecularmanipulator.MolecularManipulator.id(DATA_NAME), StarComputationResearchData::new,
            CompoundTag.CODEC.xmap(tag -> StarComputationResearchData.load(tag, net.minecraft.core.RegistryAccess.EMPTY),
                    data -> data.save(new CompoundTag(), net.minecraft.core.RegistryAccess.EMPTY)));

    private final Map<UUID, Set<Identifier>> unlocks = new HashMap<>();

    public StarComputationResearchData() {}

    /** Every dimension resolves to the same save; destroying or unloading an engine never removes progress. */
    public static StarComputationResearchData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY);
    }

    /** Null ownership is unresolved, never a shared anonymous team. */
    public int getUnlockMask(@Nullable UUID team) {
        if (team == null) return 0;
        var nodes = unlocks.getOrDefault(team, Set.of());
        int mask = 0;
        for (int index = 0; index < LEGACY_NODE_IDS.size(); index++) {
            if (nodes.contains(LEGACY_NODE_IDS.get(index))) mask |= 1 << index;
        }
        return mask;
    }

    /** Immutable snapshot, including IDs whose data pack is temporarily absent. No anonymous-team grants. */
    public Set<Identifier> getUnlockedNodes(@Nullable UUID team) {
        return team == null ? Set.of() : Set.copyOf(unlocks.getOrDefault(team, Set.of()));
    }

    public boolean isUnlocked(@Nullable UUID team, Identifier id) {
        return team != null && id != null && unlocks.getOrDefault(team, Set.of()).contains(id);
    }

    /** Persistence only: the server purchase entry point must validate and pay before calling this method. */
    public boolean addUnlock(@Nullable UUID team, Identifier id) {
        if (team == null || id == null) return false;
        if (!unlocks.computeIfAbsent(team, ignored -> new HashSet<>()).add(id)) return false;
        setDirty();
        return true;
    }

    /**
     * Record an authorized unlock on the owning server thread. The core owns validation of team membership,
     * prerequisites, structure, entropy and payment; this persistence operation does not charge materials.
     * Returns true only for a newly added bit. Duplicate unlock attempts leave the save unchanged.
     */
    public boolean addUnlock(@Nullable UUID team, int index) {
        if (team == null || index < 0 || index >= StarComputationRecipes.NODES.size()) return false;
        return addUnlock(team, LEGACY_NODE_IDS.get(index));
    }

    /** Import already paid legacy core bits once ownership resolves. Never replaces or revokes other bits. */
    public boolean mergeUnlockMask(@Nullable UUID team, int legacyMask) {
        if (team == null) return false;
        int added = (legacyMask & StarComputationRecipes.ALL_UNLOCKS) & ~getUnlockMask(team);
        if (added == 0) return false;
        var nodes = unlocks.computeIfAbsent(team, ignored -> new HashSet<>());
        for (int index = 0; index < LEGACY_NODE_IDS.size(); index++) {
            if ((added & (1 << index)) != 0) nodes.add(LEGACY_NODE_IDS.get(index));
        }
        setDirty();
        return true;
    }

    public static StarComputationResearchData load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new StarComputationResearchData();
        for (var value : tag.getListOrEmpty(TEAMS_TAG)) {
            var entry = (CompoundTag) value;
            if (!entry.read(TEAM_TAG, net.minecraft.core.UUIDUtil.CODEC).isPresent()) continue;
            var nodes = new HashSet<Identifier>();
            int mask = entry.getIntOr(MASK_TAG, 0) & StarComputationRecipes.ALL_UNLOCKS;
            for (int index = 0; index < LEGACY_NODE_IDS.size(); index++) {
                if ((mask & (1 << index)) != 0) nodes.add(LEGACY_NODE_IDS.get(index));
            }
            for (var valueId : entry.getListOrEmpty(NODES_TAG)) {
                String name = valueId.asString().orElse("");
                if (name.isBlank()) continue;
                var id = Identifier.tryParse(name);
                if (id != null) nodes.add(id);
            }
            if (!nodes.isEmpty()) {
                data.unlocks.computeIfAbsent(entry.read(TEAM_TAG, net.minecraft.core.UUIDUtil.CODEC).orElseThrow(), ignored -> new HashSet<>()).addAll(nodes);
            }
        }
        return data;
    }

    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var teams = new ListTag();
        unlocks.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(unlock -> {
            var entry = new CompoundTag();
            entry.store(TEAM_TAG, net.minecraft.core.UUIDUtil.CODEC, unlock.getKey());
            // Write both representations: older readers still see the five built-in grants.
            entry.putInt(MASK_TAG, getUnlockMask(unlock.getKey()));
            var nodes = new ListTag();
            unlock.getValue().stream().sorted().forEach(id -> nodes.add(StringTag.valueOf(id.toString())));
            entry.put(NODES_TAG, nodes);
            teams.add(entry);
        });
        tag.put(TEAMS_TAG, teams);
        return tag;
    }
}
