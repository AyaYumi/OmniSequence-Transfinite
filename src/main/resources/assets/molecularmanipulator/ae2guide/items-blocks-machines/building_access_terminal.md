---
navigation:
  parent: omnisequence-index.md
  title: "Building Access Terminal"
  icon: molecularmanipulator:building_access_terminal
  position: 1005
item_ids:
- molecularmanipulator:building_access_terminal
---

# Building Access Terminal

<Row>
<ItemImage id="molecularmanipulator:building_access_terminal" scale="5" />
<BlockImage id="molecularmanipulator:matter_fabrication_controller" scale="4" />
<BlockImage id="molecularmanipulator:event_horizon_singularity_hub" scale="4" />
</Row>

The **Building Access Terminal** is a handheld directory that binds up to **64** supported OmniSequence machines and opens their native UIs remotely from anywhere in the **same dimension** — even beyond client render distance — as long as the target chunk is already loaded.

## Binding & Remote Access

1. **Bind:** Hold the terminal and **Sneak-right-click** a supported machine to add it to the terminal's list.
2. **Open:** **Right-click** air with the terminal to open the directory, then click any entry to open its live machine screen. Click **Return to Building List** in the top-left corner to switch machines.
3. **Remove:** Removes the bookmark from this terminal only; never breaks the machine or clears its inventory.

- **Constraints:** Same dimension only; the terminal **never force-loads chunks**; keep the terminal in its original inventory slot while a remote menu is open (moving it closes the session). All normal machine power, ME, formation, and permission rules still apply.

## Supported Targets

<ItemGrid>
<ItemIcon id="molecularmanipulator:molecular_manipulator" />
<ItemIcon id="molecularmanipulator:molecular_center_controller" />
<ItemIcon id="molecularmanipulator:matter_fabrication_controller" />
<ItemIcon id="molecularmanipulator:star_computation_engine_core" />
<ItemIcon id="molecularmanipulator:omni_computation_controller" />
<ItemIcon id="molecularmanipulator:compact_singularity_hub" />
</ItemGrid>

- [Molecular Sequence Rewrite Array](molecular_sequence_rewrite_array.md), [Sequence Array Controller](sequence_array_controller.md), and [Sequence Auto Crafter](molecular_auto_crafter.md).
- [Matter Fabrication Well](matter_fabrication_well.md) controller, all four [Fabrication Ports](matter_fabrication_ports.md), and [Pattern Assemblies](matter_fabrication_pattern_assembly.md).
- [Star Computation Engine](star_computation_engine.md) core (an unformed core can be bound directly, but cannot be opened until formed; formed casings, observation ports, and valid ring anchors also bind to their core).
- Multiblock [Omni Computation Core](omni_computation_core.md), [Event Horizon Singularity Hub](event_horizon_singularity_hub.md), and [Compact Singularity Hub](compact_singularity_hub.md).

Not bindable: [Transfinite Compute Nexus](transfinite_compute_nexus.md), [Star Sea Calculation Mainframe](star_sea_calculation_mainframe.md), and decorative structure blocks without a GUI.

## Recipe

<RecipeFor id="molecularmanipulator:building_access_terminal" />

## Troubleshooting

| Symptom | Cause & Fix |
| --- | --- |
| Entry shows unavailable | Verify you are in the **same dimension**, the target chunk is loaded, and a Star Computation Engine is formed. |
| Screen closes immediately | Keep the terminal in its original slot and ensure the target remains loaded and intact. |
| Directory full (64 entries) | Remove obsolete entries (e.g., relocated machines) before binding new ones. |
