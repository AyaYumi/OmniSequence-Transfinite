---
navigation:
  parent: omnisequence-index.md
  title: "Transfinite Compute Nexus"
  icon: molecularmanipulator:transfinite_compute_nexus
  position: 1025
item_ids:
- molecularmanipulator:transfinite_compute_nexus
---

# Transfinite Compute Nexus

<Row>
<BlockImage id="molecularmanipulator:transfinite_compute_nexus" scale="4" />
<ItemImage id="ae2:fluix_glass_cable" scale="4" />
<ItemImage id="ae2:crafting_terminal" scale="4" />
</Row>

The **Transfinite Compute Nexus** runs several orders at once like an [Omni Computation Core](omni_computation_core.md), but takes up **one block**. It uses AELIS to plan new orders. With an **L7** or higher Star Computation Engine on the same network, it can send multiple sets of materials at once if the machine has room.

## Unlock Requirements

Crafting this block requires **all three** conditions by default:
1. **AdvancedAE** installed (the recipe uses AdvancedAE materials).
2. **Tier VI: Transfinite Integration** completed in [Fabrication Research](matter_fabrication_research.md).
3. **Single-Block Integration** (**0 bit**) manually unlocked at actual **L3** on a [Star Computation Engine](star_computation_engine.md).

## Specs & Differences from the Multiblock Core

- **Power & channels:** Default **16,384 AE/t** idle (server-configurable), **1 AE2 channel**. Connect a cable or external ME device to any of its 6 faces; an isolated cluster of adjacent Nexuses with no external ME device will not come online.
- **No wireless hub or chunk loading:** Unlike the multiblock [Omni Computation Core](omni_computation_core.md), the Nexus has no controller GUI, no quantum slot, does **not** bind to a [Sequence Wireless Hub](sequence_array_controller.md), does **not** use folded-building reclaim, and does **not** force-load its chunk (keep its chunk loaded yourself).
- **Upgrades:** See the [Omni Computation Core](omni_computation_core.md) for storage, delivery, and overclocking at each tier.
- **Relocation:** Settle active orders before breaking; breaking the block preserves recoverable state until placed back onto an active external ME network.

## Recipe

<RecipeFor id="molecularmanipulator:transfinite_compute_nexus" fallbackText="Check JEI for the Fabrication Well recipe, AdvancedAE materials and research requirements." />

## Troubleshooting

| Symptom | Cause & Fix |
| --- | --- |
| Does not appear as a CPU | Connect an external ME cable/device (adjacent Nexuses alone do not count), supply **16,384 AE/t** + network headroom, and free 1 channel. |
| Recipe missing or locked | Ensure AdvancedAE is installed, complete **Tier VI: Transfinite Integration** on the well, and unlock L3 **Single-Block Integration** on a Star Computation Engine. |
| Crafting halts when leaving base | The Nexus does not self-chunkload; use a chunk loader. |
