---
navigation:
  parent: omnisequence-index.md
  title: "Sequence Auto Crafter"
  icon: molecularmanipulator:molecular_auto_crafter
  position: 1040
item_ids:
- molecularmanipulator:molecular_auto_crafter
---

# Sequence Auto Crafter

<Row>
<BlockImage id="molecularmanipulator:molecular_auto_crafter" scale="4" />
<ItemImage id="ae2:crafting_pattern" scale="4" />
<ItemImage id="ae2:smithing_table_pattern" scale="4" />
<ItemImage id="ae2:stonecutting_pattern" scale="4" />
</Row>

The **Sequence Auto Crafter** continuously maintains stock targets for up to **9 Crafting, Smithing Table, or Stonecutting patterns** directly from your [ME Network](ae2:ae2-mechanics/me-network-connections.md) — **without** using a crafting CPU or advertising patterns to terminals. Unlocked by **Tier I: AE Foundation** in [Fabrication Research](matter_fabrication_research.md) (no Star Research required).

## Slot Configuration & Ingredient Reserves

Each of the **9 slots** has its own enable toggle and configuration screen (click the gear icon or right-click the pattern):
- **Product Limit:** Stops crafting once stock reaches this threshold. **`0` means unlimited** — disable the slot or remove the pattern to stop crafting.
- **Ingredient Reserves (up to 9 inputs):** Sets a minimum reserve floor per ingredient (`0` = no reserve). The crafter only consumes stock strictly above the reserve and never auto-orders missing sub-ingredients.
- **Exact-first substitution:** For Crafting patterns with substitutions enabled, the crafter always attempts the exact encoded inputs above reserves first, falling back to fuzzy substitutes only when exact stock is insufficient.
- **Commit edits:** Click **Set**, **Save All**, or press **Enter** to save numeric inputs (leaving the screen without submitting discards edits).

## Output & Stock-Counting Modes

<Row>
<BlockImage id="molecularmanipulator:molecular_auto_crafter" scale="3" />
<BlockImage id="minecraft:chest" scale="3" />
</Row>

Ingredients are always drawn from ME storage. Products and returned containers can be routed two ways:

| Output Mode | Stock Count Mode | Behavior |
| --- | --- | --- |
| **ME Output** (default) | ME Network Stock | Inserts products & remainders into ME and compares against ME stock. |
| **Adjacent Container Output** | **Actual Output Destination Stock** (default) | Pushes products & remainders to enabled adjacent container faces and counts stock inside those enabled adjacent containers. |
| **Adjacent Container Output** | **ME Network Stock** | Pushes to adjacent containers while gating production on ME stock count. |

- **Power and speed:** Uses **1 channel** and **128 AE/t** while idle, plus the usual AE2 power cost for crafting. Upgrade the [Star Computation Engine](star_computation_engine.md) on the same network to make more per tick. If materials run out or storage fills up, the crafter retries after 5 ticks, then 10, then every 20 ticks.
- **Wireless & persistence:** Supports [Sequence Wireless Hub](sequence_array_controller.md) binding (+**512 AE/t**). Breaking the block retains patterns, settings, and wireless binding.
- **See also:** The [Sequence Array](sequence_array_controller.md) includes 9 built-in ME-outputting auto-stocking slots using the exact same rules.

## Recipe

<RecipeFor id="molecularmanipulator:molecular_auto_crafter" fallbackText="Check JEI for the Fabrication Well recipe, ingredients and research requirements." />

## Troubleshooting

| Symptom | Cause & Fix |
| --- | --- |
| Not crafting | Check power, 1 free channel, slot enabled, and confirm numbers were committed with **Set / Save All / Enter**. |
| Waiting for ingredients despite ME stock | Check each ingredient's reserve floor; stock at or below the reserve is protected. |
| Keeps crafting when adjacent chest is full | Switch stock counting to **Actual Output Destination Stock** and ensure enabled output faces match the chest. |
