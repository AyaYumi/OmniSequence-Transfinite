package com.atir.molecularmanipulator.starcomputation;

import com.atir.molecularmanipulator.diagnostics.RateLimitedLog;
import com.atir.molecularmanipulator.crafting.PatternRecipeReloads;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.RecipeAccess;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** Reload-aware node directory, shared by purchases and recipe-lock rule validation. Never contains team progress. */
public final class StarResearchNodes {
    private static final Map<Identifier, StarResearchNodeRecipe> FALLBACKS = fallbacks();
    private static final Map<RecipeAccess, Cached> CACHE = new WeakHashMap<>();

    private StarResearchNodes() {}

    /** Includes the material fallback, overridden by a data-pack recipe with the exact same holder ID. */
    public static Map<Identifier, StarResearchNodeRecipe> nodes(Level level) {
        return catalog(level).nodes();
    }

    public static Catalog catalog(Level level) {
        return catalog(level.recipeAccess(), PatternRecipeReloads.generation());
    }

    /** Unknown IDs and invalid graphs fail closed, even when an absent prerequisite was previously purchased. */
    @Nullable
    public static String validationError(Level level, Identifier id) {
        return catalog(level).error(id);
    }

    public record Catalog(Map<Identifier, StarResearchNodeRecipe> nodes, Map<Identifier, String> errors) {
        public Catalog {
            nodes = Collections.unmodifiableMap(new LinkedHashMap<>(nodes));
            errors = Collections.unmodifiableMap(new LinkedHashMap<>(errors));
        }

        @Nullable public String error(Identifier id) {
            return nodes.containsKey(id) ? errors.get(id) : "Unknown research node: " + id;
        }

        /** The supplied set MUST be the owning team's permanent progress, not network-borrowed authorization. */
        public boolean canUnlock(Identifier id, int actualLevel, Set<Identifier> permanentUnlocks) {
            if (error(id) != null || permanentUnlocks.contains(id)) return false;
            var recipe = nodes.get(id);
            return actualLevel >= recipe.requiredLevel() && permanentUnlocks.containsAll(recipe.prerequisites());
        }
    }

    private record Cached(long generation, java.util.Collection<net.minecraft.world.item.crafting.RecipeHolder<?>> source,
                          Catalog catalog) {}

    // Package-private boundary lets tests model same-manager reloads without constructing a Level or a mod event bus.
    static synchronized Catalog catalog(RecipeAccess manager, long generation) {
        var source = PatternRecipeReloads.definitions(manager);
        var cached = CACHE.get(manager);
        if (cached != null && cached.generation() == generation && cached.source() == source) return cached.catalog();
        var overrides = new LinkedHashMap<Identifier, StarResearchNodeRecipe>();
        for (var holder : source) {
            if (holder.value() instanceof StarResearchNodeRecipe recipe) overrides.put(holder.id().identifier(), recipe);
        }
        var catalog = build(overrides);
        var errors = catalog.errors();
        if (!errors.isEmpty()) {
            RateLimitedLog.warn("{} star research nodes cannot be purchased. Examples: {}", errors.size(),
                    errors.entrySet().stream().limit(3).toList());
        }
        CACHE.put(manager, new Cached(generation, source, catalog));
        return catalog;
    }

    /** Pure validation. Iterative topological traversal has no arbitrary five/32-node limit or recursion-depth cap. */
    static Catalog build(Map<Identifier, StarResearchNodeRecipe> overrides) {
        var nodes = new LinkedHashMap<>(FALLBACKS);
        overrides.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(entry -> nodes.put(entry.getKey(), entry.getValue()));
        var errors = new LinkedHashMap<Identifier, String>();
        var remaining = new HashMap<Identifier, Integer>();
        var dependents = new HashMap<Identifier, List<Identifier>>();
        var ready = new ArrayDeque<Identifier>();
        nodes.forEach((id, recipe) -> {
            String error = recipe.error();
            if (error != null) errors.put(id, error);
            int count = 0;
            for (var prerequisite : new LinkedHashSet<>(recipe.prerequisites())) {
                if (!nodes.containsKey(prerequisite)) {
                    errors.putIfAbsent(id, "Missing prerequisite: " + prerequisite);
                } else {
                    count++;
                    dependents.computeIfAbsent(prerequisite, ignored -> new ArrayList<>()).add(id);
                }
            }
            remaining.put(id, count);
            if (count == 0) ready.addLast(id);
        });
        while (!ready.isEmpty()) {
            var id = ready.removeFirst();
            for (var dependent : dependents.getOrDefault(id, List.of())) {
                if (errors.containsKey(id)) errors.putIfAbsent(dependent, "Invalid prerequisite: " + id);
                int count = remaining.compute(dependent, (ignored, previous) -> previous - 1);
                if (count == 0) ready.addLast(dependent);
            }
        }
        remaining.forEach((id, count) -> {
            if (count > 0) errors.putIfAbsent(id, "Cyclic prerequisites (or depends on a cycle)");
        });
        return new Catalog(nodes, errors);
    }

    private static Map<Identifier, StarResearchNodeRecipe> fallbacks() {
        // Material remains permanent legacy bit 1, even though it is now the first (and only default) menu entry.
        // The other four IDs/bits remain save compatibility data, not registered research definitions.
        var material = StarComputationRecipes.NODES.get(1);
        return Map.of(StarComputationResearchData.LEGACY_NODE_IDS.get(1),
                new StarResearchNodeRecipe(material.translationKey(), 3, material.informationCost(), List.of()));
    }
}
