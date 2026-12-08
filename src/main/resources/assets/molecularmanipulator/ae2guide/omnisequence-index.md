---
navigation:
  title: "OmniSequence: Transfinite"
  icon: molecularmanipulator:matter_fabrication_controller
  position: 80
---

# OmniSequence: Transfinite

<Row>
<BlockImage id="molecularmanipulator:matter_fabrication_controller" scale="4" />
<BlockImage id="molecularmanipulator:molecular_center_controller" scale="4" />
<BlockImage id="molecularmanipulator:omni_computation_controller" scale="4" />
<BlockImage id="molecularmanipulator:event_horizon_singularity_hub" scale="4" />
</Row>

**OmniSequence: Transfinite** expands [Applied Energistics 2](ae2:getting-started.md) and ExtendedAE for late-game automation: research-driven matter fabrication, high-capacity sequence autocrafting, multi-order virtual crafting CPUs, the Nine-Ring Star Orrery network accelerator, cross-dimensional wireless ME links, foldable multiblocks, and singularity-powered resource generation.

## Getting Started

![Connect the Matter Fabrication Well, finish Tier I research, then install a Pattern Assembly for ME orders](assets/diagrams/first-steps-en_us.png)

1. Set up a powered [ME Network](ae2:ae2-mechanics/me-network-connections.md) with item storage, a terminal, and available [channels](ae2:ae2-mechanics/channels.md). Well research draws materials exclusively from the connected ME network.
2. Build a [Matter Fabrication Well](items-blocks-machines/matter_fabrication_well.md) (41 × 41 × 27) and connect its controller (1 channel, 16 AE/t idle).
3. Complete **Tier I: AE Foundation** in the [Fabrication Research](items-blocks-machines/matter_fabrication_research.md) tab to unlock basic AE fabrication, the [Fabrication Pattern Assembly](items-blocks-machines/matter_fabrication_pattern_assembly.md), and the [Sequence Auto Crafter](items-blocks-machines/molecular_auto_crafter.md).
4. Install a Pattern Assembly in a service bay to automate fabrication recipes through [ME Autocrafting](ae2:ae2-mechanics/autocrafting.md).

![A terminal requests an order, the CPU plans steps, a patterned machine executes the recipe, and ME stores ingredients and outputs](assets/diagrams/me-crafting-en_us.png)

> **Progression note:** AdvancedAE is optional for startup, but required to advance through the default Quantum Materials, Computation Architecture, Event Horizon, Stellar Cores, and Transfinite Integration branches.

## Guide Directory

### Matter Fabrication
- [Matter Fabrication Well](items-blocks-machines/matter_fabrication_well.md) — Core multiblock for researching and fabricating advanced materials.
- [Fabrication Research](items-blocks-machines/matter_fabrication_research.md) — Six-tier research tree, 9-round parallel scaling, and machine imports.
- [Fabrication Input and Output Ports](items-blocks-machines/matter_fabrication_ports.md) — Item and fluid service bays for manual or piped processing.
- [Fabrication Pattern Assembly](items-blocks-machines/matter_fabrication_pattern_assembly.md) — 0-channel ME pattern interface with 36 shared catalyst slots.

### Sequence Autocrafting & Computation CPUs
- [Sequence Array Controller](items-blocks-machines/sequence_array_controller.md) — 7,200-slot pattern multiblock, 9 auto-stocking slots, and the **Sequence Wireless Hub**.
- [Molecular Sequence Rewrite Array](items-blocks-machines/molecular_sequence_rewrite_array.md) — Single-block 360-slot batch crafter for crafting, smithing, and stonecutting patterns.
- [Assembler Matrix Sequence Rewrite Core](items-blocks-machines/assembler_matrix_sequence_rewrite_core.md) — Internal batch-execution upgrade for an ExtendedAE Assembler Matrix.
- [Sequence Auto Crafter](items-blocks-machines/molecular_auto_crafter.md) — 9-slot stock maintainer with per-ingredient reserves and optional adjacent output.
- [Omni Computation Core](items-blocks-machines/omni_computation_core.md) — Multi-order virtual crafting CPU with per-network AELIS planning and L7+ capacity batching.
- [Transfinite Compute Nexus](items-blocks-machines/transfinite_compute_nexus.md) — Single-block Omni crafting CPU.

### Star Orrery, Star Marrow & Star Signal
- [Star Computation Engine](items-blocks-machines/star_computation_engine.md) — Nine-Ring Star Orrery (L0–L9) accelerating same-network machines and unlocking L3 **Single-Block Integration**.
- [Star Marrow Crystals](items-blocks-machines/star_marrow_crystals.md) — End Warp Ruin, Twin Singularity Observation Ring, crystal cultivation, and Star Marrow materials.
- [Star Sea Calculation Mainframe](items-blocks-machines/star_sea_calculation_mainframe.md) — 5 × 5 × 9 structure producing Star Signal Flow at night or in the Detached Signal Realm.
- [Star Signal Storage](items-blocks-machines/star_signal_flow.md) — 256 MiB Star Signal Storage Cell and Creative Star Signal Disk.
- [Simulation Lantern](items-blocks-machines/simulation_lantern.md) — Personal simulation for harvesting Flawless Star Marrow Parent Rock and entering the Detached Signal Realm.

### Singularity, Folding & Exotic Physics
- [Event Horizon Singularity Hub](items-blocks-machines/event_horizon_singularity_hub.md) — 97 × 97 × 129 multiblock for [Resource Collection](items-blocks-machines/singularity_resource_collection.md) and [Matter Duplication](items-blocks-machines/singularity_matter_duplication.md).
- [Compact Singularity Hub](items-blocks-machines/compact_singularity_hub.md) — Creative / command single-block Singularity Hub.
- [Black Holes and White Holes](items-blocks-machines/black_and_white_holes.md) — Nearest same-team entity/item teleportation and Miniature Supernova.
- [Gravity Crystals and Ghost Matter](items-blocks-machines/nomai_materials.md) — 5 × 5 × 5 surface gravity/lift crystals and water-suppressed hazardous catalyst.
- [Folded Buildings](items-blocks-machines/folded_buildings.md) — Order complete building packages via ME or seal and relocate working multiblocks.
- [Building Access Terminal](items-blocks-machines/building_access_terminal.md) — Remote GUI directory for up to 64 bound machines in the same dimension.

<SubPages icons={true} />
