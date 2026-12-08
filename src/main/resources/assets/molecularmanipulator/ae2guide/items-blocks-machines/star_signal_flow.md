---
navigation:
  parent: omnisequence-index.md
  title: "Star Signal Storage"
  icon: molecularmanipulator:star_signal_storage_cell
  position: 1220
item_ids:
- molecularmanipulator:star_signal_storage_component
- molecularmanipulator:star_signal_storage_cell
- molecularmanipulator:creative_star_signal_disk
---

# Star Signal Storage

<Row>
<ItemImage id="molecularmanipulator:star_signal_storage_component" scale="5" />
<ItemImage id="molecularmanipulator:star_signal_storage_cell" scale="5" />
<ItemImage id="molecularmanipulator:creative_star_signal_disk" scale="5" />
</Row>

From left to right: **Star Signal Storage Component**, **Star Signal Storage Cell**, and **Creative Star Signal Disk**.

**Star Signal Flow** is a dedicated ME resource type measured in **bits** (8 bits per storage byte). Like other specialized [AE2 Storage Cells](ae2:items-blocks-machines/storage_cells.md), standard item or fluid cells cannot hold Star Signal Flow.

## Storage Cell Specifications

| Item | Capacity | Types | Idle Drain | Availability |
| --- | --- | ---: | ---: | --- |
| **Star Signal Storage Cell** | **256 MiB** (`2,147,483,640` bits net) | 1 | `0.5 AE/t` | Survival (crafting table from Component) |
| **Creative Star Signal Disk** | Infinite (displays ~`2.1G`) | 1 | `0 AE/t` | Creative / command only |

- **Usage:** Place a cell in an ME Drive or ME Chest on the same network as your [Star Sea Calculation Mainframe](star_sea_calculation_mainframe.md), [Star Computation Engine](star_computation_engine.md) (for overclocking), and [Matter Fabrication Pattern Assembly](matter_fabrication_pattern_assembly.md) (for Signal-Induced Crystallization).
- **Terminal visibility:** If stored Star Signal Flow does not appear in your ME Terminal, open **Configure Visible Types** on the terminal sidebar and enable **Star Signal Flow**.

## Recipes

The **Star Signal Storage Component** is fabricated in the [Matter Fabrication Well](matter_fabrication_well.md) after **Tier II: Star Marrow Materials** (no Star Signal required to craft the component or cell):

<RecipeFor id="molecularmanipulator:star_signal_storage_component" />
<RecipeFor id="molecularmanipulator:star_signal_storage_cell" />
