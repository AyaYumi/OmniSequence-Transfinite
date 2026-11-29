# Matter Fabrication Well: Recipes and Research API

Available since OmniSequence: Transfinite **2.0.0**; current for **2.0.19-forge**.
Target: Minecraft **1.20.1** / Forge, Java **17**, AE2 **15.4.10**, and the
required prerequisite Applied Enhancements **1.1.2-forge+** (build API **1.1.4-forge**). The Mod ID stays
`molecularmanipulator`.

Other languages: [中文版](matter-research-api.zh-CN.md).
See also the [API index](README.md) and the separate
[Omni Batch Provider API v1](omni-batch-provider-api.md).

This page covers the three recipe types that make up the well's content:

| Recipe type | Purpose |
| --- | --- |
| `molecularmanipulator:matter_fabrication` | What a Matter Fabrication Well can produce. |
| `molecularmanipulator:matter_research` | Research that unlocks those recipes and adds production bonuses. |
| `molecularmanipulator:matter_machine_import` | An entire machine's recipe import, field mappings, and research branch. |

All three are ordinary data-pack recipes under `data/<namespace>/recipes/`. KubeJS adds
or replaces them with `ServerEvents.recipes` and `event.custom`; no extra plugin
is required. Research progress belongs to each well controller, not to the player
and not to a global network.

---

## 1. Quick start: custom well recipes behind research

```javascript
ServerEvents.recipes(event => {
  // 1) A research that unlocks the custom recipe.
  event.custom({
    type: 'molecularmanipulator:matter_research',
    title: 'Stone deep research',
    stage: 3,
    sort_order: 100,
    prerequisites: ['molecularmanipulator:research/ae_foundation'],
    ingredients: [{ingredient: {item: 'ae2:fluix_crystal'}, count: '32'}],
    duration: 1200,
    ae_per_tick: 128,
    unlocks: ['kubejs:stone_processing'],
    depths: [
      {parallel: '4'},
      {material_multiplier: '3', parallel: '1024', speed_multiplier: '8'},
      {
        ingredients: [
          {ingredient: {item: 'ae2:fluix_crystal'}, count: '512'},
          {ingredient: {item: 'minecraft:diamond'}, count: '64'}
        ],
        parallel: '9223372036854775807',
        processing_ticks: 1
      }
    ]
  }).id('kubejs:stone_research');

  // 2) The well recipe itself.
  event.custom({
    type: 'molecularmanipulator:matter_fabrication',
    ingredients: [{ingredient: {item: 'minecraft:cobblestone'}, count: 1}],
    results: [{id: 'minecraft:stone', count: 1}],
    processing_time: 200,
    ae_per_tick: 64,
    requires_research: true
  }).id('kubejs:stone_processing');
});
```

With `requires_research: true` the recipe is locked until **any** research that
lists it in `unlocks` has at least one completion — here `kubejs:stone_research`.

### 1.1 Locking a recipe behind a deeper research level

Recipe permission is binary: one completion opens the recipe, and there is no
per-recipe level field. To require a specific depth — for example **9/9 on
Omni-Computation** — put the requirement on a *gate* research and unlock the
recipe from that gate instead of from the built-in research:

```json
{
  "type": "molecularmanipulator:matter_research",
  "title": "kubejs.research.late_stone",
  "prerequisites": ["molecularmanipulator:research/omni_computation"],
  "prerequisite_levels": {
    "molecularmanipulator:research/omni_computation": 9
  },
  "ingredients": [{"ingredient": {"item": "ae2:fluix_crystal"}, "count": "64"}],
  "duration": 2400,
  "ae_per_tick": 512,
  "stage": 3,
  "sort_order": 200,
  "unlocks": ["kubejs:stone_processing"]
}
```

`kubejs:stone_processing` can then be crafted only after the gate research
completes once, and the gate itself cannot start until Omni-Computation has nine
completions. Use the string `"max"` instead of `9` to require whatever the
prerequisite's own `depths` length currently is.

Notes:

- Levels count **completions**, not the display-only `stage` number on each research.
- A numeric level is never lowered automatically. If it exceeds the prerequisite's
  `depths` length, the gate can never be started; keep it within range.
- `prerequisite_levels` keys are merged into `prerequisites`, so writing only the
  map still establishes the dependency; prerequisites not listed in the map
  default to one completion.

---

## 1.2 Machine imports and field mappings: `molecularmanipulator:matter_machine_import`

Declare imports in `kubejs/server_scripts` through `ServerEvents.recipes`; no extra
KubeJS plugin is required. This example imports furnace recipes into a research branch:

```javascript
ServerEvents.recipes(event => {
  event.custom({
    type: 'molecularmanipulator:matter_machine_import',
    machine: 'minecraft:furnace',
    serializers: ['minecraft:smelting'],
    inputs: {items: ['/ingredient']},
    outputs: {items: ['/result']},
    processing_time: 200,
    ae_per_tick: 256,
    research: {
      title: 'Furnace research',
      stage: 2,
      sort_order: 1100,
      prerequisites: ['molecularmanipulator:research/ae_foundation'],
      ingredients: [{ingredient: {item: 'minecraft:furnace'}, count: '1'}],
      duration: 600,
      ae_per_tick: 512
    }
  }).id('kubejs:furnace_import');
});
```

The generated research ID is `molecularmanipulator:research/machine/kubejs/furnace_import`.
Imported recipe IDs start with `molecularmanipulator:fabrication/import/machine/kubejs/furnace_import/`.
Keep declaration IDs stable: changing the ID creates another research branch and does
not migrate completion counts stored on existing controllers.

| Declaration field | Meaning |
| --- | --- |
| `machine` | Required machine item ID. An absent item disables the import. KubeJS-registered items are supported. |
| `serializers` | Required nonempty list of source recipe JSON `type` IDs: recipe **serializer IDs**, not JEI category IDs. |
| `research` | Required; accepts all existing `matter_research` fields, including costs, prerequisites, `depths`, and `required_mods`. Imported recipe IDs are appended to `unlocks`; explicit additional unlocks are retained. |
| `inputs` / `outputs` | Optional; each replaces automatic parsing for that direction. Omit it to use existing parsers. When specified, include every resource in that direction. |
| `processing_time` | Imported recipes' base duration, default 200 ticks. |
| `ae_per_tick` | Imported recipes' base power, default 256 AE/t. Separate from `research.ae_per_tick`. |

### Field paths

`inputs` and `outputs` share this mapping format:

| Mapping field | Contents |
| --- | --- |
| `items` | Item field paths. Inputs accept `{item: ...}`, `{tag: ...}`, or `{ingredient: ..., count: ...}`. Outputs accept `{id: ..., count: ..., nbt: ...}`, also allowing `item` instead of `id`. |
| `fluids` | Fluid field paths accepting `{id: ..., amount: ..., nbt: ...}`, also allowing `fluid` instead of `id`. Amounts are in mB. |
| `resources` | Field paths containing serialized AE stacks: a `GenericStack` with `#t` and `#`, or `{key_type: ..., resource: ..., amount: ...}`. |
| `ae_keys` | Rules constructing registered AE resources from ordinary recipe fields; see below. |

Paths follow JSON Pointer: `/inputs/items` selects a nested field, `/inputs/0` selects
the first array entry, and the empty string selects the whole recipe. Escape `/` in
field names as `~1` and `~` as `~0`. Paths refer to JSON **re-encoded by the source
recipe serializer**; serializers may omit defaults, so this can differ from the
original KubeJS JSON. Arrays are read entry by entry. Alternative item ingredients
belong inside `ingredient`, for example
`{ingredient: [{item: 'minecraft:iron_ingot'}, {item: 'minecraft:gold_ingot'}], count: 2}`.
Explicit paths must be readable, arrays nonempty, and amounts positive integers.
An unreadable entry skips the whole recipe and logs its ID rather than importing
only part of its inputs or outputs.

### Lightning and other special AE resources

This declaration maps `lightningTier` and `lightningCost` to Lightning Tech's native
AE lightning type. It replaces the built-in lightning assembly chamber import and
generates its research from this declaration:

```javascript
ServerEvents.recipes(event => {
  event.custom({
    type: 'molecularmanipulator:matter_machine_import',
    machine: 'ae2lt:lightning_assembly_chamber',
    serializers: ['ae2lt:lightning_assembly'],
    inputs: {
      items: ['/inputs'],
      ae_keys: [{
        key_type: 'ae2lt:lightning',
        amount_path: '/lightningCost',
        amount_default: 4,
        fields: {tier: 'high_voltage'},
        field_paths: {tier: '/lightningTier'}
      }]
    },
    outputs: {items: ['/result']},
    research: {
      title: 'Lightning assembly research',
      stage: 2,
      required_mods: ['ae2lt'],
      prerequisites: ['molecularmanipulator:research/ae_foundation'],
      ingredients: [{ingredient: {item: 'ae2lt:lightning_assembly_chamber'}, count: '1'}],
      duration: 600,
      ae_per_tick: 512
    }
  }).id('kubejs:lightning_assembly_import');
});
```

`key_type` must be an AEKey type registered by a mod. `amount_path` reads the amount;
if absent, `amount_default` is used (default 0, so supply a valid default or source).
`fields` supplies JSON constants, including nested objects. `field_paths` copies
source JSON values into named AEKey fields, falling back to the corresponding `fields`
constant when absent. A missing field without a default skips the recipe. System
fields `#t` and `#` cannot be overridden. `extreme_high_voltage` retains its native
lightning identity; no wrapped generic stack item is created.

For data resources, use `key_type: 'data_energistics:digitalization'`,
`fields: {resource: 'data_energistics:data_flow'}`, and the appropriate `amount_path`.
These rules decode existing AE types. The resource's mod must register the AEKey
type before it can be used. See §8 for how JEI displays it.

### Reload and precedence

- Imports and research rebuild from effective recipes after reload and client recipe sync, including KubeJS changes.
- A serializer belongs to one import declaration. Custom declarations override built-in entries. If custom declarations overlap, they are sorted by declaration ID and the last wins; avoid overlaps.
- A missing machine, unmet `research.required_mods`, or no successfully imported recipes hides the branch.
- Recipes merge when the same machine has identical complete outputs and input amounts. Distinct inputs remain branches counted by the research panel.
- A recipe supports up to 12 item/AE inputs plus one fluid input, and up to 6 item outputs, 6 AE outputs, plus one fluid output. Extra fluids become AE fluid stacks and count against AE slots. Recipes exceeding these limits are skipped.
- Fuel, chance outputs, nonconsumed catalysts, temperature, and similar machine behavior are not automatically simulated by field mappings. Import only recipes whose consumed inputs and deterministic outputs can be represented accurately.

---

## 2. Research definition: `molecularmanipulator:matter_research`

Location: `data/<namespace>/recipes/<path>.json`.

| Field | Meaning |
| --- | --- |
| `title` | Display name or translation key. Required, must not be blank. |
| `stage` | Non-negative display tier, default `1`; `0` omits the numeric tier prefix for special research. List order uses `sort_order`; gating uses prerequisites. |
| `sort_order` | Navigation order, default `0`. Definitions are sorted by `sort_order`, then by ID. |
| `prerequisites` | List of research IDs; each defaults to one required completion. Self-references and cycles are invalid. |
| `prerequisite_levels` | Optional map `{research ID: required completions or "max"}` overriding individual thresholds. Keys are added to `prerequisites`. |
| `ingredients` | Base round cost. Required. Each entry is `{ingredient: {item: ...} or {tag: ...}, count: positive long}`. Item ingredients only — research cannot charge fluids or generic AE keys. |
| `duration` | Ticks per round, at least `1`, default `1200`. |
| `ae_per_tick` | Power drawn while researching, finite and non-negative, default `256`. |
| `required_mods` | Mod IDs that must all be loaded for the definition to appear and run. |
| `unlocks` | Full **recipe IDs** (not item IDs) that this research unlocks and boosts. |
| `depths` | Per-round cost and total benefit after each completion. The array length is the number of rounds; omitting it uses the default nine-round table in §3. |

### 2.1 Depth entries

Each `depths` element:

| Field | Meaning |
| --- | --- |
| `material_multiplier` | Round cost = base `ingredients` × this, default `1`. |
| `ingredients` | Optional. When present it **fully replaces** the round's materials and the multiplier is ignored; `[]` means a free round. |
| `parallel` | Total parallel limit after this round. Required positive long. |
| `speed_multiplier` | Base recipe time is divided by this and rounded up, default `1`. |
| `processing_ticks` | When greater than `0`, a fixed processing time that takes priority over `speed_multiplier`; `0` or omitted uses the multiplier. |

### 2.2 Long values and `2^53 - 1`

Every long field (`count`, `material_multiplier`, `parallel`, `speed_multiplier`)
accepts a decimal string, and quoting is recommended. Above JavaScript's exact
integer limit `2^53 - 1` a string is **mandatory** — write
`'9223372036854775807'`, never a float or `'9.22E18'`. Nothing detects a
precision loss for you; a wrong JavaScript number is silently wrong. Costs whose
multiplication exceeds the long range refuse to start instead of going negative
or becoming free.

---

## 3. Default nine-round progression

Used when `depths` is omitted, and by all three built-in researches. Costs are
charged per round and are not the difference from the previous round. `parallel`
is how many complete recipe executions a single craft may run.

| Completions | Round cost / base cost | Parallel limit after | Processing time after |
| --- | --- | --- | --- |
| 1 | ×1 | 1 | base time |
| 2 | ×2 | 256 | base time ÷ 2, rounded up |
| 3 | ×4 | 65,536 | base time ÷ 4, rounded up |
| 4 | ×8 | 16,777,216 | base time ÷ 8, rounded up |
| 5 | ×16 | 4,294,967,296 | base time ÷ 16, rounded up |
| 6 | ×32 | 1,099,511,627,776 | base time ÷ 32, rounded up |
| 7 | ×64 | 281,474,976,710,656 | base time ÷ 64, rounded up |
| 8 | ×128 | 72,057,594,037,927,936 | base time ÷ 128, rounded up |
| 9 | ×256 | 9,223,372,036,854,775,807 (≈9.22E18) | fixed 1 tick |

Processing time never drops below one tick. Parallelism and speed apply only to
the well recipes listed in that research's `unlocks`; they never shorten research
itself. When several researches unlock the same recipe, the **highest** parallel
limit and the **shortest** time win — bonuses are combined with max/min, not
multiplied.

---

## 4. Well recipe: `molecularmanipulator:matter_fabrication`

| Field | Meaning |
| --- | --- |
| `ingredients` | Counted item inputs, each `{ingredient: {item: ...} or {tag: ...}, count: ...}` with a positive integer count. Defaults to empty. |
| `catalysts` | Optional prerequisite stacks, in the same format as `ingredients`. Defaults to empty. All assemblies in one formed well contribute their catalyst inventories; catalysts are never consumed or multiplied by batch count/research parallelism and are excluded from encoded pattern inputs. |
| `results` | Up to **6** item outputs as strict stacks `{id: ..., count: ...}`. |
| `fluid_input` | Optional fluid input `{id: ..., amount: ...}` in mB. Does not count toward the twelve-input limit. |
| `fluid_result` | Optional single fluid output, same format. |
| `ae_inputs` | Up to **12** generic AEKey inputs; see §4.1. |
| `ae_outputs` | Up to **6** generic AEKey outputs, using the same stack codec as `ae_inputs`. |
| `processing_time` | Base ticks, default `200`; values below `1` are raised to `1`. |
| `ae_per_tick` | Base power, default `64.0`; negative values are raised to `0`. |
| `requires_research` | Default `false`. See §4.2. |

Load-time error conditions: `ingredients` + `catalysts` + `ae_inputs` may not exceed **12**;
at least one of `ingredients`, `fluid_input` or `ae_inputs` must be present; every
`ae_inputs` / `ae_outputs` amount must be positive; and at least one item, fluid, or AE result is
required. Unlike research definitions, a malformed well recipe fails to load
instead of being rejected at craft time.

### 4.1 Generic inputs (`ae_inputs`)

`ae_inputs` accepts every registered AEKey type, which is how gases, chemicals
and other addon resources are supplied. Forge uses `ForgeRecipeCodecs.GENERIC_STACK`
to translate JSON `#t` / `#` into AE2 15's native NBT (type field `#c`), then
decodes the key with `GenericStack.readTag`.

| Field | Meaning |
| --- | --- |
| `#t` | AEKey type ID. AE2 items use `ae2:i`, AE2 fluids use `ae2:f`; addons register their own. |
| `#` | Raw amount per craft, from 1 through 9223372036854775807. Item types count items, Forge fluid types count mB. |
| `id`, `tag`, other fields | Native AEKey NBT fields; item/fluid extra NBT uses `tag`. Addon keys use their own `AEKey.toTag()` layout. |
| `key_nbt` | Optional SNBT string or compound object replacing inline key fields. Use SNBT to preserve numeric widths and array types; standard serialization emits this field. |

```json
{
  "type": "molecularmanipulator:matter_fabrication",
  "ingredients": [{"ingredient": {"item": "minecraft:diamond"}, "count": 2}],
  "ae_inputs": [
    {"#t": "ae2:i", "id": "minecraft:diamond", "#": 2},
    {"#t": "ae2:f", "id": "minecraft:water", "#": 1000}
  ],
  "fluid_input": {"id": "minecraft:water", "amount": 250},
  "results": [{"id": "minecraft:obsidian", "count": 1}],
  "processing_time": 200,
  "ae_per_tick": 64
}
```

`#` must be a JSON integer validated as a positive signed long, rather than
the decimal-string format used by research fields, so a quoted `"3000000000"` is rejected. For values beyond
JavaScript's exact integer range, write an integer literal in a data-pack JSON
file or build the stack in Java with `new GenericStack(key, longAmount)`; do not
pass it through a JavaScript number first.

Generic keys match exactly, including NBT, while ordinary `ingredients`
keep their Ingredient/tag matching. Repeated or overlapping requirements are
additive — the same stock is never counted for two different requirements.

Recipes containing `ae_inputs` or `ae_outputs` require a **pattern assembly**. Manual item
and fluid ports cannot supply generic AE buffers and reject such recipes.

Java constructor for recipes with generic inputs:

```java
new MatterFabricationRecipe(ingredients, results, fluidInput, fluidResult,
        aeInputs, processingTime, aePerTick, requiresResearch); // aeInputs is List<GenericStack>
```

The older 6-, 7-, and 8-argument constructors remain available; omitted generic
input/output lists and catalysts default to empty. The output-aware constructor accepts both lists:

```java
new MatterFabricationRecipe(ingredients, results, fluidInput, fluidResult,
        aeInputs, aeOutputs, processingTime, aePerTick, requiresResearch);
```

The catalyst-aware constructor is:

```java
new MatterFabricationRecipe(ingredients, catalysts, results, fluidInput, fluidResult,
        aeInputs, aeOutputs, processingTime, aePerTick, requiresResearch)
        .withId(new ResourceLocation("example:retained_catalyst"));
```

Forge recipe objects carry their own IDs. Constructors without an ID use
`molecularmanipulator:unregistered`; manually registered recipes must use the
canonical ID-bearing constructor or `withId`. Ordinary item/fluid stacks use
`nbt` (SNBT string or compound object); generic AEKeys use `tag` or `key_nbt`.
Data component fields are unsupported. Item ingredient/catalyst counts and ordinary
item/fluid result amounts are positive ints (maximum 2,147,483,647); generic AE
amounts are positive longs. This example preserves additional NBT on an AE item key:

```json
{"#t": "ae2:i", "#": 1, "key_nbt": "{id:\"minecraft:diamond\",tag:{example_marker:1b}}"}
```

### 4.2 Research permission

A well recipe is locked when a research lists it in `unlocks`, or when
`requires_research` is `true`. It becomes usable once any owning research has at
least one completion; several owners mean any one of them is enough.
`requires_research: true` stays locked when no research grants it, when the
granting research is removed, or when its required mod is missing. A recipe whose
granting research is not currently available (for example AdvancedAE is absent)
is locked rather than silently opened.

Recipe permission applies to the Matter Fabrication Well. It does not globally
block other machines, and already-built multiblocks keep working.

---

### 4.3 Retained catalyst and encoding contract

This custom recipe consumes two iron ingots per execution, while requiring one
amethyst shard held in the formed well's catalyst inventories:

```json
{
  "type": "molecularmanipulator:matter_fabrication",
  "ingredients": [{"ingredient": {"item": "minecraft:iron_ingot"}, "count": 2}],
  "catalysts": [{"ingredient": {"item": "minecraft:amethyst_shard"}, "count": 1}],
  "results": [{"id": "minecraft:iron_block", "count": 1}],
  "processing_time": 200,
  "ae_per_tick": 64,
  "requires_research": false
}
```

Each assembly has 36 catalyst slots. Loaded assemblies in the same formed well
share these prerequisites. Batch/research parallelism multiplies consumed inputs
and outputs, but not catalyst counts. Catalysts stay in their inventories and
are checked at admission, start and continued execution. Missing catalysts reject
new deliveries and pause accepted work. Inputs and progress remain durable; restoring
the catalysts resumes work without charging again or discarding materials.

JEI encoding uses the server's recipe definition and selected matching item
alternatives. It combines every consumed item, fluid and generic AE input, and
every output including byproducts. Catalysts are omitted from the encoded inputs.
Upload requires an active encoding terminal and space in a loaded, formed well's
assembly belonging to the player's team. It consumes one blank pattern from the
terminal, or from the connected ME network when the local slot is empty; one
extractable network blank is sufficient. Destination identity uses the well and
team, not the assembly's display name. Forge ExtendedAE Plus 1.6.2 has no newer
named-provider API, so its automatic selection of renamed assemblies is not promised.
The server validates the current recipe, selected inputs and target; client
quantities cannot redefine a recipe. Failed transfers retain or return the blank.
Upload helpers/payloads are internal and are not public Java API.

## 5. Materials, admission and persistence

- Progress syncs every 5 ticks; selected research stock is sampled every 20 ticks.
  Preparation and admission share the current stock snapshot within the same tick,
  then validate and extract the actual whole-round cost. Successful payment updates
  the shared amounts; failed validation, partial extraction or refunds invalidate
  the snapshot so subsequent admission reads storage again. Displayed stock is not
  a reservation. Only items in the controller's AE network are research supplies;
  player inventories and port buffers are excluded.
- Normal orders continuously prepare the next round. Shift orders sum the actual costs of every remaining round, including replacement ingredients, then reach the maximum in one run. Preparation snapshots its definition; maximum tasks use one research duration and its normal power per tick.
- Every 20 ticks, exact joint allocation compares stock and owned reserves. Desired quantities replace the queue and subtract remaining CPU deliveries. Multiple preparations share one stock scan and item index; ordinary items/tags visit candidate keys, while custom ingredients retain their predicate.
- Ordered output goes directly into the research cache. Other crafts consuming previously stocked base materials trigger automatic replenishment. Stopping preparation cancels only its own jobs and persists refunds. Ordered tasks reject stopping and pausing after admission.
- Native AE CPU links and remaining deliveries persist and reconnect on world reload. Portable controllers queue unfinished needs and cancel old links before being placed again.
- All materials must be present before a round starts. Overlapping item/tag
  requirements are solved as one joint allocation, so a single stock is never
  counted twice and declaration order does not matter.
- If the provider changes between validation and extraction, the round does not
  start and extracted materials are refunded. Refunds the network cannot accept
  yet are kept by the controller and retried; no new research is accepted until
  they are settled.
- The full cost is charged once at the start. Pausing, disconnecting, losing
  power, breaking the structure or building/dismantling then preserves both
  materials and progress, and resuming never charges the same round twice.
- Every prerequisite must reach its required completion count (default 1). If an
  in-progress follow-up research stops meeting its prerequisites after a command
  or config change, it keeps its materials and progress and waits.
- One round per research runs at a time; different branches use independent
  timers and power and can run alongside normal production on the same network.
- Started work stores a snapshot of materials, round, depth table, duration and
  power. Reloading definitions does not re-charge it. Completion counts are saved
  per research ID, while bonuses and unlock lists are computed from the current
  definitions. Shortening a depth table keeps the stored count and recomputes
  bonuses from the new final entry.
- Legacy saves migrate a "completed" flag to one completion; partially supplied
  legacy tasks are paused and top up the unpaid part on resume, keeping progress
  and round.
- Controller NBT, normal drops and the AE dismantle item all preserve completion
  counts, active tasks and pending refunds. A memory card does not copy them.
  Tasks or refunds that cannot be decoded stay stored and recover after a
  compatible reload.

---

## 6. Built-in research and unlock chain

| Research ID (prefix `molecularmanipulator:research/`) | Time per round | Research power | First-completion unlocks |
| --- | --- | --- | --- |
| `ae_foundation` | 600 ticks / 30 s | 256 AE/t | 7 AE material recipes, 27 stage-two material and intermediate recipes, pattern assembly |
| `sequence_array` | 600 ticks / 30 s | 512 AE/t | 6 Sequence Array components, Molecular Sequence Rewrite Array, Assembler Matrix Sequence Rewrite Core |
| `omni_computation` | 600 ticks / 30 s | 1024 AE/t | 10 Omni-Computation components and the Transfinite Compute Nexus |
| `event_horizon` | 600 ticks / 30 s | 2048 AE/t | Miniature Black Hole, Miniature White Hole and all 13 Singularity Hub structural blocks |
| `nomai_materials` | 600 ticks / 30 s | 256 AE/t | Ghost Matter and Gravity Crystal; one round, stage `0`, `sort_order: 35`, requires one `ae_foundation` completion |
| `machine/<machine_key>` | 600 ticks / 30 s | 512 AE/t | Recipes imported from that addon machine (when the mod and machine are present) |

The 30 seconds applies to the first unlock and to every later deep-research round
of the built-in researches. Custom `duration` values stay free in ticks and still
default to 1200; a started round keeps the duration snapshot from its start.

Tier 3 `event_horizon` requires one completion each of `sequence_array` and `omni_computation`. Its first-round materials equal both complete current blueprints, including controllers: 19 types and 4,634 blocks. It uses the nine-round depth multipliers and consumes stored ME items without dismantling placed structures. The Miniature Black Hole recipe uses 10,000 `ae2:singularity`; the Miniature White Hole uses 10 Miniature Black Holes. Miniature Supernova unlocks in the same branch and consumes 100 Miniature Black Holes and 100 Miniature White Holes. These recipes use numeric long `ae_inputs` and run in the well’s Pattern Assembly. The hub controller and White Hole Resource Core each consume one Miniature Supernova. The 11 fabrication recipes for hub parts no longer use the old Forge-only 10,000× ingredient cost increase; outputs, duration and power are unchanged. Base Stairs and Slabs instead use crafting-table shaped recipes: six Base Casings yield four stairs; three casings in a row yield six slabs. These two recipes are omitted from the research unlock list; their Base Casing ingredient still requires the branch.

These stage-two branches require **one** `ae_foundation` completion by default.
Built-in additions use IDs under
`molecularmanipulator:fabrication/research_materials/<modid>/<item>`. Addon machine
recipes use `molecularmanipulator:fabrication/import/machine/<machine_key>/<output>`;
each machine with supported recipes has its own research branch. The importer reads
the effective recipe manager after reload, including changes made through KubeJS
`ServerEvents.recipes`. Distinct input branches remain separate recipes. Identical
inputs and counts for the same output are merged, while the research panel shows one
output row with the number of branches. Supported AE item, fluid, lightning, and data
resources keep their native ingredient identity in JEI.

Without AdvancedAE the Omni-Computation branch and its material recipes do not
load, and the interface lists nothing for them. The Sequence Array branch is
guarded by `required_mods: ["extendedae"]`.

The Molecular Sequence Rewrite Array (`molecular_manipulator`) and the Assembler
Matrix Sequence Rewrite Core (`assembler_matrix_molecular_core`) moved into the
stage-two Sequence Array branch: their crafting recipes are now well recipes
using the same materials and counts, at 400 ticks and 512 AE/t base. The branch's
first completion unlocks both, and its deep research gives them the same speed
and parallel bonuses. Already-built machines keep working.

The Transfinite Compute Nexus recipe, `molecularmanipulator:transfinite_compute_nexus`,
is unlocked by the Omni-Computation branch at 1200 ticks and 4096 AE/t before
production bonuses, inherits that branch's well bonuses, and is itself gated on
AdvancedAE. Once placed, the block's idle draw is configured separately through
`transfinite_compute_nexus.idle_power`, defaulting to 16384 AE/t; that setting
covers only the single-block nexus, while the Omni-Computation Core multiblock
keeps its fixed 8192 AE/t idle draw.

The well controller, the five structural blocks and the four item/fluid ports are
crafted from vanilla AE materials and are not gated by research. Pattern
assemblies are crafted inside the well and need the first tier-one completion.

Service blocks link to the controller on the **24 positions in front of the well**
and the **20 central platform positions** (five on each of the four collar
segments), 44 bays in total. The nine former outer positions are no longer
accepted. Pattern assemblies and the four item/fluid ports share the same bay set.
The blocks themselves can be placed anywhere, but only a bay position links to the
controller; the placement preview highlights the legal bays.

---

## 7. Batching, pattern lookup and known limits

Manual port crafting and pattern assemblies share the same research bonuses.
Manual item buffers compute the round's batch size from live stock, output space
and power; long amounts are never packed into ordinary ItemStacks.

Pattern assemblies implement the public `OmniBatchCraftingProvider` API and
support the long batches of this mod's computation system. Inputs accept every
registered AEKey type, and extra resources are declared through `ae_inputs`.
Inputs and outputs are stored persistently as AE keys with long amounts, and the
work is proportional to the number of distinct materials, not to the craft count.
Ordinary single-craft AE delivery uses the same persistent batch and can merge
same-recipe delivery before processing starts.

Assemblies own their input, output and refund buffers. Products and pending
refunds are written back to the assembly's ME network; when the network cannot
accept them they stay in the assembly rather than being pushed to a manual output
port. Blocked outputs or a save/reload never discard accepted materials, and
removing one block does not collect other assemblies' inventories.

Pattern lookup indexes the **complete output map including amounts**, and reuses
the cached research definitions and recipe-ownership index. Candidates with the
same output keep RecipeManager order, and every input is validated again per
attempt. The index rebuilds automatically when the recipe manager's snapshot is
replaced, which covers data-pack reloads and `replaceRecipes`. Completion counts
are read live from each controller, so unlocks, revocations and save restores
never inherit another controller's or a stale state.

Parallel is a limit, not a guarantee: the actual batch still depends on
materials, power, output acceptance and each AEKey's long capacity. For example,
when one craft outputs 16 of the same item, a single batch is capped at
`Long.MAX_VALUE / 16`. Power is charged as the recipe's per-tick draw times the
batch's craft count.

Native tests cover the numeric side through the public API: the pattern assembly
accepts and commits a 3,000,000,000-craft generic batch and keeps those amounts
long-valued across NBT round trips, while the Sequence Rewrite Array and
Assembler Matrix providers prepare `Long.MAX_VALUE / 4` crafts with exact output
counts and reject multiplication or buffer overflow without consuming inputs.
That verifies capacity, not that any pack has free materials or power.

Started work keeps its processing snapshot. New or not-yet-started work uses the
current recipe permissions and bonuses; queued work stores material ownership and
the recipe ID, so unstarted batches re-check the current recipe, permission and
profile instead of reusing old figures. Work that can no longer proceed keeps its
materials inside the assembly and can be returned as pending input.

### 7.1 Known limitations

- Overlapping alternatives with identical outputs can match a different recipe
  while a batch is split, changing its time and power.
- A reload that introduces an earlier matching recipe can leave an existing queue
  waiting even though its original recipe still exists.
- A queue without a pattern is refunded when the pattern definition disappears,
  not when the matched recipe changes.

Neither output indexing nor API admission should be treated as a fix for these.

---

## 8. JEI and ports

JEI labels each well recipe at the top with the research tier and name that
grants it; hovering shows the full research conditions, and a recipe granted by
several researches lists all of them. Recipes without research show
"Basic recipe · No research", and recipes whose research is not configured show
"Research not configured". The time and power shown at the bottom are base
values; deep-research bonuses are applied by the controller.

AE input and output slots show the full recipe quantity on hover and preserve
fluid NBT. JEI uses native ingredients for recipe and use lookup when available,
including Applied Mekanistics chemicals and Soulplied Energistics Backport's Warden
Soul. Resources without a native JEI ingredient appear as AE stacks in the recipe.

| Port | Behaviour |
| --- | --- |
| Item input port, fluid input port | With a bound controller and an online AE grid, "Return all to AE" sends this port's buffer back to that network; what cannot be accepted stays. |
| Item output port, fluid output port | "Auto output" is off by default; when enabled it moves contents to adjacent containers in the selected directions every 5 ticks, deducting only what was actually accepted. |
| Output directions | Up, down, north, south, west and east toggle independently, and all six start off. Enabled sides use AE2's highlighted (light-blue) button sprite and are drawn with brackets; hovering tints the button mint, and several sides can be active at once. Each button shows the adjacent block's icon and its name on hover, updates after the neighbour changes, uses world directions, and connects to the neighbouring container's face that points at this port. |
| Pattern assembly | Shows AE connection state and occupied pattern count; supports naming, and an unsaved name survives window resizing. |

Buffer capacity is 16 item slots (4×4) and four independent fluid tanks of
2,147,483,647 mB each; incoming fluid merges into matching tanks before using
empty ones.

All four fluid buffer slots on the fluid input and output ports allow manual
transfer in both directions: right-click a slot with a fluid container in hand to
pour in, or with an empty container to fill it, one container per action. A full
bucket becomes an empty bucket and vice versa, and this is a real exchange even
in creative mode. Drawing water from a stack of empty buckets puts the filled
bucket into your inventory and decrements the held stack; if the result cannot fit
in the inventory, nothing happens. A full slot, an incompatible fluid or too
little fluid to fill a bucket never consumes the container or the fluid. The
original left-click behaviour (fill at an input port, take from an output port)
is unchanged.

Automatic output transfer does not require the interface to stay open. With no
direction selected it stops, and unloaded neighbouring chunks are not force
loaded. Items and fluids are only sent to adjacent containers, never dropped into
the world. Saved direction settings are not reset when defaults change, and the
output switch and directions are saved with the world, the AE dismantle settings
and the port items packed by a controller batch dismantle. Breaking a port
normally only preserves them while it still holds cached materials; breaking an
empty port drops a plain block and the auto-output and direction settings are
lost.

---

## 9. Administration commands

Requires cheats or permission level 2. Without coordinates, look at a Matter
Fabrication Well controller within 16 blocks; alternatively append `x y z`,
including `~` relative coordinates. The server console must specify coordinates,
and the target chunk must be loaded. Commands act only on that controller, do not
require a formed structure or an online AE grid, and never charge materials.

| Command | Effect |
| --- | --- |
| `/matter_research unlock_all` | Sets every available research on the target controller to its maximum depth, including KubeJS-added ones. |
| `/matter_research complete <research ID> true` | Sets one research to its maximum depth. |
| `/matter_research complete <research ID> false` | Clears one research to zero completions. |
| `/matter_research set <research ID> <count>` | Sets one research's completion count; `0` clears it and values above the maximum are clamped. |

```mcfunction
/matter_research unlock_all
/matter_research set molecularmanipulator:research/ae_foundation 5
/matter_research complete molecularmanipulator:research/sequence_array true
/matter_research complete molecularmanipulator:research/sequence_array false
/matter_research set molecularmanipulator:research/omni_computation 999 100 64 200
```

Research IDs have tab completion. The count argument accepts 0 through
9223372036854775807 and the stored value is clamped to that research's current
`depths` length. Without AdvancedAE, Omni-Computation is absent from completion
and from `unlock_all`, and naming it directly reports it as unavailable.

Changing a research's state or count ends that research's active attempt. Already
spent materials are not refunded, and nothing extra is charged; `unlock_all` ends
the active attempts of everything it maxes out. Setting one research leaves other
branches' counts, tasks and invested materials alone. Reverting tier one pauses
unfinished tier-two research until the prerequisite is met again (one completion
by default), while tier-two completion records and granted production permissions
are kept. Results are written to the controller's NBT and pushed to open menus.

---

## 10. Java API

```java
// Mutations must run on the owning server thread.
MatterResearchApi.start(controller, "molecularmanipulator:research/ae_foundation");
MatterResearchApi.setPaused(controller, "molecularmanipulator:research/sequence_array", true);
int rounds = MatterResearchApi.completionCount(controller, "molecularmanipulator:research/ae_foundation");
int effective = MatterResearchApi.setCompletionCount(controller, "molecularmanipulator:research/ae_foundation", 999L);
MatterResearchApi.setCompleted(controller, "molecularmanipulator:research/sequence_array", true);
MatterResearchApi.unlockAll(controller);
boolean unlocked = MatterResearchApi.isRecipeUnlocked(controller, "molecularmanipulator:molecular_center_controller");
var profile = MatterResearchApi.productionProfile(controller, fabricationRecipe);
long parallel = profile.parallel();
int ticks = profile.ticks();
var definitions = MatterResearchApi.definitions(serverLevel);
```

The class is `com.atir.molecularmanipulator.research.MatterResearchApi`. Use
`compileOnly` against the mod JAR, install the mod separately at runtime, and do
not embed these classes. There is no numeric ABI negotiation for the research
API; the separate batch API stays at v1.

| Entry point | Contract |
| --- | --- |
| `definitions(Level)` | Available definitions sorted by `sort_order`, then ID; definitions whose `required_mods` are missing are filtered out. |
| `orderMissing(controller, resourceId, toMaximum)`, `stopPreparation(controller, resourceId)` | Server owner-thread operations returning whether the request was accepted. Ordering continuously prepares materials; `true` targets all remaining rounds. Stop accepts preparation only and returns `false` once research starts. |
| `start(controller, id)`, `setPaused(controller, id, paused)` | Return whether the operation was accepted. `start` resumes an existing task instead of failing, and returns `false` for an unknown, unavailable, maxed-out, refund-blocked or prerequisite-blocked research. Ordered tasks reject `setPaused`; ordinary manual tasks using `setPaused(..., false)` re-check the structure, grid, refunds and prerequisites and pays any unpaid part, so it can return `false`. |
| `completionCount`, `isCompleted` | Query completions; `isCompleted` means at least one completion, not maximum depth. |
| `canUseRecipe`, `isRecipeUnlocked` | Permission checks for other recipe executors, which must call them to enforce their own rules. `canUseRecipe` takes a `MatterFabricationRecipe`. |
| `productionProfile` | `(parallel, ticks)` for the current completed branches of that recipe: highest parallel, shortest time; an unowned recipe returns parallel `1` and its raw processing time. |
| `setCompletionCount`, `setCompleted`, `unlockAll` | Administrative mutations that clamp to the current maximum depth and end affected active attempts; reserved preparation materials are returned, while started research costs remain spent. Negatives throw; the count is `int` and `unlockAll` returns the number of definitions it processed. None of them checks permissions — the caller must. |
| `prerequisitesMet`, `requiredPrerequisiteLevel` | Default one completion per prerequisite, and `false` for a prerequisite missing from the `available` list passed in — pass `definitions(level)`. Java map value `0` is the data-pack `"max"`. |

Mutations throw `IllegalStateException` when called off the owning server thread;
live queries should also run on the owning server thread unless the caller holds an immutable snapshot. Complete progress can be read on the server thread with
`controller.getResearch().save()`.

Java mods can build modified definitions through the copy API:

```java
var parent = new ResourceLocation("molecularmanipulator:research/ae_foundation");
var three = existingResearch.withPrerequisiteLevels(Map.of(parent, 3));
var full = existingResearch.withPrerequisiteLevels(Map.of(parent, 0)); // Java 0 == "max" in data
int required = MatterResearchApi.requiredPrerequisiteLevel(three, parentResearch);
boolean eligible = MatterResearchApi.prerequisitesMet(three,
        MatterResearchApi.definitions(serverLevel), controller.getResearch()::completionCount);
```

`withPrerequisiteLevels` returns a new definition and leaves the old one and all
player progress untouched; it replaces the level map rather than merging it. The
returned definition must go through the normal recipe registration or replacement
path. The 9- and 10-argument constructors remain available and default to one
required completion per prerequisite; the full canonical constructor takes
`Map<ResourceLocation, Integer> prerequisiteLevels` as its last parameter. The
Java map accepts positive counts or `0` for maximum, while JSON and KubeJS accept
a positive integer or the string `"max"` and reject `0` and negatives.

Other recipe executors must call the permission and production-parameter hooks
themselves.
