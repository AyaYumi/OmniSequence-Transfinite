package com.atir.molecularmanipulator.research;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Pure-AE2 pattern-graph analysis that computes the minimum startup seed to
 * retain in ME storage when research ordering requests items produced only by
 * strictly growing cyclic recipes (e.g. {@code 1 X + dust -> 2 X} or
 * {@code 1 A -> 1 B, 1 B -> 2 A}).
 *
 * <p>Conserving/compacting cycles (e.g. {@code 9 Ingot <-> 1 Block}) and cycles
 * with an external acyclic bootstrap recipe return {@code 0}.
 */
public final class ResearchCycleSeedFloors {
    private static final int MAX_GRAPH_NODES = 128;
    private static final int MAX_CYCLE_DEPTH = 12;
    private static final int MAX_CYCLE_STEPS = 256;

    private ResearchCycleSeedFloors() {
    }

    /** Returns the minimum seed count to keep in ME storage for {@code target}, or {@code 0}. */
    public static long seedFloor(ICraftingService crafting, AEKey target) {
        if (crafting == null || target == null) {
            return 0L;
        }
        return seedFloor(crafting::getCraftingFor, target);
    }

    static long seedFloor(Function<AEKey, Collection<IPatternDetails>> lookup, AEKey target) {
        if (lookup == null || target == null) {
            return 0L;
        }
        var direct = safePatterns(lookup, target);
        if (direct.isEmpty()) {
            return 0L;
        }

        // Other required inputs may consume target too, even when every producer requires it directly.
        var patternsByKey = new LinkedHashMap<AEKey, List<IPatternDetails>>();
        var adjacency = new LinkedHashMap<AEKey, Set<AEKey>>();
        var queue = new ArrayDeque<AEKey>();
        patternsByKey.put(target, direct);
        queue.add(target);

        while (!queue.isEmpty()) {
            var current = queue.remove();
            var producers = patternsByKey.get(current);
            var deps = new LinkedHashSet<AEKey>();
            adjacency.put(current, deps);
            for (var pattern : producers) {
                if (grossOutput(pattern, current).signum() <= 0) {
                    continue;
                }
                for (var input : pattern.getInputs()) {
                    if (input == null || input.getMultiplier() <= 0) {
                        continue;
                    }
                    var possible = input.getPossibleInputs();
                    if (possible == null) {
                        continue;
                    }
                    for (var stack : possible) {
                        if (stack == null || stack.what() == null || stack.amount() <= 0) {
                            continue;
                        }
                        var dep = stack.what();
                        if (patternsByKey.containsKey(dep)) {
                            deps.add(dep);
                        } else if (patternsByKey.size() < MAX_GRAPH_NODES) {
                            var depPatterns = safePatterns(lookup, dep);
                            if (!depPatterns.isEmpty()) {
                                patternsByKey.put(dep, depPatterns);
                                deps.add(dep);
                                queue.add(dep);
                            }
                        }
                    }
                }
            }
        }

        var scc = targetScc(target, adjacency);
        if (scc.isEmpty()) {
            return 0L;
        }
        boolean hasSelfEdge = adjacency.getOrDefault(target, Set.of()).contains(target);
        if (scc.size() == 1 && !hasSelfEdge) {
            return 0L;
        }

        // Remove only keys that can actually be supplied without a seed. An external
        // source of B in A + B -> 3A does not bootstrap A.
        boolean changed;
        do {
            changed = scc.removeIf(key -> patternsByKey.get(key).stream().anyMatch(pattern ->
                    grossOutput(pattern, key).signum() > 0 && isExternalBootstrap(pattern, scc)));
            if (!scc.contains(target)) {
                return 0L;
            }
        } while (changed);
        var search = new SeedSearch(target, scc, patternsByKey);
        search.choose(target);
        return search.best == null ? 0L : clampLong(search.best);
    }

    private static List<IPatternDetails> safePatterns(
            Function<AEKey, Collection<IPatternDetails>> lookup, AEKey key) {
        var raw = lookup.apply(key);
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        var result = new ArrayList<IPatternDetails>(raw.size());
        for (var pattern : raw) {
            if (pattern != null && pattern.getInputs() != null && pattern.getOutputs() != null) {
                result.add(pattern);
            }
        }
        return result;
    }

    /** True if every input slot of {@code pattern} has at least one valid option outside {@code scc}. */
    private static boolean isExternalBootstrap(IPatternDetails pattern, Set<AEKey> scc) {
        for (var input : pattern.getInputs()) {
            if (input == null || input.getMultiplier() <= 0) {
                continue;
            }
            var possible = input.getPossibleInputs();
            if (possible == null || possible.length == 0) {
                continue;
            }
            boolean hasOutsideOption = false;
            for (var stack : possible) {
                if (stack != null && stack.what() != null && stack.amount() > 0 && !scc.contains(stack.what())) {
                    hasOutsideOption = true;
                    break;
                }
            }
            if (!hasOutsideOption) {
                return false;
            }
        }
        return true;
    }

    private static Set<AEKey> targetScc(AEKey target, Map<AEKey, Set<AEKey>> adjacency) {
        var indexMap = new HashMap<AEKey, Integer>();
        var lowLink = new HashMap<AEKey, Integer>();
        var onStack = new HashSet<AEKey>();
        var stack = new ArrayDeque<AEKey>();
        int[] nextIndex = {0};
        @SuppressWarnings("unchecked")
        Set<AEKey>[] found = new Set[1];

        // Iterative Tarjan DFS from target to avoid deep call stacks on pathological networks.
        var frames = new ArrayDeque<TarjanFrame>();
        indexMap.put(target, nextIndex[0]);
        lowLink.put(target, nextIndex[0]++);
        stack.push(target);
        onStack.add(target);
        frames.push(new TarjanFrame(target, adjacency.getOrDefault(target, Set.of()).iterator()));

        while (!frames.isEmpty() && found[0] == null) {
            var frame = frames.peek();
            if (frame.edges.hasNext()) {
                var next = frame.edges.next();
                if (!indexMap.containsKey(next)) {
                    indexMap.put(next, nextIndex[0]);
                    lowLink.put(next, nextIndex[0]++);
                    stack.push(next);
                    onStack.add(next);
                    frames.push(new TarjanFrame(next, adjacency.getOrDefault(next, Set.of()).iterator()));
                } else if (onStack.contains(next)) {
                    lowLink.put(frame.node, Math.min(lowLink.get(frame.node), indexMap.get(next)));
                }
            } else {
                frames.pop();
                var node = frame.node;
                if (!frames.isEmpty()) {
                    var parent = frames.peek().node;
                    lowLink.put(parent, Math.min(lowLink.get(parent), lowLink.get(node)));
                }
                if (lowLink.get(node).equals(indexMap.get(node))) {
                    var component = new LinkedHashSet<AEKey>();
                    while (true) {
                        var member = stack.pop();
                        onStack.remove(member);
                        component.add(member);
                        if (member.equals(node)) {
                            break;
                        }
                    }
                    if (component.contains(target)) {
                        found[0] = component;
                    }
                }
            }
        }
        return found[0] == null ? Set.of() : found[0];
    }

    private record Recipe(Map<AEKey, BigInteger> inputs, BigInteger output) {}

    // Slots are conjunctive, but the possible inputs within a slot are alternatives.
    private static List<Recipe> recipeVariants(IPatternDetails pattern, AEKey produced,
            BigInteger output, Set<AEKey> scc, int limit) {
        List<Recipe> variants = List.of(new Recipe(Map.of(), output));
        for (var input : pattern.getInputs()) {
            if (input == null || input.getMultiplier() <= 0) continue;
            var possible = input.getPossibleInputs();
            if (possible == null || possible.length == 0) continue;
            var options = new LinkedHashMap<AEKey, BigInteger>();
            for (var stack : possible) {
                if (stack == null || stack.what() == null || stack.amount() <= 0) continue;
                if (!scc.contains(stack.what())) {
                    options.clear();
                    break;
                }
                var amount = BigInteger.valueOf(stack.amount()).multiply(BigInteger.valueOf(input.getMultiplier()));
                options.merge(stack.what(), amount, BigInteger::min);
            }
            if (options.isEmpty()) continue;
            var next = new ArrayList<Recipe>();
            for (var variant : variants) {
                for (var option : options.entrySet()) {
                    var inputs = new LinkedHashMap<>(variant.inputs);
                    inputs.merge(option.getKey(), option.getValue(), BigInteger::add);
                    var out = variant.output;
                    if (produced.equals(option.getKey()) && produced.equals(input.getRemainingKey(produced))) {
                        out = out.add(option.getValue());
                    }
                    next.add(new Recipe(inputs, out));
                    if (next.size() >= limit) break;
                }
                if (next.size() >= limit) break;
            }
            variants = next;
        }
        return variants;
    }

    private static final class SeedSearch {
        private final AEKey target;
        private final Set<AEKey> scc;
        private final Map<AEKey, List<IPatternDetails>> patterns;
        private final Map<AEKey, List<Recipe>> recipes = new HashMap<>();
        private final Map<AEKey, Recipe> plan = new LinkedHashMap<>();
        private int remaining = MAX_CYCLE_STEPS;
        private BigInteger best;

        SeedSearch(AEKey target, Set<AEKey> scc, Map<AEKey, List<IPatternDetails>> patterns) {
            this.target = target;
            this.scc = scc;
            this.patterns = patterns;
        }

        private List<Recipe> choices(AEKey key) {
            var choices = new ArrayList<Recipe>();
            for (var pattern : patterns.get(key)) {
                var output = grossOutput(pattern, key);
                if (output.signum() > 0) {
                    choices.addAll(recipeVariants(pattern, key, output, scc, remaining - choices.size()));
                }
                if (choices.size() >= remaining) break;
            }
            return choices;
        }

        void choose(AEKey key) {
            if (plan.size() >= MAX_CYCLE_DEPTH || remaining <= 0) return;
            for (var recipe : recipes.computeIfAbsent(key, this::choices)) {
                if (remaining <= 0 || BigInteger.ONE.equals(best)) return;
                remaining--;
                plan.put(key, recipe);
                var missing = missingInput();
                if (missing == null) evaluate();
                else choose(missing);
                plan.remove(key);
            }
        }

        private AEKey missingInput() {
            for (var recipe : plan.values()) {
                for (var key : recipe.inputs.keySet()) {
                    if (!plan.containsKey(key)) return key;
                }
            }
            return null;
        }

        private void evaluate() {
            var root = plan.get(target);
            var startup = new HashMap<>(root.inputs);
            var steady = new HashMap<>(root.inputs);
            var output = root.output;
            var pending = new LinkedHashSet<>(plan.keySet());
            pending.remove(target);
            while (!pending.isEmpty()) {
                // Expand a material only after every consumer contributed its demand.
                var consumed = new HashSet<AEKey>();
                for (var key : pending) consumed.addAll(plan.get(key).inputs.keySet());
                var key = pending.stream().filter(k -> !consumed.contains(k)).findFirst().orElse(null);
                if (key == null) return; // A separate cycle cannot start from target alone.
                pending.remove(key);
                var recipe = plan.get(key);
                var batches = ceilDiv(startup.remove(key), recipe.output);
                // Keep the long-run balance exact by scaling all quantities to whole batches.
                var demand = steady.remove(key);
                var gcd = demand.gcd(recipe.output);
                var scale = recipe.output.divide(gcd);
                var runs = demand.divide(gcd);
                output = output.multiply(scale);
                steady.replaceAll((k, amount) -> amount.multiply(scale));
                for (var input : recipe.inputs.entrySet()) {
                    startup.merge(input.getKey(), batches.multiply(input.getValue()), BigInteger::add);
                    steady.merge(input.getKey(), runs.multiply(input.getValue()), BigInteger::add);
                }
            }
            var seed = startup.get(target);
            if (seed != null && output.compareTo(steady.get(target)) > 0) {
                best = best == null ? seed : best.min(seed);
            }
        }
    }

    private static BigInteger ceilDiv(BigInteger numerator, BigInteger denominator) {
        var qr = numerator.divideAndRemainder(denominator);
        return qr[1].signum() > 0 ? qr[0].add(BigInteger.ONE) : qr[0];
    }

    private static BigInteger grossOutput(IPatternDetails pattern, AEKey key) {
        var total = BigInteger.ZERO;
        for (GenericStack stack : pattern.getOutputs()) {
            if (stack != null && key.equals(stack.what()) && stack.amount() > 0) {
                total = total.add(BigInteger.valueOf(stack.amount()));
            }
        }
        return total;
    }

    private static long clampLong(BigInteger value) {
        if (value.signum() <= 0) {
            return 0L;
        }
        var max = BigInteger.valueOf(Long.MAX_VALUE);
        return value.compareTo(max) >= 0 ? Long.MAX_VALUE : value.longValueExact();
    }

    private static final class TarjanFrame {
        final AEKey node;
        final java.util.Iterator<AEKey> edges;

        TarjanFrame(AEKey node, java.util.Iterator<AEKey> edges) {
            this.node = node;
            this.edges = edges;
        }
    }
}
