---
navigation:
  parent: omnisequence-index.md
  title: "Folded Buildings"
  icon: molecularmanipulator:folded_building_package
  position: 890
item_ids:
- molecularmanipulator:folded_building_package
- molecularmanipulator:folding_assembler
- molecularmanipulator:star_chart_calibrator
---

# Folded Buildings

<Row>
<BlockImage id="molecularmanipulator:folding_assembler" scale="4" />
<ItemImage id="molecularmanipulator:folded_building_package" scale="4" />
<ItemImage id="molecularmanipulator:star_chart_calibrator" scale="4" />
</Row>

The spatial folding system lets you order complete multiblocks directly through [ME Autocrafting](ae2:ae2-mechanics/autocrafting.md) as a single **Folded Building Package**, deploy them with a **Star Chart Calibrator**, or seal and relocate working multiblocks — with full inventories, patterns, catalysts, research, and wireless bindings intact — across locations or dimensions within the same save.

## Ordering Fresh Packages (Spatial Folding Assembler)

Connect a **Spatial Folding Assembler** (**2 AE/t** idle, up to **64** pending crafts) to your ME network. It automatically exposes **7 craftable complete building packages** (no manual patterns needed; orders still consume the controller and all standard structure materials):

| Orderable Building Package | Reference Page |
| --- | --- |
| Matter Fabrication Well | [Matter Fabrication Well](matter_fabrication_well.md) |
| Sequence Array | [Sequence Array Controller](sequence_array_controller.md) |
| Omni-Computation Core | [Omni Computation Core](omni_computation_core.md) |
| Event Horizon Singularity Hub | [Event Horizon Singularity Hub](event_horizon_singularity_hub.md) |
| Star Orrery L1 / L2 / L3 | [Star Computation Engine](star_computation_engine.md) (full core + 928 plinths + first 1 / 2 / 3 rings) |

> Star Orrery **L0** and **L4–L9** packages are created only by reclaiming an existing Star Orrery, never ordered fresh.

## Aligning & Unfolding (Star Chart Calibrator)

1. Keep the **Folded Building Package** in your inventory and right-click the build site with a **Star Chart Calibrator** (within 256 blocks).
2. Choose the package, adjust X/Y/Z (**±1 block**, or **±8** with Shift), and rotate facing. **Base Y is the lowest solid block**, not the controller (`Star Orrery core = Base Y + 37`; `Singularity Hub controller = Base Y + 65`, total **97 × 97 × 129**).
3. Inspect the world projection: **cyan** = structure, **gold** = outer bounds, **red** = obstruction (clear all conflicts, including mandatory open light wells).
4. Click **Confirm Spatial Unfold**. The package locks in your inventory until deployment finishes and is consumed on completion; the Calibrator is reusable.

- Pressing **Esc** only hides the UI while keeping the pinned site — click **Cancel Point** to pick a new site.
- To abort an active deployment safely, reopen the Calibrator panel and click **Interrupt and Reclaim Building** (never mine a half-deployed multiblock).

## Reclaiming & Relocating Working Multiblocks

Supported machines: **Matter Fabrication Well**, **Sequence Array**, multiblock **Omni-Computation Core**, **Event Horizon Singularity Hub**, and formed **Star Computation Engine** (tagged `L0`–`L9` by its continuous physical rings). Single-block machines ([Transfinite Compute Nexus](transfinite_compute_nexus.md), [Compact Singularity Hub](compact_singularity_hub.md)) do not use package reclaim.

1. Finish any construction, dismantling, or upgrades, settle/cancel **all active crafting CPU jobs** on the machine's ME network, and stop Singularity Hub collection.
2. Open the controller UI, click **Reclaim Package**, and confirm within the **0.25–3 s** window. (Singularity Hubs automatically dock moving parts before sealing; keep motion chunks loaded.)
3. Collect the sealed package (if your inventory was full, free a slot and right-click air with the Calibrator).
4. Unfold at the new site or dimension within the same save, reconnect ME (wireless hub bindings are preserved if the hub was not moved/replaced), and restart collection manually.

> **Backup warning:** Sealed archives live on disk under `<world>/data/molecularmanipulator/buildings/`; the package item only holds an archive ID and can be unfolded once. Always back up the entire world folder — copying only the item to another world will not transfer the building.

## Recipes

<RecipeFor id="molecularmanipulator:folding_assembler" />
<RecipeFor id="molecularmanipulator:star_chart_calibrator" />

## Troubleshooting

| Symptom | Cause & Fix |
| --- | --- |
| Packages do not appear in ME | Connect the Spatial Folding Assembler to a powered ME network with crafting CPUs and check craftable filters. |
| Cannot confirm unfold | Clear all red projection conflicts, check world height bounds and build permissions. |
| Controller refuses reclaim | Wait for active construction/research/crafting CPU jobs on the grid to finish; stop Singularity Hub collection first. |
| Sealed archive unavailable | Confirm you are in the original world save or restore `<world>/data/molecularmanipulator/buildings/` from backup. |
