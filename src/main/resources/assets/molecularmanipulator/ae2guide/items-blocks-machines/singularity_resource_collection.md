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

By default, the hub produces **1,000 of each listed item every 20 ticks** (about one second). Each item counts once. You do not need to switch targets. Select **Guide** on the controller to open this page.

## Available resources

The default list includes raw ores and logs. Check the controller's **Resource Collection** tab for the exact items, quantities, and time between collections. The server can add resources such as planks or exclude specific items. Excluded items do not appear in the list.

Changing the interval restarts the timer. The hub does not make up missed collections. These settings do not affect [sample copying](singularity_matter_duplication.md), which is limited to one copy per tick.

## Stopping and waiting

Select **Stop Collection** to stop collection output without changing motion. An offline network, incomplete structure or insufficient storage makes the device wait for operating conditions to recover. Products do not spill into the world when storage is full.
