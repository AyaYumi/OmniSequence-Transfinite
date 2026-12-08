package com.atir.molecularmanipulator.blockentity;

import com.atir.molecularmanipulator.diagnostics.RateLimitedLog;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/** Caches parsed rules and per-item matches for one set of singularity blacklist options. */
final class SingularityItemBlacklist {
    private static final AtomicLong TAG_GENERATION = new AtomicLong();
    private RegistryAccess registries;
    private long tagGeneration = -1;
    private List<?> itemEntries = List.of();
    private List<?> tagEntries = List.of();
    private List<?> modEntries = List.of();
    private List<?> regexEntries = List.of();
    private Set<ResourceLocation> itemIds = Set.of();
    private Set<Item> taggedItems = Set.of();
    private Set<String> namespaces = Set.of();
    private List<Pattern> patterns = List.of();
    private final Map<Item, Boolean> matches = new IdentityHashMap<>();

    static void invalidateTags() {
        TAG_GENERATION.incrementAndGet();
    }

    boolean refresh(RegistryAccess registries, List<?> items, List<?> tags, List<?> mods, List<?> regexes) {
        long generation = TAG_GENERATION.get();
        if (this.registries == registries && tagGeneration == generation && itemEntries.equals(items)
                && tagEntries.equals(tags) && modEntries.equals(mods) && regexEntries.equals(regexes)) {
            return false;
        }

        itemIds = parseItemIds(items);
        taggedItems = resolveTags(registries, tags);
        namespaces = parseNamespaces(mods);
        patterns = compilePatterns(regexes);
        matches.clear();
        this.registries = registries;
        tagGeneration = generation;
        itemEntries = new ArrayList<>(items);
        tagEntries = new ArrayList<>(tags);
        modEntries = new ArrayList<>(mods);
        regexEntries = new ArrayList<>(regexes);
        return true;
    }

    boolean matches(Item item) {
        if (itemIds.isEmpty() && taggedItems.isEmpty() && namespaces.isEmpty() && patterns.isEmpty()) return false;
        return matches.computeIfAbsent(item, this::matchesRules);
    }

    private boolean matchesRules(Item item) {
        if (taggedItems.contains(item)) return true;
        var id = BuiltInRegistries.ITEM.getKey(item);
        if (itemIds.contains(id) || namespaces.contains(id.getNamespace())) return true;
        if (patterns.isEmpty()) return false;
        String itemId = id.toString();
        for (var pattern : patterns) {
            if (pattern.matcher(itemId).find()) return true;
        }
        return false;
    }

    private static Set<ResourceLocation> parseItemIds(List<?> entries) {
        var ids = new HashSet<ResourceLocation>();
        for (var entry : entries) {
            String text = entry instanceof String string ? string.trim() : "";
            var id = text.contains(":") ? ResourceLocation.tryParse(text) : null;
            if (id == null || id.getPath().isEmpty()) {
                warnInvalid("item_blacklist", entry);
                continue;
            }
            ids.add(id);
        }
        return ids;
    }

    private static Set<Item> resolveTags(RegistryAccess registries, List<?> entries) {
        if (entries.isEmpty()) return Set.of();
        var lookup = registries.lookupOrThrow(Registries.ITEM);
        var items = new HashSet<Item>();
        for (var entry : entries) {
            String text = entry instanceof String string ? string.trim() : "";
            if (text.startsWith("#")) text = text.substring(1);
            var id = ResourceLocation.tryParse(text);
            if (id == null || id.getPath().isEmpty()) {
                warnInvalid("tag_blacklist", entry);
                continue;
            }
            lookup.get(TagKey.create(Registries.ITEM, id))
                    .ifPresent(holders -> holders.forEach(holder -> items.add(holder.value())));
        }
        return items;
    }

    private static Set<String> parseNamespaces(List<?> entries) {
        var result = new HashSet<String>();
        for (var entry : entries) {
            String namespace = entry instanceof String string ? string.trim() : "";
            if (namespace.isEmpty() || ResourceLocation.tryBuild(namespace, "item") == null) {
                warnInvalid("mod_blacklist", entry);
                continue;
            }
            result.add(namespace);
        }
        return result;
    }

    private static List<Pattern> compilePatterns(List<?> entries) {
        var result = new ArrayList<Pattern>();
        for (var entry : entries) {
            if (!(entry instanceof String regex) || regex.isBlank()) {
                warnInvalid("regex_blacklist", entry);
                continue;
            }
            try {
                result.add(Pattern.compile(regex));
            } catch (PatternSyntaxException exception) {
                warnInvalid("regex_blacklist", entry);
            }
        }
        return result;
    }

    private static void warnInvalid(String option, Object entry) {
        RateLimitedLog.warn("Ignoring invalid singularity {} entry: {}", option, entry);
    }
}
