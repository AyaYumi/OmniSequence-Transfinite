---
navigation:
  parent: omnisequence-index.md
  title: "Molecular Sequence Rewrite Array"
  icon: molecularmanipulator:molecular_manipulator
  position: 1000
item_ids:
- molecularmanipulator:molecular_manipulator
---

# Molecular Sequence Rewrite Array

<Row>
<BlockImage id="molecularmanipulator:molecular_manipulator" scale="4" />
<ItemImage id="ae2:crafting_pattern" scale="4" />
<ItemImage id="ae2:smithing_table_pattern" scale="4" />
<ItemImage id="ae2:stonecutting_pattern" scale="4" />
</Row>

The **Molecular Sequence Rewrite Array** is a single-block AE2 crafting provider and high-speed batch crafter. It holds **360 pattern slots** (10 pages × 36 slots) and executes **Crafting**, **Smithing Table**, and **Stonecutting** patterns internally without needing adjacent [Molecular Assemblers](ae2:items-blocks-machines/molecular_assembler.md).

## Unlock Requirements

Crafting this single-block machine requires **both** progression unlocks by default:
1. **Tier III: Sequence Engineering** in [Fabrication Research](matter_fabrication_research.md).
2. **Single-Block Integration** (**0 bit**) manually unlocked at actual **L3** on a [Star Computation Engine](star_computation_engine.md).

## Capabilities & Specs

- **Pattern capacity:** **360 slots** across 10 pages, also exposed in 128-slot segments on the Pattern Access Terminal. Use [Pattern Providers](ae2:items-blocks-machines/pattern_provider.md) for machine **Processing Patterns** — this block only executes crafting, smithing, and stonecutting recipes.
- **Batch crafting:** The [Star Computation Engine](star_computation_engine.md) on the same network sets the limit per tick: 1 craft at L0, 268,435,456 at L9, and no fixed limit at overclocked L9. The array returns containers and reusable catalysts. Tools that lose a fixed amount of durability per craft also work. Large orders that use tools may take a few extra ticks.
- **Power & channels:** **8 AE/t** idle, **1 AE2 channel**. Supports wireless ME via a [Sequence Wireless Hub](sequence_array_controller.md) (+**512 AE/t**).
- **Persistence & cancellation:** Canceling a CPU job halts unstarted crafts and returns unused inputs while preserving completed outputs waiting for ME space. Breaking the block retains its patterns, buffered items, and wireless binding.

## Recipe

<RecipeFor id="molecularmanipulator:molecular_manipulator" fallbackText="Check JEI for the Fabrication Well recipe, ingredients and research requirements." />

## Troubleshooting

| Symptom | Cause & Fix |
| --- | --- |
| Recipe locked in Fabrication Well | Complete **Tier III: Sequence Engineering** on the well AND manually unlock L3 **Single-Block Integration** on a Star Computation Engine. |
| Terminal shows no craftable item | Verify the machine is powered, has 1 free channel, and holds encoded Crafting/Smithing/Stonecutting patterns (plus an available Crafting CPU on the network). |
| Crafted items do not return | Free space in ME storage for both main outputs and returned containers/tools; buffered outputs retry automatically. |
