---
navigation:
  parent: omnisequence-index.md
  title: "Compact Singularity Hub"
  icon: molecularmanipulator:compact_singularity_hub
  position: 1110
item_ids:
- molecularmanipulator:compact_singularity_hub
---

# Compact Singularity Hub

<Row>
<BlockImage id="molecularmanipulator:compact_singularity_hub" scale="4" />
<ItemImage id="ae2:fluix_glass_cable" scale="4" />
</Row>

The **Compact Singularity Hub** is a **creative / command-only** single-block equivalent of the [Event Horizon Singularity Hub](event_horizon_singularity_hub.md) (`molecularmanipulator:compact_singularity_hub`). It has no default survival crafting recipe and requires no multiblock structure.

## Specs & Differences

- **Identical production rules:** Provides both [Singularity Resource Collection](singularity_resource_collection.md) (skipping the multiblock's 40-tick startup delay; first drop at 20 ticks) and [Singularity Matter Duplication](singularity_matter_duplication.md) using the same server config, energy costs, blacklists, and ME storage rules.
- **Power & channels:** **4 AE/t** base idle, **1 AE2 channel** (connect ME cables to any face, or bind a [Sequence Wireless Hub](sequence_array_controller.md) in the **Remote Connection** sidebar for +**512 AE/t**).
- **No chunk loading or folding:** Unlike the multiblock hub, the Compact Hub does **not** force-load its chunk and does **not** use folded-building reclaim. Breaking the block preserves stored samples, Miniature Black Holes, pending deliveries, and wireless bindings.

## Troubleshooting

| Symptom | Cause & Fix |
| --- | --- |
| Offline | Check ME power, 1 free channel, and cable or wireless hub binding. |
| Stops when leaving area | The Compact Hub does not self-chunkload; keep its chunk loaded. |
| Collection or duplication stalled | Check ME **item** storage for collection/copies and ME **fluid** storage + black holes + FE/AE for Sequence Matter. |
