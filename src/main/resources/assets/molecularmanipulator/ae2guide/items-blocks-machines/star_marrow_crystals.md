---
navigation:
  parent: omnisequence-index.md
  title: "Star Marrow Crystals"
  icon: molecularmanipulator:star_marrow_crystal
  position: 1210
item_ids:
- molecularmanipulator:primordial_crystal_core
- molecularmanipulator:star_marrow_seed
- molecularmanipulator:star_marrow_crystal
- molecularmanipulator:star_marrow_crystal_block
- molecularmanipulator:star_marrow_crystal_dust
- molecularmanipulator:star_marrow_alloy_ingot
- molecularmanipulator:star_chart_circuit_board
- molecularmanipulator:star_chart_processor
- molecularmanipulator:star_marrow_crystal_bud_small
- molecularmanipulator:star_marrow_crystal_bud_medium
- molecularmanipulator:star_marrow_crystal_bud_large
- molecularmanipulator:star_marrow_crystal_cluster
- molecularmanipulator:heavily_damaged_star_marrow_parent_rock
- molecularmanipulator:damaged_star_marrow_parent_rock
- molecularmanipulator:flawed_star_marrow_parent_rock
- molecularmanipulator:flawless_star_marrow_parent_rock
---

# Star Marrow Crystals

<Row>
<ItemImage id="molecularmanipulator:primordial_crystal_core" scale="5" />
<ItemImage id="molecularmanipulator:star_marrow_seed" scale="5" />
<BlockImage id="molecularmanipulator:flawed_star_marrow_parent_rock" scale="4" />
<ItemImage id="molecularmanipulator:star_marrow_crystal" scale="5" />
</Row>

**Star Marrow Crystals** are cultivated from converted parent rocks — analogous to [Budding Certus Quartz](ae2:items-blocks-machines/budding_certus.md) — and refined inside a [Matter Fabrication Well](matter_fabrication_well.md) into the five core materials powering Star Computation and Star Signal tech.

## 1. End Warp Ruin & Twin Singularity Observation Ring

Craft **Primordial Crystal Cores** first:

<RecipeFor id="molecularmanipulator:primordial_crystal_core" />

1. On the south side of the main End island near **`X 0, Z 224`**, locate the **End Warp Ruin** and note the three **Ancient Coordinate Inscriptions** in order (constant per world seed).
2. Place an **Ender Pearl** (reusable catalyst) into the **Coordinate Warp Pad** socket, dial the three coordinate keys with an empty hand to match the inscriptions, stand on the pad, and empty-hand right-click the center to warp to the **Twin Singularity Observation Ring** (new labs land at **Y 189**).
3. Supply **16 AE/t** (0 channels) or equivalent **FE** to the **Power Console**.
4. Right-click the **Input Cradle** with **1–64 Primordial Crystal Cores**, then empty-hand right-click the Input Cradle or Power Console to start. After **160 powered ticks (8 s)** — constant regardless of stack size — empty-hand right-click the **Output Cradle** to collect **Star Marrow Seeds** (1:1). *(Manual I/O only; Shift+empty-hand right-click retrieves unstarted cores.)*

## 2. Parent Rock Conversion & Crystal Growth

Right-click ExtendedAE's budding Entroized Fluix blocks with **Star Marrow Seeds** (1 seed advances 1 step):

`Fully → Mostly → Half → Hardly Entroized Fluix → Heavily Damaged → Damaged → Flawed Star Marrow Parent Rock`

<Row>
<BlockImage id="molecularmanipulator:star_marrow_crystal_bud_small" scale="4" />
<BlockImage id="molecularmanipulator:star_marrow_crystal_bud_medium" scale="4" />
<BlockImage id="molecularmanipulator:star_marrow_crystal_bud_large" scale="4" />
<BlockImage id="molecularmanipulator:star_marrow_crystal_cluster" scale="4" />
</Row>

- **Growth & harvest:** Buds grow on all 6 open faces (air or water source) through Small → Medium → Large → Cluster. Mining a mature Cluster drops **3 Star Marrow Crystals** (scales with Fortune; Silk Touch drops the Cluster).
- **Degradation:** On each growth advance, Flawed, Damaged, and Heavily Damaged parent rocks have a **1/12** chance to degrade one tier until becoming an inert **Star Marrow Crystal Block**. **Flawless Star Marrow Parent Rock** never degrades — obtain it by manually mining a Flawed rock during a [Simulation Lantern](simulation_lantern.md) session.

<RecipeFor id="molecularmanipulator:star_marrow_crystal_block" />

## 3. Well Fabrication Materials & Signal-Induced Crystallization

Complete **Tier II: Star Marrow Materials** in [Fabrication Research](matter_fabrication_research.md) to unlock all five Star Marrow materials (plus Quantum & Terminal Anchors; 400 ticks / 20 s base each):

<RecipeFor id="molecularmanipulator:star_chart_circuit_board" />
<RecipeFor id="molecularmanipulator:star_chart_processor" />
<RecipeFor id="molecularmanipulator:star_marrow_crystal_dust" />
<RecipeFor id="molecularmanipulator:star_marrow_alloy_ingot" />
<RecipeFor id="molecularmanipulator:star_signal_storage_component" />

### Optional: Signal-Induced Crystallization

Complete **Tier II: Signal-Induced Crystallization** to proliferate crystals inside a [Pattern Assembly](matter_fabrication_pattern_assembly.md) using **8,000 mB Water** + **1,024 bit [Star Signal Flow](star_signal_flow.md)** + **1 retained Flawless Star Marrow Parent Rock** in the **Catalysts** tab → **64 Star Marrow Crystals** (400 ticks, 512 AE/t).

<RecipeFor id="molecularmanipulator:star_marrow_crystal" />
