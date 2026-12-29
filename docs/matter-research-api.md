# Matter Fabrication Well: Recipes, Research & Machine Import API

Add custom **Matter Fabrication Well** processing recipes, multi-round research trees, or whole-machine recipe imports via standard datapacks, KubeJS `ServerEvents.recipes`, or the Java API. For gameplay setup, see [README.md](../README.md) or press **G** on the controller.

Current for **OmniSequence: Transfinite `26.1.0.0`** · **Minecraft `26.1.2` / NeoForge / Java 25** · AE2 **`26.1.15-beta`** · AppliedEnhancements **`1.2.3-mc26.1.2`**. Mod ID: `molecularmanipulator`.
[中文版](matter-research-api.zh-CN.md) · [API Index](README.md) · [Crafting Provider APIs](omni-provider-api.md)

| Recipe Type | Role |
| --- | --- |
| `molecularmanipulator:matter_fabrication` | Processing recipe executed by the Matter Fabrication Well |
| `molecularmanipulator:matter_research` | Per-well research branch unlocking recipes and reducing processing time |
| `molecularmanipulator:matter_machine_import` | Declares whole-machine recipe import, field mapping, and research generation |

All three live under `data/<namespace>/recipe/` (singular in 26.1.2). Research progress is stored **per well controller**, not per player or global grid.

Minecraft 26.1.2 uses data pack format `101.1`. The KubeJS snippets illustrate the JSON declarations; script integration has not been verified on this platform.

---

## 1. Quick Start (KubeJS)

Save as `kubejs/server_scripts/well_research.js` and run `/reload`:

```js
ServerEvents.recipes(event => {
  event.custom({
    type: 'molecularmanipulator:matter_research',
    title: 'Deep Stone Research',
    stage: 3,
    sort_order: 100,
    prerequisites: ['molecularmanipulator:research/ae_foundation'],
    ingredients: [{ ingredient: 'ae2:fluix_crystal', count: '32' }],
    duration: 1200,
    ae_per_tick: 128,
    unlocks: ['kubejs:stone_processing'],
    depths: [
      { speed_multiplier: '1' },
      { material_multiplier: '3', speed_multiplier: '2' },
      {
        ingredients: [
          { ingredient: 'ae2:fluix_crystal', count: '512' },
          { ingredient: 'minecraft:diamond', count: '64' }
        ],
        processing_ticks: 1
      }
    ]
  }).id('kubejs:stone_research');

  event.custom({
    type: 'molecularmanipulator:matter_fabrication',
    ingredients: [{ ingredient: 'minecraft:cobblestone', count: 1 }],
    results: [{ id: 'minecraft:stone', count: 1 }],
    processing_time: 200,
    ae_per_tick: 64,
    requires_research: true
  }).id('kubejs:stone_processing');
});
```

### Gating Behind Higher Research Depth (`prerequisite_levels`)

Recipe unlock is binary (round 1 unlocks). To gate a recipe behind a deeper completion count (such as Omni Computation 9/9), add a gate research with `prerequisite_levels`:

```json
{
  "type": "molecularmanipulator:matter_research",
  "title": "kubejs.research.late_stone",
  "prerequisites": ["molecularmanipulator:research/omni_computation"],
  "prerequisite_levels": {
    "molecularmanipulator:research/omni_computation": "max"
  },
  "ingredients": [{ "ingredient": "ae2:fluix_crystal", "count": "64" }],
  "duration": 2400,
  "ae_per_tick": 512,
  "stage": 3,
  "sort_order": 200,
  "unlocks": ["kubejs:stone_processing"]
}
```

- Values in JSON/KubeJS accept positive integers or `"max"` (never `0` or negative). In Java (`withPrerequisiteLevels`), `0` represents `"max"`.
- Keys in `prerequisite_levels` are automatically merged into `prerequisites`; unlisted prerequisites default to `1` completion. Values exceeding a parent's `depths` length are never clamped down and permanently block starting.

---

## 2. Research Schema (`molecularmanipulator:matter_research`)

| Field | Requirement & Default |
| --- | --- |
| `title` | Required non-blank string or translation key |
| `stage` | Optional non-negative display stage, default `1` (`0` = Special, no Roman tier prefix) |
| `sort_order` | Optional integer sort key, default `0` (tie-broken by ID) |
| `prerequisites` | Optional list of research IDs, default `[]` (self/cycle references invalid) |
| `prerequisite_levels` | Optional map `{ researchId: positiveInt | "max" }`, default `{}` |
| `ingredients` | Required base round item costs: `[{ ingredient: ..., count: positiveLong }]` (item-only) |
| `duration` | Optional ticks per round (`>= 1`), default `1200` |
| `ae_per_tick` | Optional finite non-negative double, default `256.0` |
| `required_mods` | Optional mod ID list, default `[]`; all must be loaded |
| `unlocks` | Optional list of full fabrication **recipe IDs** (not item IDs), default `[]` |
| `depths` | Omit to use the 9 default rounds below. If provided, the array must contain at least one entry; `[]` is invalid. |

Each entry in `depths`:
- `material_multiplier`: positive long, default `1` (ignored when `ingredients` is provided)
- `ingredients`: optional full replacement item cost list (`[]` = free round)
- `parallel`: optional positive long accepted for compatibility; no longer controls the batch limit.
- `speed_multiplier`: positive long, default `1`. Divide base ticks by this multiplier and round up. A positive `processing_ticks` (nonnegative integer, default `0`) overrides the multiplier with a fixed duration.

> **JavaScript `2^53 - 1` precision:** All `matter_research` long fields (`count`, `material_multiplier`, `parallel`, `speed_multiplier`) accept quoted decimal strings (`'9223372036854775807'`). Always quote values above `2^53 - 1` in KubeJS. Multiplication overflow refuses to start rather than wrapping negative.

### Default 9-Round Parallelism & Speed Model

| Completions | Default Cost Multiplier | Processing Speed or Fixed Time |
| ---: | ---: | ---: |
| 1 | ×1 | ×1 |
| 2 | ×2 | ×2 |
| 3 | ×4 | ×4 |
| 4 | ×8 | ×8 |
| 5 | ×16 | ×16 |
| 6 | ×32 | ×32 |
| 7 | ×64 | ×64 |
| 8 | ×128 | ×128 |
| 9 | ×256 | 1 tick |

- For multiple owners, use the shortest processing time among their current completed depths. Unowned recipes with `requires_research: false` inherit the speed of `molecularmanipulator:research/ae_foundation` in this well. Without applicable research, processing uses base time. Research `duration` is unchanged.
- The **batch limit** matches same-network Sequence Array parallelism: `1` without an engine or at L0, `4096` at L1, then ×4 per level. Overclocking doubles the limit at L1–L8 and removes the fixed cap at L9. Materials, power and numeric capacity still limit actual batches.

---

## 3. Fabrication Recipe Schema (`molecularmanipulator:matter_fabrication`)

| Field | Requirement & Default |
| --- | --- |
| `ingredients` | Optional list of `{ ingredient: ..., count: 1..2147483647 }` (numeric int, default count `1`) |
| `catalysts` | Optional non-consumed prerequisites (same format as `ingredients`); satisfied across all loaded Pattern Assemblies in the formed well; never scaled by batch size and never encoded into AE patterns |
| `results` | Optional item output list, max **6**, `{ id: ..., count: ... }` |
| `fluid_input` | Optional single `FluidStack` `{ id: ..., amount: ... }` (mB); does **not** count toward the 12-input cap |
| `fluid_result` | Optional single `FluidStack` `{ id: ..., amount: ... }` (mB) |
| `ae_inputs` | Optional `GenericStack` list (`#t` key type ID, `#` numeric JSON long `1..Long.MAX_VALUE`, plus type-specific fields) |
| `ae_outputs` | Optional `GenericStack` list, max **6** (checked independently from `results`) |
| `processing_time` | Optional base ticks, default `400` (clamped `>= 1`) |
| `ae_per_tick` | Optional base power, default `64.0` (clamped `>= 0`) |
| `requires_research` | Optional boolean, default `false` |

**Load validation (fails closed):**
- `ingredients.size() + catalysts.size() + ae_inputs.size() <= 12`.
- At least one of `ingredients`, `fluid_input`, or `ae_inputs` must be present.
- `results.size() <= 6` and `ae_outputs.size() <= 6` (checked independently); at least one of `results`, `fluid_result`, or `ae_outputs` must be present.
- Recipes with `ae_inputs` or `ae_outputs` require a **Pattern Assembly** (manual ports reject them). Note `#` uses AE2's numeric `Codec.LONG` (not quoted strings).
- `MatterFabricationRecipe` provides 6-, 7-, 8-, 9-, 10-, and 11-argument Java constructors (the 11th nullable `sourceRecipeId` is attached via `withSourceRecipeId(...)` by runtime machine imports to preserve `recipe_lock` checks).

---

## 4. Whole-Machine Imports (`molecularmanipulator:matter_machine_import`)

Import another mod's machine recipes into the well and generate a dedicated research branch:

```js
ServerEvents.recipes(event => {
  event.custom({
    type: 'molecularmanipulator:matter_machine_import',
    machine: 'minecraft:furnace',
    serializers: ['minecraft:smelting'],
    inputs: { items: ['/ingredient'] },
    outputs: { items: ['/result'] },
    processing_time: 200,
    ae_per_tick: 256,
    research: {
      title: 'Furnace Import',
      stage: 4,
      sort_order: 1100,
      prerequisites: ['molecularmanipulator:research/ae_foundation'],
      ingredients: [{ ingredient: 'minecraft:furnace', count: '1' }],
      duration: 600,
      ae_per_tick: 512
    }
  }).id('kubejs:furnace_import');
});
```

- **Mandatory gate (`MachineResearchGate`):** Every built-in and custom machine import automatically enforces **`sequence_array >= 3`**, **`omni_computation >= 3`**, and **`stage >= 4`** — both at research start and at recipe execution time (cannot be bypassed by legacy saves, admin commands, or custom prerequisites).
- Generated IDs: research `molecularmanipulator:research/machine/<namespace>/<path>`, imported recipes under `molecularmanipulator:fabrication/import/machine/<namespace>/<path>/`. Keep declaration IDs stable.
- **Fields (`inputs` / `outputs`):** JSON Pointers (`/path/0`, empty string = root; `~1` = `/`, `~0` = `~`) over the source recipe's **re-encoded serializer JSON**: `items`, `fluids`, `resources` (serialized `GenericStack` or `{ key_type, resource, amount }`), and `ae_keys` (`{ key_type, amount_path, amount_default, fields, field_paths }`, never overriding `#t`/`#`).
- `inputs.fluids` can point to `{ "ingredient": "#minecraft:water", "amount": 200 }`. A tag resolves to one matching fluid, preferring source fluids; an unresolvable input skips the whole recipe. `outputs.fluids` requires concrete fluid stacks.
- **12 built-in machine import definitions** (AE2LT and AE2CS unverified on 26.1.2) (`MatterRecipeBridge.MACHINES`, overridden per serializer by custom declarations):
  - `neoecoae`: `integrated_working_station`
  - `ae2lt`: `crystal_catalyzer`, `lightning_assembly_chamber`, `lightning_simulation_room`, `overload_processing_factory`, `firmament_conversion_core`
  - `ae2cs`: `crystal_aggregator`, `circuit_etcher`, `crystal_pulverizer`
  - `extendedae`: `crystal_assembler`, `circuit_cutter`
  - `advanced_ae`: `reaction_chamber` (serializer: `advanced_ae:react`)

---

## 5. Built-In Research Tree (11 Static Branches)

All 11 static branches have 9 rounds with explicit sustainable depth 2–9 costs. `quantum_materials`, `omni_computation`, `event_horizon`, `stellar_fabrication`, and `transfinite_fabrication` require **AdvancedAE**.

| Research ID (`molecularmanipulator:research/...`) | Stage | Prerequisites | Time / Power | First-Round Unlocks |
| --- | --- | --- | --- | --- |
| `ae_foundation` | I | None | 600 t / 256 AE/t | 7 AE recipes, Pattern Assembly, Sequence Auto Crafter |
| `nomai_materials` | Special (0) | `ae_foundation` | 600 t / 256 AE/t | Ghost Matter, Gravity Crystal |
| `star_marrow_materials` | II | `ae_foundation` | 900 t / 512 AE/t | All 5 Star Marrow materials (`star_chart_circuit_board`, `star_chart_processor`, `star_marrow_crystal_dust`, `star_marrow_alloy_ingot`, `star_signal_storage_component`), Quantum & Terminal Star Position Anchors |
| `star_marrow_crystallization` | II | `star_marrow_materials` | 1200 t / 512 AE/t | `fabrication/internal/star_marrow_crystal` (8,000 mB water + 1,024 bit `star_signal_flow` + retained Flawless parent rock catalyst → 64 crystals, 400 t, 512 AE/t) |
| `eae_materials` | II | `ae_foundation` | 900 t / 512 AE/t | 14 curated ExtendedAE starter recipes (not gated by Tier III ×3) |
| `quantum_materials` | II | `eae_materials` | 1200 t / 1024 AE/t | 13 curated AdvancedAE starter recipes (not gated by Tier III ×3) |
| `sequence_array` | III | `eae_materials`, `star_marrow_materials` | 1200 t / 1024 AE/t | Sequence Array parts, Molecular Sequence Rewrite Array, Assembler Matrix Rewrite Core, Infinite Storage & Parallel Matrices |
| `omni_computation` | III | `quantum_materials`, `star_marrow_materials` | 1800 t / 2048 AE/t | Omni-Computation Core parts, Omniscient Computation Matrix |
| `event_horizon` | IV | `sequence_array`, `omni_computation` | 1800 t / 4096 AE/t | Black Hole, White Hole, 9 Singularity Hub structure blocks |
| `stellar_fabrication` | V | `event_horizon` | 2400 t / 8192 AE/t | Miniature Supernova, Event Horizon Singularity Hub, White Hole Resource Core |
| `transfinite_fabrication` | VI | `stellar_fabrication` | 3600 t / 16384 AE/t | Transfinite Compute Nexus |

- Legacy one-time save migration maps old completions (`ae_foundation` → Star Marrow/EAE/Quantum; `omni_computation` → Transfinite; `event_horizon` → Stellar) and refunds retired Twin Singularity Observation Ring crystal-to-board batches as original crystals.
- Independent Star Research locks (`recipe_lock`) still apply on top of well research (default: `molecularmanipulator:material` for `molecular_manipulator` and `transfinite_compute_nexus`).

---

## 6. Runtime Mechanics, Ports & Known Limitations

- **Research deduction & ordering:** Materials are drawn exclusively from the well controller's ME network. Joint allocation resolves overlapping tag/item requirements without double-counting. **Order** prepares the next round; **Shift-Order** aggregates all remaining rounds into a single timed run. Once an ordered run begins, it cannot be stopped or paused. Pending refunds block new starts until returned.
- **Ports & Assemblies (44 bays):**
  - Item Input/Output: 16 slots; Fluid Input/Output: 4 tanks × `2,147,483,647` mB. Output ports auto-export every 5 ticks when enabled.
  - **Only one port per type is active** (`putIfAbsent` in `(z, x, y)` bay order); installing a second port of the same type has no effect.
  - **Fluid tank clicks:** Left-click is unidirectional by port type (creative-preserving); right-click is bidirectional (forces real container swap even in creative, requiring inventory space).
  - Pattern Assembly: 36 pattern slots, 36 shared catalyst slots, `OmniBatchCraftingProvider` persistent `AEKey + long` queues; controller executes one active assembly batch at a time in round-robin order.
- **Known matching limits:** Recipes sharing identical outputs with overlapping substitutable inputs may re-match an earlier recipe after reload or split; patternless queued batches refund only when the pattern disappears.

---

## 7. Admin Commands (`/matter_research`)

Requires OP permission level **2**. Omit `<pos>` to target a Matter Fabrication Well controller you are looking at within 16 blocks; console must supply loaded coordinates `x y z`.

```mcfunction
/matter_research unlock_all [x y z]
/matter_research complete <research_id> <true|false> [x y z]
/matter_research set <research_id> <count: 0..9223372036854775807> [x y z]
```

Clamps `<count>` to the research's `depths` length, ends any active attempt on the affected branch without charging or refunding paid materials, and persists to controller NBT.

---

## 8. Java API (`com.atir.molecularmanipulator.research.MatterResearchApi`)

Use `compileOnly` against OmniSequence's JAR. All mutating methods throw `IllegalStateException` off the owning server thread; live queries also belong on the server thread.

```java
// Queries
List<RecipeHolder<MatterResearchRecipe>> defs = MatterResearchApi.definitions(serverLevel);
int count = MatterResearchApi.completionCount(controller, "molecularmanipulator:research/ae_foundation");
boolean done = MatterResearchApi.isCompleted(controller, "molecularmanipulator:research/ae_foundation");
boolean unlocked = MatterResearchApi.isRecipeUnlocked(controller, "molecularmanipulator:molecular_center_controller");
boolean usable = MatterResearchApi.canUseRecipe(controller, fabricationHolder);
MatterResearchApi.ProductionProfile profile = MatterResearchApi.productionProfile(controller, fabricationHolder);
boolean met = MatterResearchApi.prerequisitesMet(research, defs, controller.getResearch()::completionCount);
int reqLevel = MatterResearchApi.requiredPrerequisiteLevel(research, parentHolder);

// Mutations (owning server thread only; caller checks permissions)
boolean started = MatterResearchApi.start(controller, "molecularmanipulator:research/ae_foundation");
boolean orderedNext = MatterResearchApi.orderMissing(controller, researchId);
boolean orderedMax = MatterResearchApi.orderMissing(controller, researchId, true);
boolean stoppedPrep = MatterResearchApi.stopPreparation(controller, researchId);
boolean paused = MatterResearchApi.setPaused(controller, "molecularmanipulator:research/sequence_array", true);
int effective = MatterResearchApi.setCompletionCount(controller, "molecularmanipulator:research/ae_foundation", 999L);
int afterSet = MatterResearchApi.setCompleted(controller, "molecularmanipulator:research/sequence_array", true);
int processed = MatterResearchApi.unlockAll(controller);
```

- `canUseRecipe` / `isRecipeUnlocked` enforce well research, global `RecipeLocks` (for both recipe ID and `sourceRecipeId`), and `MachineResearchGate`.
- `productionProfile` returns `(parallel, ticks)` without checking recipe locks or reserving network materials.
- `MatterResearchRecipe#withPrerequisiteLevels(Map<Identifier, Integer>)` returns a new record replacing the level map (`0` = max depth in Java).
