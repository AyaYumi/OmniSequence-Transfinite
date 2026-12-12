---
navigation:
  parent: omnisequence-index.md
  title: "Omni Computation Core"
  icon: molecularmanipulator:omni_computation_controller
  position: 1020
item_ids:
- molecularmanipulator:omni_computation_controller
- molecularmanipulator:omni_computation_casing
- molecularmanipulator:omni_computation_glass
- molecularmanipulator:infinite_parallel_matrix
- molecularmanipulator:infinite_crafting_storage
- molecularmanipulator:universal_pattern_matrix
- molecularmanipulator:computation_data_entangler
- molecularmanipulator:computation_energy_stabilizer
- molecularmanipulator:computation_output_node
- molecularmanipulator:computation_crystal_pylon
---

# Omni Computation Core

<Row>
<ItemImage id="ae2:crafting_terminal" scale="4" />
<BlockImage id="molecularmanipulator:omni_computation_controller" scale="4" />
<BlockImage id="molecularmanipulator:molecular_manipulator" scale="4" />
</Row>

The **Omni Computation Core** is a multiblock [Crafting CPU](ae2:items-blocks-machines/crafting_cpu_multiblock.md) that runs several orders at once at any tier. With an **L7** or higher Star Computation Engine on the same network, it sends as many sets of materials as the machine can hold.

![A terminal requests a job, the CPU plans its steps, a patterned machine uses ME ingredients, and products return to ME](../assets/diagrams/me-crafting-en_us.png)

Unlocked by **Tier III: Computation Architecture** in [Fabrication Research](matter_fabrication_research.md) (requires **AdvancedAE**).

## Structure & Components

<ItemGrid>
<ItemIcon id="molecularmanipulator:omni_computation_controller" />
<ItemIcon id="molecularmanipulator:omni_computation_casing" />
<ItemIcon id="molecularmanipulator:omni_computation_glass" />
<ItemIcon id="molecularmanipulator:infinite_parallel_matrix" />
<ItemIcon id="molecularmanipulator:infinite_crafting_storage" />
<ItemIcon id="molecularmanipulator:universal_pattern_matrix" />
<ItemIcon id="molecularmanipulator:computation_data_entangler" />
<ItemIcon id="molecularmanipulator:computation_energy_stabilizer" />
<ItemIcon id="molecularmanipulator:computation_output_node" />
<ItemIcon id="molecularmanipulator:computation_crystal_pylon" />
</ItemGrid>

- **Dimensions:** **65 × 65 × 35** blocks. Facing the controller front: **32 left/right**, **17 up/down**, **22 in front**, and **42 behind**. Verify with **Projection** and **Build**, or order a [Folded Building Package](folded_buildings.md).
- **Power & channels:** **8,192 AE/t** base idle draw, **1 AE2 channel** (connectable on all 6 faces of the controller). Does not store patterns itself — place patterns in Sequence devices or [Pattern Providers](ae2:items-blocks-machines/pattern_provider.md).
- **Multiple orders:** All orders share the core's crafting storage and delivery capacity. While a core or [Transfinite Compute Nexus](transfinite_compute_nexus.md) is online, the network uses AELIS to plan new crafting orders. When the last one goes offline, AE2 plans new orders again.

## Star Computation tiers and material delivery

| Engine on the same network | Shared crafting storage | Material delivery |
| --- | --- | --- |
| **No engine / L0** | **1 MiB** | One craft at a time (16 operations) |
| **L1 – L6** | **1 GiB – 1 TiB** (doubled when overclocked) | One craft at a time (**512 – 16,384** operations, doubled when overclocked) |
| **L7 – L9** | **4 TiB – 64 TiB** (doubled at L7–L8 when overclocked) | Batches up to a full order if space allows |
| **L9 overclocked** | **No fixed limit** | Batches based on available space |

**AE2 and ExtendedAE Pattern Providers at L7 and above:** Turn off blocking mode and crafting lock. The recipe must have no returned items, and no ingredient can also be a product. The core picks the side with the most room and skips targets still waiting for a delivery. Both halves of a double chest count as one target.

For recipes with several ingredients, supported targets include chests, double chests, barrels, hoppers, dispensers, droppers, some item and fluid tanks, configured ME Interfaces, and supported Mekanism machines, factories, and Pressurized Reaction Chambers. Use a basic storage cell without a Void Card in an ME Chest. On busy servers, a large order may take several deliveries.

- **Pattern Delivery Recovery:** Breaking a provider with pending deliveries drops loose items up to 1 stack and packs larger quantities or fluids/chemicals into a **Recovered Pattern Input** item — right-click an ME Interface or ME Chest to deposit it back.
- **Other mods:** Supports **Neo ECO 21.3.1+**, **MEGA Cells 4.11.0** decompression, and separate orders in **Data Energistics**. For **Thunderbolt 2.0.3-beta+ / AE2LT** Overloaded Pattern Providers, enable Adaptive Doubling and disable blocking. **MMCR 0.2.3** processes one craft at a time.

## Wireless, Quantum & Relocation

- Supports [Sequence Wireless Hub](sequence_array_controller.md) (+**512 AE/t**) or a paired Quantum Entangled Singularity in the quantum slot (+**512 AE/t**).
- Before relocating, finish or cancel active crafting jobs and settle outputs/refunds, then click **Reclaim Package** and confirm within **3 seconds** (see [Folded Buildings](folded_buildings.md)). For a single-block alternative, see [Transfinite Compute Nexus](transfinite_compute_nexus.md).

## Controller Recipe

<RecipeFor id="molecularmanipulator:omni_computation_controller" fallbackText="Check JEI for the controller's Fabrication Well recipe and structure material list." />

## Troubleshooting

| Symptom | Cause & Fix |
| --- | --- |
| CPU missing in terminal | Confirm structure is formed, on the same ME network, has 1 free channel, and can sustain **8,192 AE/t** idle. |
| Insufficient crafting storage | Split the order, wait for running orders to finish, or upgrade the same-network [Star Computation Engine](star_computation_engine.md) (ME storage cells do not increase CPU crafting storage). |
| L9 suddenly drops to finite limits | Check Star Signal Flow stock and overclock toggle on the Star Computation Engine. |
