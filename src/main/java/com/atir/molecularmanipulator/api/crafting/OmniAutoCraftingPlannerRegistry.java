package com.atir.molecularmanipulator.api.crafting;

import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.networking.crafting.ICraftingSimulationRequester;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.helpers.MultiCraftingTracker;
import com.atir.molecularmanipulator.mixin.MultiCraftingTrackerAccessor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Future;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Compatibility bridge for automated AE2 crafting calculations.
 *
 * <p>Consults registered third-party planners first, then routes standard
 * {@link CalculationStrategy#CRAFT_LESS} machine requests through AE2's
 * {@link MultiCraftingTracker} entry point so both service-level planners
 * (e.g. AELIS, Thunderbolt) and tracker-level planners (e.g. NeoECOAE)
 * intercept the calculation without per-mod hardcoding.
 */
public final class OmniAutoCraftingPlannerRegistry {
    private static final Map<String, Entry> ENTRIES = new LinkedHashMap<>();
    private static final ThreadLocal<Boolean> IN_ADAPTER = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private static volatile List<Entry> snapshot = List.of();

    private OmniAutoCraftingPlannerRegistry() {
    }

    /**
     * Registers or replaces an automated crafting planner adapter.
     * Higher priorities are consulted first; the first adapter returning a
     * non-null future handles the request.
     */
    public static synchronized void register(String id, int priority, Planner planner) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Adapter id must not be blank");
        }
        ENTRIES.put(id, new Entry(id, priority, Objects.requireNonNull(planner, "planner")));
        var ordered = new ArrayList<>(ENTRIES.values());
        ordered.sort(Comparator.comparingInt(Entry::priority).reversed()
                .thenComparing(Entry::id));
        snapshot = List.copyOf(ordered);
    }

    public static synchronized void unregister(String id) {
        if (ENTRIES.remove(id) != null) {
            var ordered = new ArrayList<>(ENTRIES.values());
            ordered.sort(Comparator.comparingInt(Entry::priority).reversed()
                    .thenComparing(Entry::id));
            snapshot = List.copyOf(ordered);
        }
    }

    /**
     * Starts an automated crafting calculation through registered adapters,
     * AE2's standard {@link MultiCraftingTracker} callsite, or finally
     * {@link ICraftingService#beginCraftingCalculation}.
     */
    public static @Nullable Future<ICraftingPlan> beginCalculation(
            Level level,
            ICraftingService crafting,
            ICraftingRequester requester,
            IActionSource source,
            AEKey what,
            long amount,
            CalculationStrategy strategy) {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(crafting, "crafting");
        Objects.requireNonNull(requester, "requester");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(what, "what");
        Objects.requireNonNull(strategy, "strategy");

        if (!Boolean.TRUE.equals(IN_ADAPTER.get())) {
            IN_ADAPTER.set(Boolean.TRUE);
            try {
                for (var entry : snapshot) {
                    var planned = entry.planner().begin(level, crafting, requester, source, what, amount, strategy);
                    if (planned != null) {
                        return planned;
                    }
                }
            } finally {
                IN_ADAPTER.remove();
            }
        }

        if (strategy == CalculationStrategy.CRAFT_LESS) {
            var tracked = beginViaMultiCraftingTracker(level, crafting, requester, source, what, amount);
            if (tracked != null) {
                return tracked;
            }
        }

        return crafting.beginCraftingCalculation(level, new ICraftingSimulationRequester() {
            @Override
            public IActionSource getActionSource() {
                return source;
            }

            @Override
            public @Nullable IGridNode getGridNode() {
                var node = requester.getActionableNode();
                return node != null ? node : ICraftingSimulationRequester.super.getGridNode();
            }
        }, what, amount, strategy);
    }

    private static @Nullable Future<ICraftingPlan> beginViaMultiCraftingTracker(
            Level level,
            ICraftingService crafting,
            ICraftingRequester requester,
            IActionSource source,
            AEKey what,
            long amount) {
        var tracker = new MultiCraftingTracker(requester, 1);
        if (!((Object) tracker instanceof MultiCraftingTrackerAccessor accessor)) {
            return null;
        }
        try {
            tracker.handleCrafting(0, what, amount, level, crafting, source);
            var jobs = accessor.molecularmanipulator$getJobs();
            return jobs != null && jobs.length > 0 ? jobs[0] : null;
        } finally {
            accessor.molecularmanipulator$setJobs(null);
        }
    }

    @FunctionalInterface
    public interface Planner {
        /**
         * Returns a calculation future if this planner claims the request, or
         * {@code null} to let subsequent planners and AE2 handle it.
         */
        @Nullable
        Future<ICraftingPlan> begin(
                Level level,
                ICraftingService crafting,
                ICraftingRequester requester,
                IActionSource source,
                AEKey what,
                long amount,
                CalculationStrategy strategy);
    }

    private record Entry(String id, int priority, Planner planner) {
    }
}
