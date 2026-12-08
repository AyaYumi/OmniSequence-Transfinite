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

The **Omni-Computation Core** is a multiblock [Crafting CPU](ae2:items-blocks-machines/crafting_cpu_multiblock.md) capable of running **multiple concurrent crafting orders** from a single core at every tier (L0–L9), activating **per-network AELIS** planning automatically, and dispatching whole batches at **Star Orrery L7+**.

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
- **Virtual CPU lanes & AELIS:** Every formed core automatically spawns virtual CPU lanes on demand so multiple independent orders can run concurrently while sharing the core's total crafting storage and dispatch budget. Whenever an online Omni Core (or [Transfinite Compute Nexus](transfinite_compute_nexus.md)) is active on a grid, new crafting requests on that grid automatically use AELIS; when the last one goes offline, new requests revert to AE2.

## Tier Scaling & L7+ Batch Dispatch

| Same-Network Star Orrery | Shared Crafting Storage | Dispatch Mode |
| --- | --- | --- |
| **No Engine / L0** | **1 MiB** | Native AE2 single-craft (rolling 16 ops) |
| **L1 – L6** | **1 GiB – 1 TiB** (×2 if overclocked) | Native AE2 single-craft (rolling **512 – 16,384** ops, ×2 if overclocked) |
| **L7 – L9** | **4 TiB – 64 TiB** (×2 at L7–L8 OC) | **Capacity-based batch dispatch** (up to full order per push, sharing server tick/work budgets) |
| **L9 Overclocked** | **Unbounded** | Capacity-based batch dispatch |

- **Standard AE2 / ExtendedAE Pattern Providers (L7+):** With blocking and crafting lock disabled, no remainders, and non-overlapping inputs/outputs, Omni selects the target face with the largest proven capacity (skipping targets with pending peer sends, including both halves of a double chest). Single-key patterns probe directly; multi-key patterns also batch into verified inventories (Chests, Double Chests, Barrels, Hoppers, Dispensers, Droppers, `ItemStackHandler`, `FluidTank`, configured ME Interfaces, non-void Basic Cells in ME Chests, and verified Mekanism machines/factories/PRC).
- **Pattern Delivery Recovery:** Breaking a provider with pending deliveries drops loose items up to 1 stack and packs larger quantities or fluids/chemicals into a **Recovered Pattern Input** item — right-click an ME Interface or ME Chest to deposit it back.
- **Third-party CPUs & providers:** Supports **Neo ECO** (`21.3.1+`), **Thunderbolt (`2.0.3-beta+`) / AE2LT** Overloaded Pattern Providers (Adaptive Doubling on, blocking off), **MEGA Cells (`4.11.0`)** decompression, **Data Energistics** per-lane identities, and **MMCR (`0.2.3`)** single-craft fallback.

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
