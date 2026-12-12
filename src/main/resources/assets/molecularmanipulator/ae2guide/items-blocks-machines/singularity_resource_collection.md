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

Open **Resource Collection** on an [Event Horizon Singularity Hub](event_horizon_singularity_hub.md) or [Compact Singularity Hub](compact_singularity_hub.md) and select **Start Collection**. The hub produces every listed item at once and sends them to [ME storage](ae2:ae2-mechanics/import-export-storage.md). It needs no sample, Miniature Black Hole, or Sequence Matter.

## Defaults & Cycle Rules

- **Available items:** The default list includes raw ores and logs. Servers can change the list, so check the Resource Collection tab. Each item counts once.
- **Default yield:** **1,000** of every eligible item every **20 ticks** (1 second at 20 TPS).
- **Startup timing:**
  - **Multiblock Hub:** Enters a **40-tick** startup phase, then runs its first 20-tick cycle (**60 ticks** to first delivery). Operates regardless of whether kinetic motion is running, paused, or docked.
  - **Compact Hub:** Skips the 40-tick startup phase (first delivery after **20 ticks**).
- **Storage space:** ME must have room for the whole batch. Collection pauses if even one item does not fit or a storage filter blocks it.
- **Independence:** Starting or stopping collection does not affect kinetic motion or [Singularity Matter Duplication](singularity_matter_duplication.md). Offline/paused cycles never catch up.

## Troubleshooting

| Symptom | Cause & Fix |
| --- | --- |
| Resource list is empty | Ask the server owner to check that the allowed items exist in this pack and are not blocked. |
| Active but no items arrive | Wait past the 40-tick multiblock startup, then ensure ME item storage can accept **every** item shown in the list. |
| Stopped after restart or repair | Confirm the multiblock is formed, chunks are loaded, ME is online, and click **Start Collection** if stopped. |
