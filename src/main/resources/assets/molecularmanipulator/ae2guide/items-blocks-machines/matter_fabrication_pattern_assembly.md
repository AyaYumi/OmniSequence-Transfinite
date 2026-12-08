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

The **Matter Fabrication Pattern Assembly** connects a formed [Matter Fabrication Well](matter_fabrication_well.md) directly to [ME Autocrafting](ae2:ae2-mechanics/autocrafting.md). Installed in any of the well's **44 service bays**, it consumes **0 AE2 channels** (only the controller uses 1 channel) and accepts items, fluids, and any registered generic AE resource (including [Star Signal Flow](star_signal_flow.md)).

Unlocked by **Tier I: AE Foundation** in [Fabrication Research](matter_fabrication_research.md).

## Slots, Shared Catalysts & Queueing

| Tab | Capacity | Behavior |
| --- | --- | --- |
| **Patterns** | **36 slots** | Accepts encoded AE2 **Processing Patterns** matching unlocked well recipes. Visible in the Pattern Access Terminal and renamable. |
| **Catalysts** | **36 slots** | Non-consumed prerequisites shared across **all loaded Pattern Assemblies** in the same formed well. Never scaled by batch size and never encoded into patterns. |
| **Input** | Persistent `AEKey + long` buffer | Holds received crafting inputs grouped by job UUID. **Return Pending Inputs** refunds queued (unstarted) jobs only. |
| **Output** | Persistent `AEKey + long` buffer | Automatically returns completed products and refunds to ME; retains overflow safely until space frees up. |

<Row>
<ItemImage id="molecularmanipulator:ghost_matter" scale="4" />
<BlockImage id="molecularmanipulator:flawless_star_marrow_parent_rock" scale="4" />
</Row>

Examples of reusable catalysts: [Ghost Matter](nomai_materials.md) (for Gravity Crystals) and [Flawless Star Marrow Parent Rock](star_marrow_crystals.md) (for Signal-Induced Crystallization). Removing a required catalyst pauses waiting batches without losing inputs.

- **Execution order:** Multiple Pattern Assemblies can be installed in one well; the controller advances one active assembly batch at a time in round-robin order while honoring the well's research parallelism and same-network [Star Computation Engine](star_computation_engine.md) speed.
- **Batch CPUs:** Supports atomic `long`-count batch submissions from [Omni Computation Cores](omni_computation_core.md), [Transfinite Compute Nexuses](transfinite_compute_nexus.md), Neo ECO (`21.3.1+`), and Thunderbolt-compatible CPUs. Power is drawn progressively during fabrication rather than upfront.
- **Persistence & wireless:** Breaking a Pattern Assembly retains its patterns, catalysts, queued inputs, and outputs. Its **Remote Connection** sidebar edits the parent well controller's [Sequence Wireless Hub](sequence_array_controller.md) binding.

## JEI Pattern Upload

While viewing a well recipe in JEI from an AE2 Pattern Encoding Terminal, click **Encode & Upload to Well**:
- Encodes the authoritative server recipe (consumable items, fluids, generic AE resources, and all outputs; catalysts are omitted automatically).
- Consumes **1 Blank Pattern** from the terminal's local slot first, then from ME storage.
- Targets the closest loaded, formed, **same-team** Pattern Assembly in the same dimension with a free slot. Rejects duplicates across matching same-team assemblies without spending a blank pattern.
- Automatic provider selection and upload integration with **ExtendedAE Plus** targets exact version **`1.6.4.1`** (supporting renamed assemblies).

## Recipe

<RecipeFor id="molecularmanipulator:matter_fabrication_pattern_assembly" />

## Troubleshooting

| Symptom | Cause & Fix |
| --- | --- |
| JEI upload finds no assembly | Verify the well is formed, chunks are loaded, a pattern slot is free, and the well belongs to your team. |
| Pattern accepted but batch waits | Check the well's research unlock, ME power, and required catalysts in the **Catalysts** tab (never encode catalysts as consumed inputs). |
| Products not returning to ME | Free item/fluid/signal storage space in ME and inspect the **Output** tab. |
