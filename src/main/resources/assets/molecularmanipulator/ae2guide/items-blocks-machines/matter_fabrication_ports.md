---
navigation:
  parent: items-blocks-machines/matter_fabrication_well.md
  title: "Fabrication Input and Output Ports"
  icon: molecularmanipulator:matter_fabrication_item_input
  position: 1
item_ids:
- molecularmanipulator:matter_fabrication_item_input
- molecularmanipulator:matter_fabrication_item_output
- molecularmanipulator:matter_fabrication_fluid_input
- molecularmanipulator:matter_fabrication_fluid_output
---

# Fabrication Input and Output Ports

<Row>
<BlockImage id="molecularmanipulator:matter_fabrication_item_input" scale="4" />
<BlockImage id="molecularmanipulator:matter_fabrication_item_output" scale="4" />
<BlockImage id="molecularmanipulator:matter_fabrication_fluid_input" scale="4" />
<BlockImage id="molecularmanipulator:matter_fabrication_fluid_output" scale="4" />
</Row>

From left to right: **Item Input Port**, **Item Output Port**, **Fluid Input Port**, and **Fluid Output Port**. They provide manual and pipe-based I/O for a formed [Matter Fabrication Well](matter_fabrication_well.md) before or alongside [Pattern Assemblies](matter_fabrication_pattern_assembly.md). All four craft directly with no research required.

## Installation & Bay Rules

- **Service bays:** Ports share the well's **44 designated casing bays** with Pattern Assemblies. Hold a port to see cyan valid slots and orange occupied slots, then replace the highlighted casing block.
- **One active port per type:** The controller binds at most **one port of each of the four types** (the first installed in bay scan order). Installing duplicate ports of the same type has no effect.
- **Recipe coverage:** Every input and output type required by a manual recipe must have its matching port installed. Manual ports cannot process recipes requiring generic AE resources (such as Star Signal Flow) or shared catalysts — use a [Pattern Assembly](matter_fabrication_pattern_assembly.md) for those.

## Storage & Fluid Interaction

| Port | Buffer Capacity | External Automation |
| --- | --- | --- |
| Item Input Port | 16 item slots (4 × 4) | Insert only (`IItemHandler`) |
| Item Output Port | 16 item slots (4 × 4) | Extract only + optional Auto-Output |
| Fluid Input Port | 4 independent tanks × **2,147,483,647 mB** | Fill only (merges into matching tank first) |
| Fluid Output Port | 4 independent tanks × **2,147,483,647 mB** | Drain only + optional Auto-Output |

- **Manual fluid tank clicks:**
  - **Left-click** a fluid tank with a fluid container: unidirectional by port type (empties into a Fluid Input tank, fills from a Fluid Output tank).
  - **Right-click** a fluid tank with a fluid container: **bidirectional** on both input and output ports — empties a filled container or fills an empty container (1 container per click, performs a real swap even in Creative mode and requires inventory space for the resulting container).
- **Return all to AE (Input Ports):** Transfers buffered ingredients back into the controller's connected ME network, leaving only items/fluids that do not fit.
- **Auto-Output (Output Ports):** Disabled by default (`0` sides selected). Enable **Auto-Output** and toggle any combination of the 6 world directions; transfers run every **5 ticks** into adjacent inventories/tanks without loading unloaded neighbor chunks.
- **Remote Connection sidebar:** Manages the parent well controller's [Sequence Wireless Hub](sequence_array_controller.md) binding rather than creating an independent link.
- **Persistence:** Breaking a port with non-empty contents, using AE dismantling, or folding the well preserves buffered items/fluids and auto-output settings.

## Recipes

<RecipeFor id="molecularmanipulator:matter_fabrication_item_input" />
<RecipeFor id="molecularmanipulator:matter_fabrication_item_output" />
<RecipeFor id="molecularmanipulator:matter_fabrication_fluid_input" />
<RecipeFor id="molecularmanipulator:matter_fabrication_fluid_output" />

## Troubleshooting

| Symptom | Cause & Fix |
| --- | --- |
| Port reports disconnected | Ensure the well is formed and online, and that the port replaces a highlighted service-bay casing (only one port per type is active). |
| Ingredients sit idle | Confirm the recipe is unlocked, no stray unmatched items sit in the Item Input Port, power is sufficient, and matching output ports have space. |
| Auto-Output does nothing | Enable **Auto-Output**, select the world face pointing at the target container, and verify the container accepts that item/fluid. |
