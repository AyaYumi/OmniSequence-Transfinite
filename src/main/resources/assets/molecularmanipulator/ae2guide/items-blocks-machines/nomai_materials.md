---
navigation:
  parent: omnisequence-index.md
  title: "Gravity Crystals and Ghost Matter"
  icon: molecularmanipulator:gravity_crystal
  position: 1120
item_ids:
- molecularmanipulator:gravity_crystal
- molecularmanipulator:ghost_matter
---

# Gravity Crystals and Ghost Matter

<Row>
<ItemImage id="molecularmanipulator:gravity_crystal" scale="5" />
<ItemImage id="molecularmanipulator:ghost_matter" scale="5" />
</Row>

Unlocked by the optional **Special: Exotic Matter Studies** branch in [Fabrication Research](matter_fabrication_research.md) (after Tier I: AE Foundation).

## Gravity Crystal

A zero-power directional gravity emitter mountable on floors, walls, or ceilings:
- **Field volume:** **5 × 5 × 5** cube centered on the crystal; blocked by solid collision blocks.
- **Attract mode (default):** Rotates eligible players' gravity toward the crystal's mounting surface (enabling wall/ceiling walking and zeroing fall distance) and pulls other living entities and dropped items inward.
- **Repel mode:** **Empty-hand right-click** toggles to Repel, pushing players, mobs, and items along the crystal's facing direction (ideal for vertical lifts) without rotating player gravity.
- **Redstone & exclusions:** A **redstone signal** disables the field (light level drops from `10` to `2`). Spectators and creative-flying players are unaffected; player gravity rotation also yields while swimming, riding, sleeping, elytra-gliding, or under active **Antarchy** gravity control.

## Ghost Matter

**Ghost Matter** is both a non-consumed catalyst for fabricating Gravity Crystals (safe inside inventories and Pattern Assembly **Catalyst** tabs) and a hazardous placeable deposit:
- **Hazard zone:** Requires a solid supporting block below; deals **1 damage every 5 ticks** (bypasses armor, cooldown, knockback, and flinch) to living entities within a **3 × 3 × 3** zone (blocked by solid walls; creative/spectator players and items are immune).
- **Water suppression:** Source or flowing water waterlogs the deposit and suppresses both damage and light (`7 → 0`) while submerged. Draining the water restores the hazard.
- **Removal:** Indestructible by mining in survival. Breaking its supporting block shatters it with **no item drop**, leaving an invisible dispersing hazard mist for **60 seconds** (1,200 ticks) that can still be suppressed with water while it fades.

## Fabrication Recipes

Place 1 Ghost Matter in any [Pattern Assembly](matter_fabrication_pattern_assembly.md) **Catalyst** tab to fabricate Gravity Crystals without consuming it.

<RecipeFor id="molecularmanipulator:ghost_matter" />
<RecipeFor id="molecularmanipulator:gravity_crystal" />
