package com.atir.molecularmanipulator.research;

import appeng.api.config.FuzzyMode;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;

/** Index ordinary item/tag costs by item; custom ingredients retain their actual predicate. */
final class ResearchIngredientIndex {
    private final List<MatterResearchRecipe.Cost> costs;
    private final Set<Item> candidateItems = new LinkedHashSet<>();
    private final Map<Item, BitSet> ordinary = new HashMap<>();
    private final List<Integer> custom = new ArrayList<>();
    ResearchIngredientIndex(List<MatterResearchRecipe.Cost> costs) {
        this.costs = costs;
        for (int row = 0; row < costs.size(); row++) {
            Ingredient ingredient = costs.get(row).ingredient();
            boolean testStack = !ingredient.isSimple();
            if (testStack) custom.add(row);
            for (var example : ingredient.getItems()) {
                if (example.isEmpty()) continue;
                var item = example.getItem();
                candidateItems.add(item);
                if (!testStack) ordinary.computeIfAbsent(item, ignored -> new BitSet()).set(row);
            }
        }
    }

    static Map<AEItemKey, Long> candidateStock(KeyCounter inventory, List<ResearchIngredientIndex> requirements) {
        var items = new LinkedHashSet<Item>();
        for (var matcher : requirements) items.addAll(matcher.candidateItems);
        var stock = new LinkedHashMap<AEItemKey, Long>();
        // Forge custom predicates can accept items absent from their display examples.
        if (requirements.stream().anyMatch(matcher -> !matcher.custom.isEmpty())) {
            for (var entry : inventory) {
                if (entry.getKey() instanceof AEItemKey key && entry.getLongValue() > 0
                        && requirements.stream().anyMatch(matcher -> matcher.accepts(key))) {
                    stock.put(key, entry.getLongValue());
                }
            }
            return stock;
        }
        for (var item : items) {
            var template = AEItemKey.of(item);
            if (template == null) continue;
            for (var entry : inventory.findFuzzy(template, FuzzyMode.IGNORE_ALL)) {
                if (entry.getKey() instanceof AEItemKey key && entry.getLongValue() > 0) {
                    stock.put(key, entry.getLongValue());
                }
            }
        }
        return stock;
    }

    static Map<Item, List<AEItemKey>> indexStock(Map<AEItemKey, Long> stock) {
        var indexed = new HashMap<Item, List<AEItemKey>>();
        stock.forEach((key, amount) -> { if (amount > 0) indexed.computeIfAbsent(key.getItem(), ignored -> new ArrayList<>()).add(key); });
        return indexed;
    }
    Map<AEItemKey, BitSet> matches(Map<AEItemKey, Long> stock, Map<Item, List<AEItemKey>> indexed) {
        if (!custom.isEmpty()) return matches(stock);
        var result = new LinkedHashMap<AEItemKey, BitSet>();
        for (var item : candidateItems) {
            for (var key : indexed.getOrDefault(item, List.of())) {
                if (stock.getOrDefault(key, 0L) > 0) addMatches(result, key);
            }
        }
        return result;
    }
    Map<AEItemKey, BitSet> matches(Map<AEItemKey, Long> stock) {
        var result = new LinkedHashMap<AEItemKey, BitSet>();
        for (var entry : stock.entrySet()) {
            if (entry.getValue() > 0) addMatches(result, entry.getKey());
        }
        return result;
    }

    private boolean accepts(AEItemKey key) {
        if (ordinary.containsKey(key.getItem())) return true;
        var stack = key.toStack();
        for (int row : custom) if (costs.get(row).ingredient().test(stack)) return true;
        return false;
    }

    private void addMatches(Map<AEItemKey, BitSet> result, AEItemKey key) {
        var rows = ordinary.get(key.getItem());
        if (custom.isEmpty()) {
            if (rows != null) result.put(key, rows);
            return;
        }
        var accepted = rows == null ? new BitSet() : (BitSet) rows.clone();
        var stack = key.toStack();
        for (int row : custom) if (costs.get(row).ingredient().test(stack)) accepted.set(row);
        if (!accepted.isEmpty()) result.put(key, accepted);
    }
}
