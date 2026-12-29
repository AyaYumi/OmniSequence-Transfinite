# Star Research & Recipe Permissions (Datapack & KubeJS)

**Star Research** (`molecularmanipulator:star_research`) and **Recipe Permissions** (`molecularmanipulator:recipe_lock`) work together to let modpack authors gate crafting recipes behind permanent per-team research unlocked in the **Star Computation Engine (Nine-Ring Star Orrery)**. Locked recipes remain visible in JEI while the server denies execution until permission is satisfied. This system is independent from per-well [Matter Fabrication Well research](matter-research-api.md). Regular players do not need scripts; see [README.md](../README.md).

Current for **OmniSequence: Transfinite `26.1.0.0`** · **Minecraft `26.1.2` / NeoForge / Java 25**.
[中文版](star-research-and-permissions.zh-CN.md) · [API Index](README.md) · [Orrery Upgrades](star-orrery-upgrades.md)

Minecraft 26.1.2 uses data pack format `101.1`. The KubeJS snippets illustrate the JSON declarations; script integration has not been verified on this platform.

---

## 1. Default Node & Default Lock

- **Open by default:** Only recipes explicitly matched by at least one `recipe_lock` require Star Research.
- **Sole built-in fallback node (`StarResearchNodes`):**
  - ID: `molecularmanipulator:material` (**Single-Block Integration / 单方块集成**), `required_level: 3`, `information_cost: 0`, `prerequisites: []`, legacy permanent mask bit `1`.
  - Even with `0` cost, players must manually click **Unlock** (or run `/starresearch unlock`) on a formed, ME-online, same-team engine at **actual effective L3** so the server persists the unlock.
- **Sole bundled lock ([`data/molecularmanipulator/recipe/recipe_locks/material.json`](../src/main/resources/data/molecularmanipulator/recipe/recipe_locks/material.json)):**
  - ID: `molecularmanipulator:recipe_locks/material`, requires `molecularmanipulator:material` (`mode: "all"`).
  - Restricts **only** `molecularmanipulator:molecular_manipulator` (Molecular Sequence Rewrite Array, also requiring Tier III well research) and `molecularmanipulator:transfinite_compute_nexus` (Transfinite Compute Nexus, also requiring Tier VI well research and AdvancedAE).
  - Multiblock controllers (Matter Fabrication Well, Sequence Array, Omni-Computation Core) have **no** default Star Research lock.
- **Legacy nodes & overrides:** Legacy nodes `foundation`, `quantum`, `terminal`, and `transfinite` no longer ship default definitions, but existing saved IDs and mask bits remain intact and can be restored by re-declaring their exact IDs under `molecularmanipulator:`. Override `material` using exact ID `molecularmanipulator:material` (`data/molecularmanipulator/recipe/material.json`); `event.remove` cannot delete the built-in fallback. To lift the default single-block lock, remove `molecularmanipulator:recipe_locks/material` instead.

---

## 2. KubeJS & Datapack Examples

Save under `kubejs/server_scripts/star_research_permissions.js` (standard `event.custom(...)`, no KubeJS addon required):

```js
ServerEvents.recipes(event => {
  // 1) Star Research node (RecipeHolder ID is the node ID)
  event.custom({
    type: 'molecularmanipulator:star_research',
    title: 'Custom Star Research',
    required_level: 4,
    information_cost: 1024,
    prerequisites: ['molecularmanipulator:material']
  }).id('pack:custom')

  // 2) Lock rule demonstrating all five match selectors (mode defaults to "all")
  event.custom({
    type: 'molecularmanipulator:recipe_lock',
    requires: ['pack:custom'],
    mode: 'all',
    match: {
      recipe_ids: [
        'minecraft:iron_ingot_from_smelting_iron_ore',
        'minecraft:iron_ingot_from_smelting_raw_iron',
        'minecraft:iron_ingot_from_blasting_iron_ore'
      ],
      recipe_id_regex: [
        'minecraft:iron_ingot_from_smelting_.*',
        'minecraft:iron_ingot_from_blasting_.*'
      ],
      recipe_types: ['minecraft:smelting', 'minecraft:blasting'],
      namespaces: ['minecraft'],
      exclude_ids: ['minecraft:iron_ingot_from_smelting_raw_iron']
    }
  }).id('pack:recipe_locks/iron_processing')

  // 3) Lock rule with mode "any" (either listed node satisfies this rule)
  event.custom({
    type: 'molecularmanipulator:recipe_lock',
    requires: ['pack:custom', 'molecularmanipulator:material'],
    mode: 'any',
    match: { recipe_ids: ['minecraft:piston'] }
  }).id('pack:recipe_locks/piston')
})
```

To remove the default single-block lock:

```js
ServerEvents.recipes(event => {
  event.remove({ id: 'molecularmanipulator:recipe_locks/material' })
})
```

For datapacks, write the same JSON objects under `data/<namespace>/recipe/<path>.json` (singular `recipe/` in MC 26.1.2). After `/reload`, the catalog and `RecipeLockIndex` rebuild immediately without wiping permanent team research, and the Orrery Recipe Tree dynamically syncs all nodes via `@GuiSync(28) StarResearchMenuNodes` (scrollable beyond 5 entries, no 5- or 32-node cap).

---

## 3. Schemas & Evaluation Rules

### `molecularmanipulator:star_research`

| Field | Type & Constraints | Description |
| --- | --- | --- |
| `title` | Required string | Display title or translation key (blank falls back to node ID). |
| `required_level` | Required exact int `1..9` | Operating core's actual `getBenefits().level()` (never borrowed). |
| `information_cost` | Required exact 64-bit int `0..9223372036854775807` | One-time Star Signal cost (no floats/strings/negatives; use datapack JSON literals above `2^53 - 1`; `0` still requires manual unlock). |
| `prerequisites` | Optional node ID array, default `[]` | Must exist, be topologically valid, and be permanently unlocked by this team. |

Iterative topological validation marks missing prerequisites, self-references, cycles, and downstream dependents invalid; invalid overrides of `material` never fall back to the default definition.

### `molecularmanipulator:recipe_lock`

| Field | Requirement & Behavior |
| --- | --- |
| `requires` | Required non-empty array of `star_research` `RecipeHolder` IDs (not titles). |
| `mode` | Optional `"all"` (default) or `"any"`. |
| `match` | Required selector object with at least one non-empty positive field: `recipe_ids` (exact recipe IDs), `recipe_id_regex` (Java `Pattern.matches()` over full `namespace:path`), `recipe_types` (e.g., `minecraft:crafting`, `ae2:inscriber`), `namespaces`, plus optional `exclude_ids`. |

- **Combination:** Values inside one selector field are **OR**; multiple non-empty positive fields are **AND** (then minus `exclude_ids`); multiple lock rules matching one recipe are **AND**.
- **Fail-closed:** If *any* node in `requires` is undefined or invalid in the current catalog (even if saved in team data or in `"any"` mode), the entire rule fails closed and denies crafting.
- **JEI tooltips:** Shown on JEI recipe pages only (including well item, fluid, and generic AE output slots), displaying real `all`/`any` combinations. Targets JEI **`29.54.0.123`** and the JEI bridge built into AE2.

---

## 4. Non-OP Player Command (`/starresearch`)

Regular players can inspect or purchase nodes within **8 blocks** (`distSqr <= 64`) of their team's engine core (no OP required; player-only, never free):

```mcfunction
/starresearch list
/starresearch unlock molecularmanipulator:material
/starresearch unlock pack:custom
```

- Targets the looked-at core or formed central casing/observation port (distant ring anchors are excluded), or falls back to the nearest loaded same-team core within 8 blocks without loading chunks or auto-binding.
- `list` shows all catalog nodes, validation errors, and permanently unlocked IDs missing from current datapacks (clicking an ID prefills chat). `unlock <id>` returns `0` if already owned (no charge), `1` on new purchase, or an error if invalid.
- Both GUI and command call `core.tryUnlockResearch(serverPlayer, nodeId)`, enforcing same dimension, build/interact permissions, non-spectator, matching `boundTeam`, not restoring, formed structure, active ME node, actual level, permanently owned prerequisites, and `extractInformation(..., PlayerSource)` payment (Creative mode does not waive custom costs).

---

## 5. Ownership, Network Borrowing & Adapted Crafting Entry Points

"Team" means FTB Teams team UUID when installed, or player UUID otherwise.

| Crafting Context | Active Permission Source |
| --- | --- |
| 2×2 inventory, 3×3 Crafting Table, Stonecutter, Smithing Table | Operator's permanent team unlocks only (never borrows nearby cables/engines). |
| Non-ME automated machines | Permanent unlocks of the machine's **bound placement team**. |
| ME machines (including Omni devices & Fabrication Wells) | Bound team permanent unlocks **∪** live same-grid union via own active ME node. |
| AE2 ME Crafting Terminal | Operator's permanent team unlocks **∪** live union of the **active terminal action node's** grid. |
| Adapted external non-ME machines | Bound team permanent unlocks **∪** live union of an **adjacent, online AE2 Pattern Provider** facing that machine. |

- **Network union:** Union of permanent unlocks of all **online, formed Star Computation Engines** on the same `IGrid`. Borrowed permissions grant temporary crafting access only — never permanent progress or prerequisites.
- **First-bind (`RecipeMachineOwnership`):** Player placement binds `persistentData` (Wells and Orreries use native ownership). Unbound legacy/non-player-placed machines can be first-bound via **empty main hand + Sneak-right-click** within **8 blocks**; already-bound machines are never rebound.
- **Disconnects:** Re-checked on next admission. Already-admitted Omni batches and AE2 Molecular Assembler / ExtendedAE `CraftingThread` crafts (`molecularmanipulator:admitted_craft`) complete their single admitted craft; furnaces, campfires, inscribers, ExtendedAE `RecipeExecutor`, and AdvancedAE Reaction Chambers recheck at their checkpoints.

### Currently Adapted Entry Points

| Category | Coverage & Boundaries |
| --- | --- |
| **Vanilla (11 Mixins)** | 2×2 / 3×3 crafting, recipe-book auto-fill, Shift quick-move; Furnace / Blast Furnace / Smoker; Campfire (placing food requires **both** player and campfire permission; locked slots do not drop raw inputs); Redstone Crafter (bypasses static cache); Stonecutter & Smithing Table (Anvils out of scope). |
| **OmniSequence** | Matter Fabrication Well (layered with well research), Sequence Array, Molecular Sequence Rewrite Array, Assembler Matrix Sequence Rewrite Core, Sequence Auto Crafter. |
| **AE2 (`26.1.15-beta`)** | ME Crafting Terminal (preview & craft incl. Shift/craft-all), Molecular Assembler, Inscriber (incl. dynamic Name Press virtual ID **`ae2:inscriber/name_press`**, open by default), Pattern Provider (crafting patterns with trusted recipe IDs; processing patterns checked at target machine). |
| **ExtendedAE (`26.1-1.1.3`) & Glodium** | Extended Assembler & Matrix `CraftingThread`, shared `RecipeExecutor` (`TileCircuitCutter`, `TileCrystalAssembler`, `TileCrystalFixer`). The legacy `InscriberThread` hook is inactive: this build no longer contains that class. |
| **AdvancedAE (strictly `26.1.7`)** | Strictly version-gated: Reaction Chamber & Quantum Crafter only. |

Imported Matter Fabrication Well recipes retain their true `sourceRecipeId`; both internal and source recipe IDs are checked so imports cannot bypass locks.

---

## 6. SavedData Persistence & Java API

Permanent team unlocks persist across all dimensions in Overworld data storage:

```text
<world>/data/molecularmanipulator_star_computation_research.dat
```

Each `teams` entry stores `team` (UUID), `unlock_mask` (legacy bits `0..4` for `foundation`/`material`/`quantum`/`terminal`/`transfinite`), and `unlocked_nodes` (full sorted ID list preserving temporarily removed custom IDs). Loading merges both fields and migrates legacy per-core `entropy_unlocks`. Breaking, unloading, or folding a core never erases team progress.

```java
Map<Identifier, StarResearchNodeRecipe> nodes = StarResearchNodes.nodes(level);
String error = StarResearchNodes.validationError(level, nodeId);

var data = StarComputationResearchData.get(serverLevel);
Set<Identifier> owned = data.getUnlockedNodes(teamUuid);
boolean hasNode = data.isUnlocked(teamUuid, nodeId);

// Authoritative purchase entry: returns true only on new unlock.
boolean unlockedNow = core.tryUnlockResearch(serverPlayer, nodeId);
Set<Identifier> boundTeamNodes = core.getUnlockedResearchIds();
```

`data.addUnlock(...)` and `mergeUnlockMask(...)` are non-charging persistence helpers for already-authorized server code. Registry items: `ModContent.STAR_RESEARCH_RECIPE_TYPE` / `STAR_RESEARCH_RECIPE_SERIALIZER`; `StarResearchCommands` self-registers via `@EventBusSubscriber`. Implementation sources: [starcomputation](../src/main/java/com/atir/molecularmanipulator/starcomputation/), [recipelock](../src/main/java/com/atir/molecularmanipulator/recipelock/), [mixin](../src/main/java/com/atir/molecularmanipulator/mixin/).
