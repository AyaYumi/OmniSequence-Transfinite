---
navigation:
  parent: omnisequence-index.md
  title: "Simulation Lantern"
  icon: molecularmanipulator:simulation_lantern
  position: 1215
item_ids:
- molecularmanipulator:simulation_lantern
---

# Simulation Lantern

<Row>
<ItemImage id="molecularmanipulator:simulation_lantern" scale="6" />
<BlockImage id="molecularmanipulator:simulation_lantern" scale="4" />
</Row>

The **Simulation Lantern** requires no fuel or AE power. It initiates a personal **Simulation** session used to harvest permanent [Flawless Star Marrow Parent Rock](star_marrow_crystals.md) and to enter the **Detached Signal Realm**.

## Controls (Default Keybindings)

| Action | Key / Input | Notes |
| --- | --- | --- |
| Ignite / Extinguish | **B** | Toggles held lantern (or looked-at placed lantern if none held). Extinguishing a lit lantern exits your simulation. |
| Enter Simulation | Hold **G** (~1 s / 20 ticks), then release | Must hold a lit lantern out of water. |
| Place on Ground | **V** | Places held lantern onto a solid top surface (normal right-click does not place it). |
| Pick Up | Empty-hand right-click | Retrieves a placed lantern from the ground. |
| Move to Offhand | **F** | Allowed during simulation so you can equip a pickaxe. |

- **Light radius & wireframe:** Both held and placed lit lanterns illuminate a **10-block** radius. Stepping outside all Simulation Lantern light reveals green simulation wireframes in the dark.
- **Inventory lock & exit conditions:** While active, a held lantern cannot be dropped, hotbar-scrolled away, or moved in containers (press **V** to place it or **F** to swap hands). Entering water while holding a lit lantern, waterlogging a placed lantern, dying, logging out, or changing dimensions ends the simulation.

## Harvesting Flawless Star Marrow Parent Rock

<Row>
<ItemImage id="molecularmanipulator:flawed_star_marrow_parent_rock" scale="4" />
<ItemImage id="molecularmanipulator:simulation_lantern" scale="4" />
<ItemImage id="molecularmanipulator:flawless_star_marrow_parent_rock" scale="4" />
</Row>

1. Ignite the lantern (**B**), hold **G** for 1 second to enter simulation, and swap the lantern to your offhand (**F**) or place it down (**V**).
2. **Manually mine a Flawed Star Marrow Parent Rock** with a pickaxe (creative pick-block also works; automated/fake-player breakers do not).
3. The drop permanently transmutes into a non-degrading **Flawless Star Marrow Parent Rock** (even outside the 10-block light radius, as long as simulation is active).

## Entering the Detached Signal Realm

The **Detached Signal Realm** is a persistent void dimension ideal for [Star Sea Calculation Mainframes](star_sea_calculation_mainframe.md). It generates a **single Bedrock block** at `(0, 64, 0)` on first arrival, so bring building blocks.

1. Enter simulation, place your lantern down (**V**), and step **outside all lit Simulation Lanterns' 10-block radii** (including other players' lanterns) while keeping simulation active.
2. Jump into the bottom void of your current dimension (`Y < minBuildHeight - 32`). You arrive safely before taking void damage and exit simulation automatically.
3. **Realm physics:** Permanent midnight with no weather; local simulation speed alternates between **0.5×** and **2×** every random **5–15 seconds** (100–300 global ticks), affecting players, mobs, and machines in that dimension.

## Returning Home

Jump into the void in the realm. Below **`Y = -96`**, **Signal Lost** returns you and your items to your previous dimension before you take void damage. You need neither a lantern nor an active simulation. You land near your last footing when possible. If there is no safe landing or no return record, the realm looks for a safe spot near the Overworld spawn.

## Recipe

<RecipeFor id="molecularmanipulator:simulation_lantern" fallbackText="Check JEI for the Simulation Lantern recipe." />
