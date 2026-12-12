---
navigation:
  parent: omnisequence-index.md
  title: "Sequence Array Controller"
  icon: molecularmanipulator:molecular_center_controller
  position: 1030
item_ids:
- molecularmanipulator:molecular_center_controller
- molecularmanipulator:molecular_center_casing
- molecularmanipulator:molecular_center_glass
- molecularmanipulator:molecular_center_coil
- molecularmanipulator:molecular_center_stabilizer
- molecularmanipulator:molecular_center_core
- molecularmanipulator:sequence_wireless_hub
---

# Sequence Array Controller

<Row>
<BlockImage id="molecularmanipulator:molecular_center_controller" scale="4" />
<ItemImage id="ae2:crafting_pattern" scale="4" />
<ItemImage id="ae2:smithing_table_pattern" scale="4" />
<ItemImage id="ae2:stonecutting_pattern" scale="4" />
</Row>

The **Sequence Array** stores patterns and runs **crafting, smithing, and stonecutting** recipes in batches. It holds **7,200 patterns** by default (200 pages of 36 slots). Servers can raise this to **300 pages, or 10,800 slots**. Its **9 auto-stocking slots** keep items in stock without a crafting CPU.

Unlocked by **Tier III: Sequence Engineering** in [Fabrication Research](matter_fabrication_research.md).

## Structure & Components

<ItemGrid>
<ItemIcon id="molecularmanipulator:molecular_center_controller" />
<ItemIcon id="molecularmanipulator:molecular_center_casing" />
<ItemIcon id="molecularmanipulator:molecular_center_glass" />
<ItemIcon id="molecularmanipulator:molecular_center_coil" />
<ItemIcon id="molecularmanipulator:molecular_center_stabilizer" />
<ItemIcon id="molecularmanipulator:molecular_center_core" />
</ItemGrid>

- **Dimensions:** **61 × 61 × 29** blocks. Controller sits at horizontal center, **6 blocks above** the bottom and **22 blocks below** the top. Use **Projection** and **Build** (default 32 blocks/tick) or order a [Folded Building Package](folded_buildings.md).
- **14 Quantum Crystals:** When formed, the main pattern library is sharded across the structure's **14 Sequence Array Quantum Crystals** (772 slots each). Breaking a crystal preserves its stored pattern shard; auto-build prioritizes patterned crystals first.
- **ME & Storage Bus access:** Shell casings forward ME network connections (**1 channel**, default **128 AE/t** idle). A [Storage Bus](ae2:items-blocks-machines/storage_bus.md) attached directly to the **controller block** (not shell casings) accesses only the active main library slots (excluding the 9 auto-stock slots and quantum slot).
- **Items per tick:** The [Star Computation Engine](star_computation_engine.md) on the same network sets each array's output limit: 1 item at L0, 4,096 at L1, 268,435,456 at L9, and no fixed limit at overclocked L9. AE2 crafting CPUs, AdvancedAE Quantum Computers, and auto-stocking share this limit. If a recipe makes more items than the array can finish in one tick, the rest follow on later ticks. Returned containers and tools do not count.

## Pattern Management & Auto-Stocking

- **Pattern Access Terminal:** Exposed in clean 128-slot segments for easy browsing.
- **Auto Upload (off by default):** Enable on the overview tab to route newly encoded crafting, smithing, and stonecutting patterns from same-network AE2 encoding terminals straight into the main library. Hold **Shift** while clicking Encode to keep a pattern in the terminal. Duplicate recipes refund a Blank Pattern; processing patterns stay in the terminal.
- **Migrate Patterns:** Click once to move crafting, smithing, and stonecutting patterns from public pattern slots and online storage cells on the same network. Duplicates are kept. Processing patterns, read-only recipes, and patterns that do not fit stay where they are.
- **Auto-Craft tab (9 slots):** Maintains target stock levels directly from ME ingredients with per-ingredient reserves, outputting back to ME. Target `0` means unlimited. See [Sequence Auto Crafter](molecular_auto_crafter.md) for reserve & substitution details.

## Controller Recipe

<RecipeFor id="molecularmanipulator:molecular_center_controller" fallbackText="Check JEI for the controller's Fabrication Well recipe and structure material list." />

---

## Sequence Wireless Hub

<BlockImage id="molecularmanipulator:sequence_wireless_hub" scale="4" />

The **Sequence Wireless Hub** provides unlimited-range, cross-dimensional wireless ME links for supported OmniSequence machines. It crafts directly with **no research required** (available before the Star Orrery).

### Setup & Supported Receivers

1. Connect the hub to your main ME network with a cable (the hub uses **0 channels**, exposes **32 dense channels** by default, draws **64 AE/t** idle, and emits light level **0**).
2. On the target machine, disconnect external ME cables and empty its quantum singularity slot.
3. Open **Remote Connection** in the machine UI, pick a loaded same-team hub, and click **Connect Selected Hub** — or use an AE2 [Memory Card](ae2:items-blocks-machines/memory_card.md) (**Sneak-right-click** hub to copy, **right-click** receiver to bind, **Sneak-right-click** receiver to unbind). Empty-hand right-click on the hub shows status and link count.

- **Supported receivers:** [Matter Fabrication Well](matter_fabrication_well.md) (ports/assemblies edit the controller's link), **Sequence Array**, [Molecular Sequence Rewrite Array](molecular_sequence_rewrite_array.md), [Sequence Auto Crafter](molecular_auto_crafter.md), [Star Computation Engine](star_computation_engine.md), multiblock [Omni Computation Core](omni_computation_core.md), [Event Horizon Singularity Hub](event_horizon_singularity_hub.md), and [Compact Singularity Hub](compact_singularity_hub.md). ([Transfinite Compute Nexus](transfinite_compute_nexus.md) and [Star Sea Calculation Mainframe](star_sea_calculation_mainframe.md) require wired ME.)
- **Wireless links:** Each receiver uses an extra **512 AE/t** and its usual channels. Both ends must belong to the same team, or be placed by the same player without FTB Teams. Keep **both chunks loaded**. Wireless links do not load chunks. Link each receiver again after moving or replacing the hub.

<RecipeFor id="molecularmanipulator:sequence_wireless_hub" fallbackText="Crafting table: 1 AE2 Quantum Link Chamber surrounded by 8 Quantum Rings. No research required." />

## Quantum Slot & Relocation

When not using a Wireless Hub, the controller's quantum slot also accepts a paired Quantum Entangled Singularity linked to an AE2 [Quantum Bridge](ae2:items-blocks-machines/quantum_bridge.md) (+**512 AE/t**, works during construction). Before relocating, settle external ME crafting CPU jobs, then click **Reclaim Package** and confirm within **3 seconds** (see [Folded Buildings](folded_buildings.md)).
