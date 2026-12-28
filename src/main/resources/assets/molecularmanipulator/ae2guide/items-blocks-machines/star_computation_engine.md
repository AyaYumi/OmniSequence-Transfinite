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

Connect the **Star Computation Engine (Nine-Ring Star Orrery)** to your [ME network](ae2:ae2-mechanics/me-network-connections.md) to let [Matter Fabrication Wells](matter_fabrication_well.md) process larger batches and Sequence machines make more items per tick. The [Omni Computation Core](omni_computation_core.md) and [Transfinite Compute Nexus](transfinite_compute_nexus.md) can handle larger orders and send more materials. Only the best online engine on the network counts. Bonuses do not stack.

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

## Repairs

Open the core, a nearby casing or observation port, or a bound Building Terminal. Replace a lost core in its original position and use **Align core** if offered. While incomplete, connect a cable directly to the core or select your team's Sequence Wireless Hub in the side panel. This connection supplies building materials only. Bonuses, research sharing, overclocking and packaging remain disabled.

In **Overview**, repair the body and base alone or restore the highest previously built ring allowed by your certification and current calibration. In **Upgrade**, select a specific ring to repair through. Repairs preserve certification and paid calibration energy. They use only missing, unmodified blocks, taking inventory before ME. Choose **Partial repair** if supplies run short. **Show gaps** marks missing blocks in blue and obstructions in red. Clear obstructions and load the affected chunks before retrying.

## Ring Expansion (L1–L9)

Open **Upgrade** to build one ring at a time. Correctly placed anchors already count. The engine takes missing anchors from your inventory first, then from ME storage. If a block is in the way, the build stops and returns the materials.

| Level | Ring Delta | Cumulative Reference | Cumulative Quantum | Cumulative Terminal |
| --- | --- | ---: | ---: | ---: |
| **L1 / L2 / L3** | 24 / 32 / 40 Reference | 24 / 56 / 96 | 0 | 0 |
| **L4 / L5 / L6** | 48 / 56 / 64 Quantum | 96 | 48 / 104 / 168 | 0 |
| **L7 / L8 / L9** | 72 / 80 / 88 Terminal | 96 | 168 | 72 / 152 / 240 |

- **L1–L3** activate automatically once physically complete. **L4–L9** must be upgraded strictly one level at a time in the Upgrade tab (defaults add no extra energy, research, or quest fee).
- Only complete rings count, starting with the innermost ring, up to the tier you have unlocked. For example, if ring 3 is missing an anchor, the engine works at L2 at most, even if the outer rings are complete.

## L3 Star Research: Single-Block Integration

When your team's engine reaches **L3** and is online, open **Recipe Tree**, select **Single-Block Integration**, and click **Unlock**. This costs **0 bit** and unlocks it permanently for your team.

The [Molecular Sequence Rewrite Array](molecular_sequence_rewrite_array.md) and [Transfinite Compute Nexus](transfinite_compute_nexus.md) still require their own well research. You can borrow this unlock from another team's engine while it is online and connected to your ME network. The borrowed unlock ends when you disconnect.

## Network Bonuses & Star Signal Overclocking

**Overclocking** draws [Star Signal Flow](star_signal_flow.md) from ME storage every tick. Use a [Star Sea Calculation Mainframe](star_sea_calculation_mainframe.md) to produce it.

At **L1–L8**, overclocking doubles the number of items Sequence machines can make per tick, the number of crafts a well can process per batch, and CPU crafting storage. At **L9**, these three limits are removed while overclocking stays on. To shorten processing time, complete [deep research](matter_fabrication_research.md) in the well.

| Tier | Sequence per tick / Well per batch (Base / OC) | CPU delivery (Base / OC) | CPU storage (Base / OC) | OC cost (bit/t) |
| --- | ---: | ---: | ---: | ---: |
| **L0** | 1 / — | 16 / — | 1 MiB / — | — |
| **L1** | 4,096 / 8,192 | 512 / 1,024 | 1 GiB / 2 GiB | 2 |
| **L2** | 16,384 / 32,768 | 1,024 / 2,048 | 4 GiB / 8 GiB | 4 |
| **L3** | 65,536 / 131,072 | 2,048 / 4,096 | 16 GiB / 32 GiB | 8 |
| **L4** | 262,144 / 524,288 | 4,096 / 8,192 | 64 GiB / 128 GiB | 16 |
| **L5** | 1,048,576 / 2,097,152 | 8,192 / 16,384 | 256 GiB / 512 GiB | 32 |
| **L6** | 4,194,304 / 8,388,608 | 16,384 / 32,768 | 1 TiB / 2 TiB | 64 |
| **L7** | 16,777,216 / 33,554,432 | As space allows | 4 TiB / 8 TiB | 128 |
| **L8** | 67,108,864 / 134,217,728 | As space allows | 16 TiB / 32 TiB | 256 |
| **L9** | 268,435,456 / No limit | As space allows | 64 TiB / No limit | 512 |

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
