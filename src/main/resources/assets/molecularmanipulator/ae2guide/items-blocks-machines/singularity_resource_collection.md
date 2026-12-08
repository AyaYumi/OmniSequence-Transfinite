---
navigation:
  parent: items-blocks-machines/event_horizon_singularity_hub.md
  title: "Singularity Resource Collection"
  icon: minecraft:raw_iron
  position: 0
---

# Singularity Resource Collection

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

The **Resource Collection** tab on an [Event Horizon Singularity Hub](event_horizon_singularity_hub.md) or [Compact Singularity Hub](compact_singularity_hub.md) continuously generates **every item in the server's configured tag list simultaneously** and inserts them straight into [ME Storage](ae2:ae2-mechanics/import-export-storage.md). No sample item, Miniature Black Hole, or Sequence Matter is needed.

## Defaults & Cycle Rules

- **Default tags:** `#c:raw_ores`, `#c:raw_materials`, `#minecraft:raw_ores`, `#minecraft:logs`, and `#c:logs`. The server merges and deduplicates these items, then applies blacklists for exact IDs, tags, mod namespaces, and registry ID regexes.
- **Default yield:** **1,000** of every eligible item every **20 ticks** (1 second at 20 TPS).
- **Startup timing:**
  - **Multiblock Hub:** Enters a **40-tick** startup phase, then runs its first 20-tick cycle (**60 ticks** to first delivery). Operates regardless of whether kinetic motion is running, paused, or docked.
  - **Compact Hub:** Skips the 40-tick startup phase (first delivery after **20 ticks**).
- **All-or-nothing storage check:** Each cycle simulates inserting all listed items before committing. If **any** single resource lacks ME item storage space (or is blocked by storage filters), the cycle pauses (`Storage Full`) until space is available.
- **Independence:** Starting or stopping collection does not affect kinetic motion or [Singularity Matter Duplication](singularity_matter_duplication.md). Offline/paused cycles never catch up.

## Troubleshooting

| Symptom | Cause & Fix |
| --- | --- |
| Resource list is empty | Check the server's `singularity_collection.item_tags` and collection blacklists. |
| Active but no items arrive | Wait past the 40-tick multiblock startup, then ensure ME item storage can accept **every** item shown in the list. |
| Stopped after restart or repair | Confirm the multiblock is formed, chunks are loaded, ME is online, and click **Start Collection** if stopped. |
