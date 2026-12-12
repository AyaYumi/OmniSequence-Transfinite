---
navigation:
  parent: omnisequence-index.md
  title: "Black Holes and White Holes"
  icon: molecularmanipulator:black_hole
  position: 1110
item_ids:
- molecularmanipulator:black_hole
- molecularmanipulator:white_hole
- molecularmanipulator:miniature_supernova
---

# Black Holes and White Holes

<Row>
<ItemImage id="molecularmanipulator:black_hole" scale="6" />
<ItemImage id="molecularmanipulator:white_hole" scale="6" />
<ItemImage id="molecularmanipulator:miniature_supernova" scale="6" />
</Row>

From left to right: **Miniature Black Hole** (intake, light level 4), **Miniature White Hole** (exit, light level 15), and **Miniature Supernova** (non-placeable endgame crafting component for the [Event Horizon Singularity Hub](event_horizon_singularity_hub.md) and White Hole Resource Core).

Black and White Holes unlock in **Tier IV: Event Horizon Materials**; Miniature Supernova unlocks in **Tier V: Stellar Cores**. Miniature Black Holes are also placed inside Singularity Hubs to generate Sequence Matter (see [Singularity Matter Duplication](singularity_matter_duplication.md)).

## Teleportation Mechanics

- **Ownership:** Both blocks belong to the team of the player who placed them, or to that player without FTB Teams. Place them again after changing teams.
- **Pull & capture:** When a loaded, same-dimension, same-team **Miniature White Hole** exists, each **Miniature Black Hole** pulls all non-player entities (dropped items, mobs, projectiles) within a **24 × 24 × 24** box (radius **12 blocks**). Entities reaching within **1.35 blocks** of center teleport to **0.85 blocks above** the **nearest** matching White Hole with slight upward velocity (no duplication). **Players are never pulled or teleported.**
- **Chunk loading:** A **Miniature White Hole always keeps its chunk loaded**, even if the server turns off automatic chunk loading for other machines. A Miniature Black Hole only pulls entities while its chunk is loaded. It does not load the chunk itself.
- **No cables or power required:** Leave open space or containment above White Holes if transporting mobs.

## Recipes

All three are fabricated in the [Matter Fabrication Well](matter_fabrication_well.md) (400 ticks / 20 s base, 4,096 AE/t; requires a [Pattern Assembly](matter_fabrication_pattern_assembly.md) due to AE generic inputs).

<RecipeFor id="molecularmanipulator:black_hole" fallbackText="Check JEI for the well recipe and research requirements." />
<RecipeFor id="molecularmanipulator:white_hole" fallbackText="Check JEI for the well recipe and research requirements." />
<RecipeFor id="molecularmanipulator:miniature_supernova" fallbackText="Check JEI for the well recipe and research requirements." />

## Troubleshooting

| Symptom | Cause & Fix |
| --- | --- |
| Black Hole does not pull | Ensure a same-dimension, same-team White Hole exists and the Black Hole's chunk is loaded; re-place both after changing teams. |
| Entities exit at the wrong White Hole | Black Holes always route to the **nearest** loaded same-team White Hole. |
