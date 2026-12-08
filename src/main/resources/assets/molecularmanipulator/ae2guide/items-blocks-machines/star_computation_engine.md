---
navigation:
  parent: omnisequence-index.md
  title: "Star Computation Engine"
  icon: molecularmanipulator:star_computation_engine_core
  position: 1200
item_ids:
- molecularmanipulator:star_computation_engine_core
- molecularmanipulator:star_computation_engine_casing
- molecularmanipulator:star_computation_observation_port
- molecularmanipulator:star_orrery_engraved_plinth
- molecularmanipulator:star_orrery_gilded_plinth
- molecularmanipulator:reference_star_position_anchor
- molecularmanipulator:quantum_star_position_anchor
- molecularmanipulator:terminal_star_position_anchor
---

# Star Computation Engine

<Row>
<BlockImage id="molecularmanipulator:star_computation_engine_core" scale="4" />
<BlockImage id="molecularmanipulator:reference_star_position_anchor" scale="4" />
<BlockImage id="molecularmanipulator:quantum_star_position_anchor" scale="4" />
<BlockImage id="molecularmanipulator:terminal_star_position_anchor" scale="4" />
</Row>

The **Star Computation Engine (Nine-Ring Star Orrery)** is a same-network accelerator for your [ME Network](ae2:ae2-mechanics/me-network-connections.md). It boosts [Matter Fabrication Well](matter_fabrication_well.md) processing speed, Sequence crafter parallelism, and [Omni Computation Core](omni_computation_core.md) / [Transfinite Compute Nexus](transfinite_compute_nexus.md) crafting storage and dispatch throughput. Only the single best online engine on a grid applies (stacking multiple engines does not multiply bonuses).

## Structure (Central Core & Foundation)

Even at **L0**, the Orrery requires both the **27-block central body** and the **928-block foundation** — the 3 × 3 × 3 cube cannot form on its own.

### Central Body (27 Blocks, Exploded Layers)

<GameScene zoom="3" background="transparent" interactive={true}>
  <ImportStructure src="../assets/structures/orrery-core-layers.snbt" />
  <IsometricCamera yaw="180" pitch="65" />
</GameScene>

- Bottom and top 3 × 3 layers: **9 casings each** (18 casings).
- Middle layer: **1 Core** at center, **4 Observation Ports** at the horizontal face centers, and **4 casings** at the corners (total: **1 Core + 22 Casings + 4 Observation Ports**).

### Foundation (928 Blocks, 37 × 37 × 4)

<GameScene zoom="0.7" background="transparent" interactive={true}>
  <ImportStructure src="../assets/structures/orrery-foundation.snbt" />
  <IsometricCamera yaw="225" pitch="45" />
</GameScene>

- Requires **520 Engraved Plinths** and **408 Gilded Plinths** arranged in 4 stepped layers with an open central shaft (core sits **37 blocks** above the lowest foundation layer).
- **Recommended shortcut:** Order a complete **Star Orrery L1 / L2 / L3** package (**979 / 1,011 / 1,051 blocks** total) via a [Spatial Folding Assembler](folded_buildings.md) and deploy it with a **Star Chart Calibrator**.
- **ME connection:** Attach ME cables to the core, casings, observation ports, or valid ring anchors (**1 channel**, **16 AE/t** idle; foundation blocks do not accept cables), or bind a [Sequence Wireless Hub](sequence_array_controller.md) (+**512 AE/t**). Visual rings rotate for appearance only; physical anchor positions never move.

## Ring Expansion (L1–L9)

Open the **Upgrade** tab to expand ring by ring. Already placed correct anchors count; missing anchors are pulled from your inventory first and connected ME storage second (transactional — any obstruction cancels cleanly).

| Level | Ring Delta | Cumulative Reference | Cumulative Quantum | Cumulative Terminal |
| --- | --- | ---: | ---: | ---: |
| **L1 / L2 / L3** | 24 / 32 / 40 Reference | 24 / 56 / 96 | 0 | 0 |
| **L4 / L5 / L6** | 48 / 56 / 64 Quantum | 96 | 48 / 104 / 168 | 0 |
| **L7 / L8 / L9** | 72 / 80 / 88 Terminal | 96 | 168 | 72 / 152 / 240 |

- **L1–L3** activate automatically once physically complete. **L4–L9** must be upgraded strictly one level at a time in the Upgrade tab (defaults add no extra energy, research, or quest fee).
- Effective tier equals `min(continuous physical rings from L1, certified tier)` — missing an inner-ring anchor lowers the usable tier.

## L3 Star Research: Single-Block Integration

At **actual L3** on a formed, online engine bound to your team, open **Recipe Tree**, select **Single-Block Integration**, and click **Unlock** (**0 bit**, no prerequisites, permanent team unlock). By default this is the only Star Research node and only restricts crafting the single-block [Molecular Sequence Rewrite Array](molecular_sequence_rewrite_array.md) and [Transfinite Compute Nexus](transfinite_compute_nexus.md) (in addition to their own well research). Same-grid networks can temporarily borrow crafting permissions from another team's online formed engine while connected.

## Network Bonuses & Star Signal Overclocking

Optional **Overclocking** consumes [Star Signal Flow](star_signal_flow.md) (produced by the [Star Sea Calculation Mainframe](star_sea_calculation_mainframe.md)) from ME storage each tick. **L1–L8 Overclock** doubles all four metrics; **L9 Overclock** removes fixed Sequence Parallel and CPU Storage caps and reduces Fabrication Well processing time to **1 tick**.

| Tier | Seq. Parallel (Base / OC) | CPU Dispatch (Base / OC) | CPU Storage (Base / OC) | Well Speed (Base / OC) | OC Cost (bit/t) |
| --- | ---: | ---: | ---: | ---: | ---: |
| **L0** | 1 / — | 16 / — | 1 MiB / — | ×1 / — | — |
| **L1** | 4,096 / 8,192 | 512 / 1,024 | 1 GiB / 2 GiB | ×2 / ×4 | 2 |
| **L2** | 16,384 / 32,768 | 1,024 / 2,048 | 4 GiB / 8 GiB | ×3 / ×6 | 4 |
| **L3** | 65,536 / 131,072 | 2,048 / 4,096 | 16 GiB / 32 GiB | ×4 / ×8 | 8 |
| **L4** | 262,144 / 524,288 | 4,096 / 8,192 | 64 GiB / 128 GiB | ×8 / ×16 | 16 |
| **L5** | 1,048,576 / 2,097,152 | 8,192 / 16,384 | 256 GiB / 512 GiB | ×12 / ×24 | 32 |
| **L6** | 4,194,304 / 8,388,608 | 16,384 / 32,768 | 1 TiB / 2 TiB | ×16 / ×32 | 64 |
| **L7** | 16,777,216 / 33,554,432 | Capacity Batch | 4 TiB / 8 TiB | ×32 / ×64 | 128 |
| **L8** | 67,108,864 / 134,217,728 | Capacity Batch | 16 TiB / 32 TiB | ×48 / ×96 | 256 |
| **L9** | 268,435,456 / Unbounded | Capacity Batch | 64 TiB / Unbounded | ×64 / **1 tick** | 512 |

> Running out of Star Signal Flow cleanly disables overclocking back to base bonuses without losing upgrades or permanent team unlocks. Relocate formed Orreries via **Reclaim Package** in Overview (see [Folded Buildings](folded_buildings.md)).

## Recipes

<RecipeFor id="molecularmanipulator:star_computation_engine_core" />
<RecipeFor id="molecularmanipulator:star_computation_engine_casing" />
<RecipeFor id="molecularmanipulator:star_computation_observation_port" />
<RecipeFor id="molecularmanipulator:star_orrery_engraved_plinth" />
<RecipeFor id="molecularmanipulator:star_orrery_gilded_plinth" />
<RecipeFor id="molecularmanipulator:reference_star_position_anchor" />
<RecipeFor id="molecularmanipulator:quantum_star_position_anchor" />
<RecipeFor id="molecularmanipulator:terminal_star_position_anchor" />
