package com.atir.molecularmanipulator.blockentity;

import com.atir.molecularmanipulator.MolecularManipulator;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TagsUpdatedEvent;

/** One controller's authoritative collection snapshot, shared by production and its open menus. */
@EventBusSubscriber(modid = MolecularManipulator.MOD_ID)
public final class SingularityCollectionResources {
    private final SingularityItemBlacklist blacklist = new SingularityItemBlacklist();
    private List<? extends String> tags = List.of();
    private List<Item> items = List.of();

    public List<Item> get(RegistryAccess registries, List<? extends String> tags, List<? extends String> itemBlacklist) {
        return get(registries, tags, itemBlacklist, List.of(), List.of(), List.of());
    }

    public List<Item> get(RegistryAccess registries, List<? extends String> tags, List<? extends String> itemBlacklist,
            List<? extends String> tagBlacklist, List<? extends String> modBlacklist, List<? extends String> regexBlacklist) {
        boolean blacklistChanged = blacklist.refresh(registries, itemBlacklist, tagBlacklist, modBlacklist, regexBlacklist);
        if (blacklistChanged || !this.tags.equals(tags)) {
            var collected = new LinkedHashSet<Item>();
            for (var configured : tags) {
                if (configured == null) continue;
                String text = configured.trim();
                if (text.startsWith("#")) text = text.substring(1);
                var id = ResourceLocation.tryParse(text);
                if (id == null) continue;
                registries.lookupOrThrow(Registries.ITEM).get(TagKey.create(Registries.ITEM, id))
                        .ifPresent(holders -> holders.forEach(holder -> collected.add(holder.value())));
            }
            collected.removeIf(blacklist::matches);
            items = List.copyOf(collected);
            // Copy only on a rebuild. Ordinary reads compare the small config lists, not tag members.
            this.tags = new ArrayList<>(tags);
        }
        return items;
    }

    @SubscribeEvent
    public static void onTagsUpdated(TagsUpdatedEvent event) {
        // The menu receives authoritative server snapshots; remote-client tag notifications
        // must not invalidate caches in an integrated server a second time.
        if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) {
            SingularityItemBlacklist.invalidateTags();
        }
    }
}
