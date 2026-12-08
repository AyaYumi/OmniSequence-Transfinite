---
navigation:
  parent: items-blocks-machines/event_horizon_singularity_hub.md
  title: "Singularity Resource Collection"
  icon: minecraft:raw_iron
  position: 0
---

# Singularity Resource Collection

The hub produces every item in its resource list simultaneously. Defaults include raw ores and logs; modpacks can configure other resources.

<ItemGrid>
<ItemIcon id="minecraft:raw_iron" />
<ItemIcon id="minecraft:raw_copper" />
<ItemIcon id="minecraft:raw_gold" />
<ItemIcon id="minecraft:oak_log" />
<ItemIcon id="minecraft:spruce_log" />
<ItemIcon id="minecraft:birch_log" />
<ItemIcon id="minecraft:crimson_stem" />
<ItemIcon id="minecraft:warped_stem" />
</ItemGrid>

## Starting collection

1. Form an [Event Horizon Singularity Hub](event_horizon_singularity_hub.md) or connect a [Compact Hub](compact_singularity_hub.md).
2. Open **Resource Collection** and review the complete current list.
3. Provide ME storage for its items and select **Start Collection**.
4. Multiblock collection starts after 40 ticks and does not depend on motion: it works with motion stopped, paused or docking. Products enter the connected ME network automatically.

By default, each resource produces **1000 items every 20 ticks**, about one second at normal TPS. An item matching multiple tags appears only once. There is no need to switch collection targets.

The page uses the server's effective resource list, batch size and interval, including on dedicated-server clients; the client's local config does not determine production. Select **Guide** to open this page from the controller.

## Resource list

The server configuration's **Singularity Hub → Resource Collection** group controls resource tags, quantities, intervals and the blacklist.

| Setting | Default or example |
| --- | --- |
| Item tags | #forge:raw_materials, #c:raw_ores, #c:raw_materials, #minecraft:raw_ores, #minecraft:logs, #c:logs |
| Additional tag example | #minecraft:planks to produce planks |
| Item blacklist (`item_blacklist`) | Exact item IDs such as `minecraft:raw_iron` |
| Tag blacklist (`tag_blacklist`) | Item tags (optional `#`), such as `#forge:logs` |
| Mod blacklist (`mod_blacklist`) | Mod IDs (namespaces), such as `kubejs` |
| Regex blacklist (`regex_blacklist`) | Java regexes matched against registry IDs (`namespace:path`), such as `.*infinity.*` |
| Items per resource per cycle (`batch_size`) | 1000 |
| Ticks between cycles (`interval_ticks`) | 20 |

These settings apply to resource collection. [Sample copying](singularity_matter_duplication.md) has a separate limit of one item per tick. Changing the collection interval while running starts a fresh cycle; missed cycles are not replayed.

Only tag members present in the pack enter the list. Blacklisted items are neither displayed nor produced. The page's list shows the current resources; the icons above are common examples.

## Stopping and waiting

Select **Stop Collection** to stop collection output without changing motion. An offline network, incomplete structure or insufficient storage makes the device wait for operating conditions to recover. Products do not spill into the world when storage is full.
