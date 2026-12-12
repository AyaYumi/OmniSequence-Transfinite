---
navigation:
  parent: omnisequence-index.md
  title: "Event Horizon Singularity Hub"
  icon: molecularmanipulator:event_horizon_singularity_hub
  position: 1100
item_ids:
- molecularmanipulator:event_horizon_singularity_hub
- molecularmanipulator:singularity_base_casing
- molecularmanipulator:gravity_gilded_block
- molecularmanipulator:spacetime_anchor_pillar
- molecularmanipulator:singularity_ring_track
- molecularmanipulator:event_horizon_lens
- molecularmanipulator:event_horizon_flux_pillar
- molecularmanipulator:black_hole_capture_node
- molecularmanipulator:white_hole_resource_core
- molecularmanipulator:event_horizon_stabilizer
- molecularmanipulator:singularity_crystal_tower
- molecularmanipulator:singularity_base_stairs
- molecularmanipulator:singularity_base_slab
---

# Event Horizon Singularity Hub

<ItemGrid>
<ItemIcon id="molecularmanipulator:event_horizon_singularity_hub" />
<ItemIcon id="molecularmanipulator:singularity_ring_track" />
<ItemIcon id="molecularmanipulator:event_horizon_lens" />
<ItemIcon id="molecularmanipulator:black_hole_capture_node" />
<ItemIcon id="molecularmanipulator:white_hole_resource_core" />
<ItemIcon id="molecularmanipulator:singularity_crystal_tower" />
</ItemGrid>

The **Event Horizon Singularity Hub** is an endgame multiblock supplying your [ME Network](ae2:ae2-mechanics/me-network-connections.md) through two independent systems: [Singularity Resource Collection](singularity_resource_collection.md) (bulk raw resources) and [Singularity Matter Duplication](singularity_matter_duplication.md) (Sequence Matter generation and sample copying).

Structure blocks unlock in **Tier IV: Event Horizon Materials**; the controller and White Hole Resource Core unlock in **Tier V: Stellar Cores** (each requiring a [Miniature Supernova](black_and_white_holes.md)).

## Structure, Deployment & Motion

<Row>
<BlockImage id="molecularmanipulator:folding_assembler" scale="4" />
<ItemImage id="molecularmanipulator:folded_building_package" scale="4" />
<ItemImage id="molecularmanipulator:star_chart_calibrator" scale="4" />
</Row>

- **Dimensions:** **97 × 97 × 129** blocks. Controller sits at **Base Y + 65** (7 blocks forward of center).
- **Mandatory open light well:** The central vertical shaft (`3 × 3`, `Y + 57` to `Y + 119` around the White Hole Resource Core at `Y + 64`, **566 air blocks**) must remain completely clear.
- **Building:** Ordering a complete package via a [Spatial Folding Assembler](folded_buildings.md) and deploying with a **Star Chart Calibrator** is strongly recommended. You can also place the controller and use **Projection** + **Auto-Build** (64 blocks/tick). Base Stairs and Slabs craft on a standard crafting table from Singularity Base Casings.
- **Kinetic rings & towers:** The Overview tab controls **Start / Resume Motion** and **Dock & Stop** for the hub's **11 moving assemblies** (3 rotating rings + 8 oscillating crystal towers). Motion sweeps a **101 × 101** (`±50`) chunk footprint and automatically pauses if any motion chunk unloads or an obstacle enters its path. Resource collection and duplication run independently of motion.

## Power, Channels & Relocation

- **Power & channels:** **4 AE/t** base idle, **1 AE2 channel**.
- **Remote ME links:** Supports either a [Sequence Wireless Hub](sequence_array_controller.md) (+**512 AE/t**) or a paired Quantum Entangled Singularity in the Overview quantum slot (+**512 AE/t**, works during construction). Use only one connection method at a time.
- **Chunk loading:** If the server allows automatic chunk loading, the hub keeps the structure and the area its parts move through loaded.
- **Relocation:** Stop Resource Collection, settle external ME crafting CPU jobs, click **Reclaim Package**, and confirm within **0.25–3 s**. Active moving parts dock automatically before sealing (keep motion chunks loaded and unobstructed). See [Folded Buildings](folded_buildings.md). For a creative-only single-block variant, see [Compact Singularity Hub](compact_singularity_hub.md).

## Key Recipes

<RecipeFor id="molecularmanipulator:event_horizon_singularity_hub" fallbackText="Check JEI for the Fabrication Well recipe and research requirements." />
<RecipeFor id="molecularmanipulator:white_hole_resource_core" fallbackText="Check JEI for the Fabrication Well recipe and research requirements." />

## Subsystems

<SubPages icons={true} />
