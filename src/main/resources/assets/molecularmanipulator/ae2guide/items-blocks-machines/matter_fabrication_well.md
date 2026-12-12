---
navigation:
  parent: omnisequence-index.md
  title: "Matter Fabrication Well"
  icon: molecularmanipulator:matter_fabrication_controller
  position: 900
item_ids:
- molecularmanipulator:matter_fabrication_controller
- molecularmanipulator:matter_fabrication_casing
- molecularmanipulator:matter_fabrication_glass
- molecularmanipulator:matter_fabrication_coil
- molecularmanipulator:matter_fabrication_stabilizer
- molecularmanipulator:matter_fabrication_core
---

# Matter Fabrication Well

<ItemGrid>
<ItemIcon id="molecularmanipulator:matter_fabrication_controller" />
<ItemIcon id="molecularmanipulator:matter_fabrication_casing" />
<ItemIcon id="molecularmanipulator:matter_fabrication_glass" />
<ItemIcon id="molecularmanipulator:matter_fabrication_coil" />
<ItemIcon id="molecularmanipulator:matter_fabrication_stabilizer" />
<ItemIcon id="molecularmanipulator:matter_fabrication_core" />
</ItemGrid>

The **Matter Fabrication Well** is the foundational multiblock of OmniSequence. It runs per-well [Fabrication Research](matter_fabrication_research.md) to unlock progression recipes and processes materials either through [Input/Output Ports](matter_fabrication_ports.md) or via [Fabrication Pattern Assemblies](matter_fabrication_pattern_assembly.md) connected to your [ME Network](ae2:ae2-mechanics/me-network-connections.md).

## Structure & Service Bays

- **Dimensions:** **41 × 41** footprint, **27 blocks** tall (controller sits at local Y + 2, 15 blocks forward of center).
- **Interior clearance:** The central fabrication field must remain empty. Check JEI's structure preview for exact material counts.
- **Auto-build:** Place the controller, enable **Projection** to inspect conflicts, and click **Build** (places up to **64 blocks/tick**, pulling from player inventory first and connected ME storage second). Alternatively, order a complete building package via a [Spatial Folding Assembler](folded_buildings.md).
- **44 service bays:** Replace specific highlighted casings with [Ports](matter_fabrication_ports.md) or [Pattern Assemblies](matter_fabrication_pattern_assembly.md) — **24** along the front step row and **20** around the central collar (5 per side). Holding a port or assembly highlights valid bays in cyan and occupied bays in orange. Placing them outside designated bays does not connect them.

## Power, Channels & Network Links

- **Channels:** **1 AE2 channel** on the controller for the entire well. Pattern Assemblies consume **0 channels** and bridge directly through the formed structure.
- **Idle power:** **16 AE/t** base. Research and fabrication draw additional AE/t while active; research and fabrication can run concurrently when power allows.
- **Wireless & Quantum links:**
  - **Remote Connection sidebar:** Bind to a same-team [Sequence Wireless Hub](sequence_array_controller.md) (+**512 AE/t** on the controller node; ports and assemblies manage the same controller binding).
  - **Quantum slot:** Insert a paired Quantum Entangled Singularity linked to a powered [Quantum Bridge](ae2:items-blocks-machines/quantum_bridge.md) (+**512 AE/t**, works even before formation to pull construction blocks).
- **Chunk loading:** If the server allows automatic chunk loading, the well keeps its chunks loaded during construction and while the structure is complete.

## Effects & Relocation

- **Effects button:** Toggles multiblock visuals (`0` Off, `1` Reduced, `2` Full) saved per controller without affecting throughput; **Shift-click** reverts to each viewer's client default.
- **Relocation:** Settle external ME crafting CPU tasks on the network, then click **Reclaim Package** and confirm within **3 seconds** to archive the formed well — including research progress, queued jobs, ports, assemblies, patterns, catalysts, and wireless binding — into a [Folded Building Package](folded_buildings.md). Breaking the controller directly also preserves its research, active jobs, and wireless binding.

## Controller Recipe

The controller, structure blocks, and manual ports require no research unlock.

<RecipeFor id="molecularmanipulator:matter_fabrication_controller" />

## Troubleshooting

| Symptom | Cause & Fix |
| --- | --- |
| Build stalls | Check missing materials, clear red projection conflicts, verify world height bounds (`Y - 2` to `Y + 24`), and keep chunks loaded. |
| Structure incomplete | Run **Check** in the controller; ensure ports and assemblies replace highlighted bay casings rather than sitting adjacent. |
| Offline / unpowered | Verify wired cable, wireless binding, or quantum singularity link, plus 1 free channel and sufficient ME power. |
| Fabrication will not start | Confirm the recipe's research branch is unlocked on this well, ingredients/catalysts are present, and output storage has space. |

## Related Pages

- [Fabrication Research](matter_fabrication_research.md)
- [Fabrication Input and Output Ports](matter_fabrication_ports.md)
- [Fabrication Pattern Assembly](matter_fabrication_pattern_assembly.md)
