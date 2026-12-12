---
navigation:
  parent: items-blocks-machines/matter_fabrication_well.md
  title: "Fabrication Pattern Assembly"
  icon: molecularmanipulator:matter_fabrication_pattern_assembly
  position: 2
item_ids:
- molecularmanipulator:matter_fabrication_pattern_assembly
---

# Fabrication Pattern Assembly

<Row>
<BlockImage id="molecularmanipulator:matter_fabrication_pattern_assembly" scale="4" />
<ItemImage id="ae2:pattern_encoding_terminal" scale="4" />
<ItemImage id="ae2:pattern_access_terminal" scale="4" />
</Row>

Install a **Matter Fabrication Pattern Assembly** in any of the **44 service bays** on a [Matter Fabrication Well](matter_fabrication_well.md) to order products through [ME Autocrafting](ae2:ae2-mechanics/autocrafting.md). Only the controller uses **1 channel**. Assemblies need no extra channels and accept items, fluids, and other ME resources such as [Star Signal Flow](star_signal_flow.md).

Unlocked by **Tier I: AE Foundation** in [Fabrication Research](matter_fabrication_research.md).

## Patterns and catalysts

| Tab | Contents | How it works |
| --- | --- | --- |
| **Patterns** | **36 slots** | Accepts encoded AE2 **Processing Patterns** matching unlocked well recipes. Visible in the Pattern Access Terminal and renamable. |
| **Catalysts** | **36 slots** | Put catalysts here, not in the pattern. All loaded assemblies in the same well share them. They are not consumed, so larger orders need no extra catalysts. |
| **Input** | Materials waiting for processing | Materials are kept separate for each order. **Return Pending Inputs** only returns materials for orders that have not started. |
| **Output** | Products and returned materials | The assembly sends them back to ME automatically. If storage is full, it keeps them until space opens up. |

<Row>
<ItemImage id="molecularmanipulator:ghost_matter" scale="4" />
<BlockImage id="molecularmanipulator:flawless_star_marrow_parent_rock" scale="4" />
</Row>

Examples of reusable catalysts: [Ghost Matter](nomai_materials.md) (for Gravity Crystals) and [Flawless Star Marrow Parent Rock](star_marrow_crystals.md) (for Signal-Induced Crystallization). Removing a required catalyst pauses waiting batches without losing inputs.

- **Processing order:** A well takes turns working on orders from each assembly. The [Star Computation Engine](star_computation_engine.md) on the same network sets the batch size. Deep research in the well sets the processing time.
- **Batch orders:** [Omni Computation Cores](omni_computation_core.md), [Transfinite Compute Nexuses](transfinite_compute_nexus.md), Neo ECO (21.3.1 or later), and Thunderbolt-compatible CPUs can send materials for multiple crafts at once. The well draws power as it works.
- **Moving and connecting:** Breaking an assembly keeps its patterns, catalysts, materials, and products. Use **Remote Connection** in the sidebar to link the whole well to a [Sequence Wireless Hub](sequence_array_controller.md).
- **Opening the assembly:** A compatible crafting monitor opens the same screen as right-clicking the block. Returning from a submenu takes you back to that assembly.

## JEI Pattern Upload

While viewing a well recipe in JEI from an AE2 Pattern Encoding Terminal, click **Encode & Upload to Well**:
- The pattern includes all materials the recipe uses and everything it produces, including fluids, other ME resources, and byproducts. It leaves out catalysts.
- Consumes **1 Blank Pattern** from the terminal's local slot first, then from ME storage.
- Targets the closest loaded, formed, **same-team** Pattern Assembly in the same dimension with a free slot. Rejects duplicates across matching same-team assemblies without spending a blank pattern.
- **ExtendedAE Plus 1.6.4.1** can also find renamed assemblies when choosing where to upload a pattern.

## Recipe

<RecipeFor id="molecularmanipulator:matter_fabrication_pattern_assembly" />

## Troubleshooting

| Symptom | Cause & Fix |
| --- | --- |
| JEI upload finds no assembly | Verify the well is formed, chunks are loaded, a pattern slot is free, and the well belongs to your team. |
| Pattern accepted but batch waits | Check the well's research unlock, ME power, and required catalysts in the **Catalysts** tab (never encode catalysts as consumed inputs). |
| Products not returning to ME | Free item/fluid/signal storage space in ME and inspect the **Output** tab. |
