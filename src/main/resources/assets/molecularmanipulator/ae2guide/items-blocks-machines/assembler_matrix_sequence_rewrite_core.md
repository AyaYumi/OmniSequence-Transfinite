---
navigation:
  parent: omnisequence-index.md
  title: "Assembler Matrix Sequence Rewrite Core"
  icon: molecularmanipulator:assembler_matrix_molecular_core
  position: 1010
item_ids:
- molecularmanipulator:assembler_matrix_molecular_core
---

# Assembler Matrix Sequence Rewrite Core

<Row>
<BlockImage id="molecularmanipulator:assembler_matrix_molecular_core" scale="4" />
<BlockImage id="extendedae:assembler_matrix_pattern" scale="4" />
<BlockImage id="extendedae:assembler_matrix_frame" scale="4" />
</Row>

The **Assembler Matrix Sequence Rewrite Core** is an internal processing upgrade for an **ExtendedAE Assembler Matrix**. It is **not** a standalone machine: install it inside a formed Assembler Matrix in any **Craft Core** position to replace standard matrix crafting with OmniSequence's high-parallel batch and tool-wear execution engine.

Unlocked by **Tier III: Sequence Engineering** in [Fabrication Research](matter_fabrication_research.md) (its recipe requires a [Molecular Sequence Rewrite Array](molecular_sequence_rewrite_array.md)).

## Installation & Behavior

- **Placement:** Build a standard ExtendedAE Assembler Matrix (frames, walls/glass, Pattern Cores for storing patterns) and place **one** Rewrite Core in an interior Craft Core slot. Patterns remain in the matrix's **Pattern Cores** — this block has no pattern slots of its own.
- **Execution:** Intercepts compatible crafting, smithing, and stonecutting jobs dispatched to the matrix's Pattern Cores and executes them in batches up to the same-network [Star Computation Engine](star_computation_engine.md) sequence parallel limit. Supports container remainders, reusable catalysts, and deterministic durability tools.
- **Power & channels:** Draws **16 AE/t** idle as part of the Assembler Matrix cluster's ME connection.
- **Relocation & cancellation:** Canceling a CPU job halts unstarted crafts and refunds unused inputs/tools while retaining completed outputs waiting for ME storage. Breaking the core preserves buffered contents so reinstalling it into a formed matrix resumes delivery.

## Recipe

<RecipeFor id="molecularmanipulator:assembler_matrix_molecular_core" fallbackText="Check JEI for the Fabrication Well recipe, ingredients and research requirements." />

## Troubleshooting

| Symptom | Cause & Fix |
| --- | --- |
| Does nothing when placed alone | Must be installed inside a formed ExtendedAE Assembler Matrix; for a single-block alternative, use the [Molecular Sequence Rewrite Array](molecular_sequence_rewrite_array.md). |
| Matrix fails to form | Check ExtendedAE frame/wall rules and ensure Pattern Cores are still present (the Rewrite Core replaces Craft Cores, not Pattern Cores). |
| Crafting stalls | Ensure an available Crafting CPU is on the network, ingredients are stocked, and ME has room for outputs and returned containers. |
