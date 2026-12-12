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

The Pattern Assembly adds ME autocrafting to the [Fabrication Well](matter_fabrication_well.md). Each assembly holds **36 patterns** and uses its well's research unlocks, parallelism and speed bonuses.

The assembly does not use an AE2 channel; only the well controller uses one.

<Row>
<BlockImage id="molecularmanipulator:matter_fabrication_pattern_assembly" scale="4" />

<ItemImage id="ae2:pattern_encoding_terminal" scale="4" />

<ItemImage id="ae2:pattern_access_terminal" scale="4" />
</Row>

## Installation and encoding

1. Complete tier 1, fabricate an assembly and install it in a well service position.
2. Choose an unlocked fabrication recipe in JEI. Encode all consumed ingredients and products, with their quantities, in a **processing pattern**.
3. Insert the pattern and check that the well is formed and connected to online ME.
4. Request the product from an ME terminal. The assembly processes delivered ingredients and returns products to ME.

Manage multiple assemblies through a Pattern Access Terminal. Naming them makes them easier to identify. Assemblies accept items, fluids and other AE resources required by recipes.

Opening an assembly from a compatible crafting monitor takes you to the same screen as right-clicking the block. Returning from a submenu brings you back to that assembly.

## Uploading from JEI

Open a fabrication recipe in JEI from a **Pattern Encoding Terminal**, then select **Encode and upload to fabrication well**. This uses one blank pattern from the terminal, or from its connected ME network if the local slot is empty, encodes the recipe quantities and uploads it to a formed well belonging to your team. It prefers the nearest assembly with space in your dimension.

Keep the destination chunk loaded. A failed upload never uses a blank pattern. Check for a free slot, a duplicate pattern, or a missing blank.

**Encode and upload to fabrication well** finds the well by team, even if you rename the assembly. It works without EAEP. The separate automatic selection feature in Forge EAEP 1.6.2 may miss renamed assemblies.

Wells bind to the placer's FTB team when placed, or to the individual without FTB Teams. Re-place the controller to change its team binding. If no upload destination is found, check team ownership, formation and chunk loading.

## Catalysts

Place required catalysts in an assembly's **Catalysts** page. Each assembly has **36 catalyst slots**. Linked, loaded assemblies in the same well share these items.

Catalysts are retained and excluded from processing patterns. For example, encode the water, lightning and other consumed resources for a crystal catalyzing recipe, then store its crystal block in the catalyst page. Ghost Matter used to fabricate Gravity Crystals works the same way. Larger batches do not require more catalysts.

Missing catalysts prevent new work from starting. Accepted work retains materials and progress until the catalyst returns. Re-encode any pattern that lists a catalyst as a consumed ingredient.

## Caches and tasks

| Page | Contents |
| --- | --- |
| Patterns | Processing patterns available to ME |
| Input cache | Accepted materials awaiting processing |
| Output cache | Products waiting for ME capacity |
| Catalysts | Reusable items for recipes in this well |

Crafting CPUs from Neo ECO AE Extension 20.5.11 or later can send materials for several crafts at once. Other CPUs need batch support to do this. Research, available materials, power, and output space determine how fast the well works.

The Transfinite Compute Nexus can send all the materials ready for an order at once. The assembly can hold about **9.22 quintillion** units of each resource. The amount it accepts depends on the recipe's inputs and outputs and the space left in the assembly. The well draws power as it works, not for the entire order up front.

**Return Unstarted Ingredients** refunds only batches that have not started. Active work is retained. If ME storage is full, products wait in the output cache until space is available.

Normal assembly removal retains patterns, catalysts, tasks and caches. Reinstall it and restore the structure, network and power to continue.

## Recipes

<RecipeFor id="molecularmanipulator:matter_fabrication_pattern_assembly" fallbackText="No recipe is available in this pack. Check JEI and research requirements." />
