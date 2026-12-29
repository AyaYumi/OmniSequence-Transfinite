# Star Orrery Upgrade Rules (Datapack & KubeJS)

Use `molecularmanipulator:star_orrery_upgrade` recipes to customize **L4–L9** certification requirements, energy calibration costs, and auto-build behavior for the **Star Computation Engine (Nine-Ring Star Orrery)**. For structure setup and gameplay, see [README.md](../README.md) or press **G** in game.

Current for **OmniSequence: Transfinite `26.1.0.0`** · **Minecraft `26.1.2` / NeoForge / Java 25** · Mod ID `molecularmanipulator`.
[中文版](star-orrery-upgrades.zh-CN.md) · [API Index](README.md) · [Well & Research API](matter-research-api.md)

Minecraft 26.1.2 uses data pack format `101.1`. The KubeJS snippets illustrate the JSON declarations; script integration has not been verified on this platform.

---

## 1. Default L1–L9 Anchor Progression

- **L1–L3** are hardcoded built-in automatic ring tiers and cannot be overridden by custom upgrade recipes (nor skipped).
- **L4–L9** ship as `data/molecularmanipulator/recipe/star_orrery_upgrade/l4.json` through `l9.json` (`auto_build: true`, `energy: 0`, `ae_per_tick: 1`, `anchors` leaf only).

| Level | Ring Delta | Cumulative Reference | Cumulative Quantum | Cumulative Terminal | Default Energy / Research / Quests |
| --- | --- | ---: | ---: | ---: | --- |
| **L1** | +24 Reference | 24 | 0 | 0 | None (built-in) |
| **L2** | +32 Reference | 56 | 0 | 0 | None (built-in) |
| **L3** | +40 Reference | 96 | 0 | 0 | None (built-in) |
| **L4** | +48 Quantum | 96 | 48 | 0 | None |
| **L5** | +56 Quantum | 96 | 104 | 0 | None |
| **L6** | +64 Quantum | 96 | 168 | 0 | None |
| **L7** | +72 Terminal | 96 | 168 | 72 | None |
| **L8** | +80 Terminal | 96 | 168 | 152 | None |
| **L9** | +88 Terminal | 96 | 168 | 240 | None |

Anchor tier IDs `reference`, `quantum`, and `terminal` correspond to `molecularmanipulator:reference_star_position_anchor`, `quantum_star_position_anchor`, and `terminal_star_position_anchor`.

---

## 2. Recipe Schema (`molecularmanipulator:star_orrery_upgrade`)

Upgrade declarations are server recipes that neither craft nor output items.

| Top-Level Field | Requirement |
| --- | --- |
| `type` | `"molecularmanipulator:star_orrery_upgrade"` |
| `level` | Required exact int (`1..9` in codec; only `4..9` are customizable) |
| `energy` | Required finite non-negative JSON number in AE (`0` allowed) |
| `ae_per_tick` | Required finite JSON number `> 0` in AE/t (must remain positive even when `energy: 0`) |
| `auto_build` | Optional boolean, default `false`. When `true`, starting an upgrade withdraws missing anchors from player inventory first then ME storage and places them transactionally; when `false`, rings must be built manually first. |
| `conditions` | Required non-empty condition tree (either a group or a leaf). |

### Condition Tree Rules

- **Limits:** Maximum nesting depth **`32`** (root = `0`); maximum combined condition nodes + targets **`1,024`**.
- **Groups:** `type: "all" | "any" | "at_least"`, non-empty `children` array (no `targets`), optional `required` (`1..children.length`, default `1`, used by `at_least`), optional `title` (translation key or literal string).
- **Leaves:** `type: "anchors" | "machines" | "research" | "nodes" | "ftb_quests"`, non-empty `targets` array of `{ "id": "...", "count": 1, "title": "" }` (no `children`).
  - `match`: `"all"` (default), `"any"`, or `"at_least"`.
  - `required`: exact int `1..targets.length` (default `1`; counts passing target entries under `at_least`, never sums counts).
  - `count`: exact int `1..2,147,483,647` (default `1`, never string/float). For boolean leaves (`nodes`, `ftb_quests`), keep `count: 1`.
  - `same_machine`: boolean, default `true` (applies to `research` only).
  - `formed`: boolean, default `true` (applies to `machines` only).
  - `title`: optional display override (translation key or literal text) on groups, leaves, or individual targets.
- Targets evaluate independently (never consume or partition machines). Use `count: 3` on one target instead of repeating the same ID three times.

---

## 3. Five Leaf Types & Exact Evaluation Semantics

1. **`anchors`:** Target `id` must be `reference`, `quantum`, or `terminal`; `count` is cumulative placed anchors. In UI preview when `auto_build: true`, available player inventory + ME stock counts up to the slots included in the target tier (`max(placed, min(required, placed + available))`). During active calibration, only **placed** anchors count. Auto-assembly always withdraws actually missing anchors and rolls back completely on any placement obstruction or permission failure.
2. **`machines`:** Target `id` is a block ID or `#block_tag`. Counts unique loaded, non-removed, active primary controller `BlockEntity` instances on the core's exact `IGrid` (quantum bridges merging into the same `IGrid` count; proxies, items, folded packages, and separate grids do not). When `formed: true`, invokes native formation checks on Star Orrery, Matter Fabrication Well, Sequence Array, Omni-Computation Core, Assembler Matrix Sequence Rewrite Core, Singularity Hub, and Star Sea Mainframe (unrecognized third-party controllers count as formed when active on the grid).
3. **`research`:** Queries `completionCount` on loaded, active, formed, non-building, non-dismantling Matter Fabrication Wells on the same `IGrid` (the research definition must still exist in the current `RecipeManager`).
   - `same_machine: true`: one single well must satisfy the entire leaf's `targets` and `match`.
   - `same_machine: false`: takes the **maximum** completion count per target across all eligible wells (never sums across wells).
4. **`nodes`:** Legacy 5-bit compatibility check accepting only short IDs `foundation`, `material`, `quantum`, `terminal`, `transfinite`. Reads `core.getUnlockMask()` (owning core's bound team permanent record only — never same-grid borrowed unlocks or GUI viewer's team).
5. **`ftb_quests`:** Read-only reflection bridge checked against the **FTB Quests `26.1.2.1` and `26.1.2.10`** APIs. Target `id` is a 1–16 hex digit string with optional `0x`/`0X` prefix representing a positive signed 64-bit long (`1..7FFFFFFFFFFFFFFF`; never pass JS numbers). Queries `core.getBoundTeam()` via `ServerQuestFile.exists()`, `ServerQuestFile.getInstance()`, `getBase(long)`, `getNullableTeamData(UUID)`, `TeamData.isCompleted(QuestObject)` for Quests, and `getProgress(Task) >= getMaxProgress()` (`max > 0`) for Tasks (parent Quest completion does not imply Task completion). Never triggers completion, consumes items, or creates team data. Fails closed if FTB Quests, team data, or the target ID is unavailable.

---

## 4. Datapack & KubeJS Examples

### Datapack Override

Override a built-in tier using the **exact same recipe ID** (`data/molecularmanipulator/recipe/star_orrery_upgrade/l4.json` with data pack format `101.1` for MC 26.1.2: set `pack.min_format` and `pack.max_format` to `[101, 1]` in `pack.mcmeta`). Adding a second declaration with a different ID for the same level causes a **conflict** rather than merging rules.

### KubeJS Example: Replacing L7 with Nested Conditions

```js
ServerEvents.recipes(event => {
  const type = 'molecularmanipulator:star_orrery_upgrade';
  event.remove({ type: type, id: 'molecularmanipulator:star_orrery_upgrade/l7' });

  event.custom({
    type: type,
    level: 7,
    auto_build: false,
    energy: 9830400,
    ae_per_tick: 4096,
    conditions: {
      type: 'all',
      title: 'L7: Pack Certification',
      children: [
        { type: 'nodes', match: 'all', targets: [{ id: 'material' }] },
        {
          type: 'research', same_machine: true, match: 'all',
          targets: [
            { id: 'molecularmanipulator:research/sequence_array', count: 3 },
            { id: 'molecularmanipulator:research/omni_computation', count: 1 }
          ]
        },
        {
          type: 'at_least', required: 2,
          children: [
            {
              type: 'ftb_quests', match: 'all',
              targets: [{ id: '1234567890ABCDEF' }, { id: '0x234567890ABCDEF0' }]
            },
            {
              type: 'machines', formed: true, match: 'all',
              targets: [
                { id: 'molecularmanipulator:molecular_center_controller', count: 2 },
                { id: 'molecularmanipulator:omni_computation_controller', count: 1 }
              ]
            },
            {
              type: 'research', same_machine: false, match: 'any',
              targets: [
                { id: 'molecularmanipulator:research/sequence_array', count: 4 },
                { id: 'molecularmanipulator:research/omni_computation', count: 2 }
              ]
            }
          ]
        }
      ]
    }
  }).id('kubejs:star_orrery_upgrade/l7');
});
```

---

## 5. Calibration Lifecycle, Reloads & Persistence

- **Effective level:** Always `min(litRings, certifiedLevel)`. New cores start at `certified = 3`. L4–L9 advance strictly one level at a time (`target == certified + 1`). Completing an upgrade resets `overclocked = false` so previous-tier overclock payments do not carry over.
- **Energy calibration:** When `energy > 0`, `serverTick()` extracts `min(ae_per_tick, energy - paid)` via `extractAEPower(MODULATE)` while the grid is active and all conditions pass, re-verifying everything before certifying. Neither overclocking nor well parallelism speeds up calibration.
- **Manual pause vs auto-block:** Clicking **Pause** keeps `target` and `paid_ae` but clears `running = false` (requires clicking **Resume**). Power loss, missing channels, damaged structure, unmet live conditions, or missing/conflicting rules pause progress while preserving `running = true` and resume automatically once resolved.
- **`/reload`:** Active upgrades evaluate the live `RecipeManager` every tick. Price increases charge only the remaining difference; price drops do not refund AE; existing certifications are never revoked.
- **Per-core persistence & legacy migration:** Saved in core NBT under `star_orrery_upgrade` (`version`, `certified_level`, `target_level`, `paid_ae`, `running`, `migration_pending`) and carried in `minecraft:custom_data` on drop/dismantle/reclaim alongside `entropy_team`. Legacy cores lacking `star_orrery_upgrade` enter `migration_pending` and certify `max(3, verifiedLitRings)` only after core, foundation, and a full live ring scan complete.
- **Fail-closed:** Duplicate declarations for the same level, missing L4–L9 declarations, or invalid targets block calibration rather than falling back to hidden defaults.
