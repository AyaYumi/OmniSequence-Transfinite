---
navigation:
  parent: items-blocks-machines/matter_fabrication_well.md
  title: "Fabrication Research"
  icon: ae2:engineering_processor
  position: 0
---

# Fabrication Research

<Row>
<ItemImage id="ae2:engineering_processor" scale="4" />
<ItemImage id="molecularmanipulator:star_marrow_crystal" scale="4" />
<ItemImage id="molecularmanipulator:star_chart_processor" scale="4" />
</Row>

Each [Matter Fabrication Well](matter_fabrication_well.md) maintains its own **Fabrication Research** state. Completing round 1 of a branch unlocks its recipes for that well; repeating the branch through rounds 2–9 increases how many recipe copies that well can process in a single batch.

## Rules & Material Deduction

- **ME storage only:** Research pulls ingredients exclusively from the controller's connected [ME Network](ae2:ae2-mechanics/me-network-connections.md). Items in your inventory or in manual input ports are ignored.
- **Per-well progress:** Completions belong to each controller. Building a second well starts a fresh research tree unless you relocate an existing well with a [Folded Building Package](folded_buildings.md).
- **Upfront deduction:** Starting a round consumes its entire ingredient list immediately. Pausing, losing power, losing ME connection, or damaging the structure preserves paid materials and elapsed progress. Multiple branches can research in parallel when power allows.

## Default Research Tree

![Main research route: AE Foundation branches into Star Marrow and Extended Materials; the two Tier III branches join before Horizon, Stellar and Transfinite](../assets/diagrams/research-route-en_us.png)

Prerequisites normally require **1 completion** unless noted otherwise.

| Branch | Prerequisites | Default Unlocks | Time / Power |
| --- | --- | --- | --- |
| **Tier I: AE Foundation** | None | Basic AE recipes, Pattern Assembly, Sequence Auto Crafter | 30 s / 256 AE/t |
| **Special: Exotic Matter Studies** | Tier I: AE Foundation | [Ghost Matter & Gravity Crystal](nomai_materials.md) *(optional)* | 30 s / 256 AE/t |
| **Tier II: Star Marrow Materials** | Tier I: AE Foundation | 5 [Star Marrow materials](star_marrow_crystals.md), Quantum & Terminal Anchors | 45 s / 512 AE/t |
| **Tier II: Signal-Induced Crystallization** | Tier II: Star Marrow | Star Signal + Water crystal growth using Flawless parent rock *(optional)* | 60 s / 512 AE/t |
| **Tier II: Extended Materials** | Tier I: AE Foundation | 14 curated ExtendedAE starter material recipes | 45 s / 512 AE/t |
| **Tier II: Quantum Materials** | Tier II: Extended Materials | 13 curated AdvancedAE starter recipes *(requires AdvancedAE)* | 60 s / 1,024 AE/t |
| **Tier III: Sequence Engineering** | Extended + Star Marrow | Sequence Array, Rewrite Array, Assembler Matrix Rewrite Core, Infinite Storage & Parallel Matrices | 60 s / 1,024 AE/t |
| **Tier III: Computation Architecture** | Quantum + Star Marrow | Omni-Computation Core structure, Omniscient Computation Matrix *(requires AdvancedAE)* | 90 s / 2,048 AE/t |
| **Tier IV: Event Horizon Materials** | Sequence + Computation | [Black/White Holes](black_and_white_holes.md), Singularity Hub structure blocks | 90 s / 4,096 AE/t |
| **Tier V: Stellar Cores** | Event Horizon Materials | Miniature Supernova, Singularity Hub controller, White Hole Resource Core | 120 s / 8,192 AE/t |
| **Tier VI: Transfinite Integration** | Stellar Cores | [Transfinite Compute Nexus](transfinite_compute_nexus.md) *(requires AdvancedAE)* | 180 s / 16,384 AE/t |
| **Machine Imports (Tier IV+)** | **Sequence ≥ 3 & Computation ≥ 3** | Imports supported external machine recipes (ExtendedAE, AdvancedAE, Neo ECO, AE2LT, AE2CS, custom packs) | 30 s / 512 AE/t |

> **Machine import gate:** Both **Tier III: Sequence Engineering** and **Tier III: Computation Architecture** must reach at least **3 / 9** completions (including round 1) before machine-import branches can run or execute imported recipes. Tier II Extended/Quantum starter recipes are exempt from this gate.

> **Separate Star Research permission:** Crafting the single-block [Molecular Sequence Rewrite Array](molecular_sequence_rewrite_array.md) and [Transfinite Compute Nexus](transfinite_compute_nexus.md) also requires manually unlocking **Single-Block Integration** (**0 bit**) at actual **L3** on a [Star Computation Engine](star_computation_engine.md).

## Automatic ME Ordering

When your ME network has crafting patterns, raw materials, and an available [Crafting CPU](ae2:items-blocks-machines/crafting_cpu_multiblock.md):
- **Order:** Crafts missing ingredients for the next round and automatically starts research once complete.
- **Shift + Order (Order to Max):** Aggregates missing ingredients across **all remaining rounds** and completes the branch to max depth in a **single timed run**.
- **Stop:** Cancels preparation and refunds buffered materials to ME. **Once an ordered run officially starts, it cannot be stopped or paused.**

## Deep Research Parallel Scaling (9 Rounds)

Every built-in branch has **9 rounds**. Rounds 2–9 scale only batch **parallelism** (using sustainable material lists rather than re-charging initial machines); **processing speed** comes from a same-network [Star Computation Engine](star_computation_engine.md) and never shortens research timers.

| Completed Rounds | Max Batch Parallelism |
| ---: | ---: |
| 1 | `1` |
| 2 | `256` |
| 3 | `65,536` |
| 4 | `16,777,216` (`16.78M`) |
| 5 | `4,294,967,296` (`4.29G`) |
| 6 | `1,099,511,627,776` (`1.10T`) |
| 7 | `281,474,976,710,656` (`281.47T`) |
| 8 | `72,057,594,037,927,936` (`72.06P`) |
| 9 | `9,223,372,036,854,775,807` (`9.22E`) |

Ungated basic fabrication recipes inherit the well's **Tier I: AE Foundation** parallelism (`1` before round 1).

## Troubleshooting

| Symptom | Cause & Fix |
| --- | --- |
| Inventory has items, Research shows 0 | Deposit ingredients into the controller's ME storage, not your backpack or input ports. |
| Cannot start next round | Verify prerequisites, ME stock, formed structure, online ME connection, and that no refund buffer is waiting for ME space. |
| Machine import branch locked | Complete both Tier III branches to at least **3 / 9**. |
| Rewrite Array or Nexus still locked | Verify both its well branch and the L3 **Single-Block Integration** team unlock on a Star Computation Engine. |
