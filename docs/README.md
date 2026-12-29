# Author Reference & Configuration

**OmniSequence: Transfinite `26.1.0.0`** · Minecraft **`26.1.2` / NeoForge** · Java **25** · Mod ID `molecularmanipulator`.

[简体中文](README.zh-CN.md) · [English README](../README.md) · [Local Build Dependencies](../libs/README.md)

This reference is for modpack authors, server administrators, and mod developers customizing recipes, research, upgrade rules, server configuration, or provider integrations. For installation and gameplay, see [README.md](../README.md) or press **G** in game.

---

## Documentation Index

| Topic | English | 中文 |
| --- | --- | --- |
| Matter Fabrication Well recipes, research & machine imports | [matter-research-api.md](matter-research-api.md) | [matter-research-api.zh-CN.md](matter-research-api.zh-CN.md) |
| Star Research nodes (`star_research`) & Recipe Permissions (`recipe_lock`) | [star-research-and-permissions.md](star-research-and-permissions.md) | [star-research-and-permissions.zh-CN.md](star-research-and-permissions.zh-CN.md) |
| Nine-Ring Star Orrery upgrade rules (`star_orrery_upgrade`) | [star-orrery-upgrades.md](star-orrery-upgrades.md) | [star-orrery-upgrades.zh-CN.md](star-orrery-upgrades.zh-CN.md) |
| Crafting Provider APIs (Batch SPI v1 & BigInteger Exact API) | [omni-provider-api.md](omni-provider-api.md) | [omni-provider-api.zh-CN.md](omni-provider-api.zh-CN.md) |

### Three Independent Progression Systems

1. **Well Research (`matter_research`)** — Stored per Matter Fabrication Well controller; unlocks recipes and reduces processing time (9 rounds by default). The same-network Star Computation Engine sets the batch limit.
2. **Star Research (`star_research` + `recipe_lock`)** — Permanent per-team crafting permission stored in Overworld SavedData. The sole built-in node is **Single-Block Integration** (`molecularmanipulator:material`: actual L3, `information_cost: 0`, `prerequisites: []`, manual unlock), and the sole bundled lock (`molecularmanipulator:recipe_locks/material`) restricts only `molecularmanipulator:molecular_manipulator` and `molecularmanipulator:transfinite_compute_nexus`. Multiblock controllers have no default Star Research lock.
3. **Orrery Certification (`star_orrery_upgrade`)** — Stored per Star Computation Engine core; caps usable ring level at `min(litRings, certifiedLevel)` (L1–L3 automatic; L4–L9 configurable).

Machine imports additionally enforce a minimum of **3 completions in `sequence_array` and 3 completions in `omni_computation`** (and `stage >= 4`) regardless of custom datapack overrides.

---

## Versions, Java Contracts & Optional Integrations

- **Required runtime:** NeoForge `26.1.2.130+`, Minecraft `26.1.2`, Java `25`, AE2 `[26.1.15-beta,26.2)`, ExtendedAE `26.1-1.1.3-neoforge+` (Glodium `26.1-1.2-neoforge`), and **AppliedEnhancements `1.2.3-mc26.1.2+`** providing `AelisPlannerControlApi.registerGridProvider`, `AelisBatchExecutionContext`, `AelisExactCraftingPlanApi`, `AelisCpuExecutionOwner`, `AelisCpuExecutionApi`, `AelisCycleRuntimeAccess`, `AelisCalculationAdmission`, and `AelisSmartDoublingApi`. See [AppliedEnhancements API Integration](https://github.com/AyaYumi/AppliedEnhancements/blob/26.1.2/docs/API_INTEGRATION.md).
- **Incompatible:** ExpandedAE `2.1.1` (conflicting AE2 Pattern Provider Mixin).
- **Compile & runtime rules:** Reference OmniSequence and optional mods with `compileOnly`, isolate optional class loading behind mod-present checks, never bundle third-party classes, and always register adapters against AE2's original `ICraftingProvider` instance (never replace it in `CraftingService.getProviders`).
- **Thread safety:** All research mutations (`MatterResearchApi`) and live controller/research reads belong on the owning server thread; cross-thread callers must only read immutable snapshots. Internal `blockentity`, `mixin`, and renderer packages carry no binary-compatibility guarantee.
- **Public Javadoc:** Generated with `./gradlew apiJavadoc` into `build/docs/api/`. Local build JAR setup is in [libs/README.md](../libs/README.md).

### Optional Integration Matrix

These are code paths, not a guarantee for every modpack. Legacy hooks and rows marked unverified have not been validated on Minecraft 26.1.2. LDLib2 is only required when installing ECO.

| Mod (`modId`) | Version Gate / Status | Behavior in Code |
| --- | --- | --- |
| **Neo ECO AE Extension** (`neoecoae`) | Optional `[26.3.3,)`; requires **LDLib2 `26.1.2.53+`** on both sides | Registers `ECOFastPathDispatchProvider`, post-accounting output flush, & `ECOExternalCrafting`, big-order parent bridging, terminal inventory snapshots, and Integrated Working Station well import. |
| **Thunderbolt Core** (`thunderbolt`) | `ThunderboltOmniCpuDispatchMixin` strictly requires **`>= 2.1.0-alpha+26.1.2`** | L7+ `IBatchCraftingProvider` dispatch bridge; Pattern Assembly also implements `IBatchCraftingProvider`. |
| **AE2 Lightning Tech** (`ae2lt`) | Unverified (runtime reflection) | L7+ Overloaded / Extended Overloaded Pattern Provider adaptive doubling; 5 machine well imports + `ae2lt:lightning` key support. |
| **ExtendedAE Plus** (`extendedae_plus`) | Unverified; Well upload is a legacy hook for **`1.6.4.1` only** | Routes encoding-terminal matrix uploads to opted-in Sequence Arrays; `1.6.4.1` adds automatic Fabrication Well upload & target selection (supports renamed assemblies). |
| **AdvancedAE** (`advanced_ae`) | Optional `[26.1.7,26.2)`; recipe-lock mixins **strictly `26.1.7`** | Enables Omni/Transfinite items & research branches; `26.1.7` enforces `recipe_lock` on Reaction Chamber & Quantum Crafter; imports Reaction Chamber recipes to Well. |
| **MMCR** (`mmcr`) | Legacy `MmcrPatternReservationMixin`, **`0.2.3` only** | Invalidates stale restored `cachedPatternRecipe` entries on `MachineControllerBlockEntity`; ME Pattern Interfaces receive bounded single-craft fallback. |
| **MEGA Cells** (`megacells`) | Unverified `MegaCellsDecompression`, **`4.11.0` only** | Direct exact-batch admission for `DecompressionService` / `DecompressionPattern`. |
| **Data Energistics** (`data_energistics`) | Unverified; `3.4.0` was tested on the previous platform | Exposes unique persistent IDs per physical/virtual Omni CPU lane and supports virtual-order completion. |
| **UselessMod** (`useless_mod`) | Unverified (runtime bridge) | Registers BigInteger adapter (`omnisequence:useless_multiblock_alloy_furnace_api`) and post-accounting direct return (`omnisequence:useless_native_direct_return`), controlled by `omni_direct_native_output_return`. |
| **Mekanism / Applied Mekanistics / Mekanism Extras** | Unverified (reflective `MethodHandle`) | Multi-key L7+ Pattern Provider batch capacity proofs for Metallurgic Infuser, Chemical Injection Chamber, Osmium Compressor, Purification Chamber, Pressurized Reaction Chamber (PRC), and ItemStack+Chemical factories. |
| **FTB Teams** (`ftbteams`) | Optional `[26.1.2.1,)`, API target `26.1.2.5` | Team UUID ownership for wells, Star Orreries, wireless hubs, black/white holes, and `RecipeMachineOwnership`. |
| **FTB Quests** (`ftbquests`) | API checked against `26.1.2.1` and `26.1.2.10` | Read-only Quest & Task completion evaluation for `ftb_quests` Orrery upgrade leaves. |
| **JEI** (`jei`); AE2 integration is built in | Client `[29.54.0.123,30)` | Recipe/structure categories, Star Signal ingredient type, Well upload button, and recipe-lock tooltips. |
| **Antarchy** (`antarchy`) | Unverified (reflective) | Yields Gravity Crystal player-gravity rotation while Antarchy actively forces/inverts/transitions gravity. |
| **AE2 Labeled Patterns / AE2 Utility / AE2CS / Lithium** | Unverified (mod-present gated) | Unwraps segmented pattern containers (`ae2labeledpatterns`); NBT tear & JEI amount fixes (`ae2utility`); 3 machine well imports (`ae2cs`); moving Singularity Hub collision injection (`lithium`). |

---

## Configuration

- **Gameplay / Server config:** `config/omnisequence-transfinite-server.toml` — registered as NeoForge **`Type.COMMON`** (instance-wide, **not** inside `<world>/serverconfig/`). In multiplayer, edit the server's file.
- **Client rendering config:** `config/omnisequence-transfinite-client.toml` — registered as NeoForge **`Type.CLIENT`**.

Launch once to generate default files, stop the client/server, edit existing tables (do not duplicate `[section]` headers), save, and restart. `/reload` reloads datapacks and KubeJS recipes only — not TOML config files. Shared AELIS planner settings live in AppliedEnhancements' own config.

### Server / Common Fields (`omnisequence-transfinite-server.toml`)

| TOML Path | Default | Range & Behavior |
| --- | --- | --- |
| `sequence_array.pattern_pages` | `200` | `1..300`; 36 pattern slots per page (`7,200` slots default, max `10,800`) |
| `sequence_array.build_blocks_per_tick` | `32` | `1..256`; maximum Sequence Array blocks dismantled per tick |
| `sequence_array.idle_power` | `128` | `1..4096` AE/t base idle draw for Sequence Array controller |
| `multiblocks.force_load_chunks` | `true` | Mod-owned chunk tickets for formed/building multiblock footprints (Miniature White Holes always stay loaded) |
| `singularity_hub.singularity_collection.item_tags` | `["#c:raw_ores", "#c:raw_materials", "#minecraft:raw_ores", "#minecraft:logs", "#c:logs"]` | Item tags (`#` optional); merged and deduplicated; `[]` disables collection |
| `singularity_hub.singularity_collection.item_blacklist` | `[]` | Exact `namespace:item` IDs excluded from collection; overrides `item_tags` |
| `singularity_hub.singularity_collection.tag_blacklist` | `[]` | Exclude items in these tags (`#` optional) |
| `singularity_hub.singularity_collection.mod_blacklist` | `[]` | Exclude items from these mod namespaces |
| `singularity_hub.singularity_collection.regex_blacklist` | `[]` | Exclude items whose registry ID contains a Java regex match |
| `singularity_hub.singularity_collection.batch_size` | `1000` | `1..1,000,000` of each eligible item produced per cycle |
| `singularity_hub.singularity_collection.interval_ticks` | `20` | `1..1200` ticks between collection cycles (live change resets cycle timer) |
| `singularity_hub.singularity_duplication.item_blacklist` | `[]` | Exact `namespace:item` IDs blocked from copying on both hubs across all component variants |
| `singularity_hub.singularity_duplication.tag_blacklist` | `[]` | Block copying items in these tags (`#` optional) |
| `singularity_hub.singularity_duplication.mod_blacklist` | `[]` | Block copying items from these mod namespaces |
| `singularity_hub.singularity_duplication.regex_blacklist` | `[]` | Block copying items whose registry ID contains a Java regex match |
| `singularity_hub.singularity_duplication.block_nbt_items` | `true` | Block copying samples with added, changed, or removed data components |
| `singularity_hub.singularity_duplication.energy_priority` | `["fe", "ae"]` | Non-empty ordered list of `"fe"` / `"ae"`; single cycle uses first available source without mixing |
| `singularity_hub.singularity_duplication.fe_per_unit` | `1000` | `1..2,147,483,647` FE per mB of Singularity Sequence Matter |
| `singularity_hub.singularity_duplication.ae_per_unit` | `256` | `1..2,147,483,647` AE per mB of Singularity Sequence Matter |
| `singularity_hub.singularity_duplication.matter_per_black_hole` | `20` | `1..1,000,000` mB generated per Miniature Black Hole per cycle |
| `singularity_hub.singularity_duplication.interval_ticks` | `20` | `1..1200` ticks between fluid-generation cycles; missed/unloaded cycles never catch up |
| `omni_computation.dispatch.omni_batch_dispatch_enabled` | `true` | Enables L7+ capacity-based batch dispatch; `false` forces bounded single-craft dispatch |
| `omni_computation.dispatch.omni_compat_dispatch_max_calls_per_tick` | `16` | `1..16`; server-wide single-craft fallback pushes per tick across all L7+ Omni controllers |
| `omni_computation.dispatch.omni_compat_dispatch_max_time_us` | `2000` | `250..2000` µs shared soft L7+ dispatch window per tick; shrinks as average server MSPT approaches `45` |
| `omni_computation.dispatch.omni_dispatch_max_work_units` | `64` | `8..64`; per-controller per-tick L7+ work budget (12 units funded per transaction lane) |
| `omni_computation.dispatch.omni_coalesce_return_notifications` | `true` | Coalesces `postChange` notifications per `AEKey` during exact-job output insertion |
| `omni_computation.dispatch.omni_direct_native_output_return` | `true` | Enables UselessMod intermediate output direct return to its live-bound same-grid CPU |
| `transfinite_compute_nexus.idle_power` | `16384` | `1..2,147,483,647` AE/t base idle draw for Transfinite Compute Nexus |
| `star_sea_calculation.output_bits_per_tick` | `128` | `1..1,000,000` bits of Star Signal Flow per operating local tick |
| `star_sea_calculation.energy_per_tick` | `1024.0` | `0.0..2,147,483,647.0` AE per operating local tick (`0` removes energy cost only, not structure/light/night/channel/storage requirements) |
| `star_sea_calculation.detached_signal_output_multiplier` | `8` | `1..1,000,000`; multiplies Star Sea output in the Detached Signal Realm without multiplying energy cost |

### Client Fields (`omnisequence-transfinite-client.toml`)

| TOML Path | Default | Values |
| --- | --- | --- |
| `visual.dynamic_effect_level` | `2` | `0` off, `1` reduced, `2` full (multiblock effects only; does not affect production) |

Individual multiblock controllers (Well, Sequence Array Colors tab, Omni Core, Singularity Hub) also provide an **Effects** button that saves a controller-level override shared with viewers; Shift-click (or Shift+Enter/Space) reverts to each viewer's client default.

### Resource Collection & Duplication Example

```toml
[singularity_hub.singularity_collection]
item_tags = ["#c:raw_ores", "#minecraft:logs"]
item_blacklist = ["minecraft:raw_iron", "minecraft:oak_log"]
tag_blacklist = []
mod_blacklist = []
regex_blacklist = []
batch_size = 1000
interval_ticks = 20

[singularity_hub.singularity_duplication]
item_blacklist = []
tag_blacklist = []
mod_blacklist = []
regex_blacklist = []
block_nbt_items = true
energy_priority = ["fe", "ae"]
fe_per_unit = 1000
ae_per_unit = 256
matter_per_black_hole = 20
interval_ticks = 20
```

- Configure collection and duplication blacklists separately. The collection blacklist takes precedence over `item_tags`. Regular expressions match any part of the registry ID (`namespace:path`), independent of client language. Invalid tag, mod, and regex entries are skipped with rate-limited warnings. Every remaining collection item must fit into ME storage for the cycle to run.
- Duplication fluid generation produces `holes × matter_per_black_hole` mB per cycle (default 64 holes = `1,280 mB` for `1,280,000 FE` or `327,680 AE`). FE is drawn from adjacent 6-side `IEnergyStorage`; AE is drawn from the ME grid. If the first priority source yields any non-zero extractable energy (even `< 1 mB` worth), fallback does not mix sources for that cycle.
- Item copying costs `1,000 mB` of stored Singularity Sequence Matter per copy at up to **1 item/tick**, independent of `interval_ticks`. Set `block_nbt_items = false` to allow copying samples with custom names, enchantments, or other component changes if they pass the duplication blacklist. A blocked sample remains retrievable and spends no matter. Fluid generation, pending deliveries, refunds, and resource collection continue.

### Chunk Loading & Wireless Links

- `multiblocks.force_load_chunks` controls chunk tickets for formed/building multiblocks (including Singularity Hub's static `[-48, 48]` and motion `[-50, 50]` footprints). When `false`, motion/docking still operates if all motion chunks are already loaded, pausing automatically if any chunk unloads. Resource collection does not depend on motion. Miniature White Holes always keep their own chunk loaded regardless of this setting.
- **Sequence Wireless Hub** (`64 AE/t`, 0 channels used, 32 dense channels exposed) adds `+512 AE/t` to each connected receiver node and never loads chunks. Receivers must have no wired ME cables. Rebind receivers after moving or replacing a hub.

### Pattern Handling

- **Well JEI Uploads:** Spend 1 blank pattern from the encoding terminal's local slot first, then ME storage. Targets loaded, formed, same-team assemblies (closest same-dimension first). Duplicate processing patterns across matching same-team assemblies are rejected without consuming a blank pattern.
- **Sequence Array Auto Upload:** Off by default on new arrays. Captures newly encoded crafting, smithing, and stonecutting patterns from native AE2 terminals on the same grid (hold **Shift** while clicking Encode to keep the pattern in the terminal). Processing patterns remain in the terminal; duplicates refund a blank pattern.
- **Sequence Array Migrate Patterns:** Runs synchronously on click. Reads public physical slots via `PatternContainer` (unwrapping segmented containers) and mounted cells via `IChestOrDrive` / `StorageCell`. Preserves duplicates and components; leaves processing patterns, read-only rows, storage-bus proxies, and overflow untouched.
- **Storage Bus Access:** `Capabilities.ItemHandler.BLOCK` is exposed on the **Sequence Array controller block only** (not shell casings) for active main-library slots, excluding the 9 auto-craft slots.

### Config Migration & Strict Schema Guard

On startup, `ConfigFileMigration` and `ConfigSchemaGuard` process both `config/` and `<gamedir>/defaultconfigs/`:

1. Copies legacy `molecularmanipulator-{server,client}.toml` to `omnisequence-transfinite-{server,client}.toml` if the new filename does not yet exist.
2. Removes 26 retired server keys (including `omni_unscaled_dispatch_attempts_per_tick`, `omni_batch_allow_substitution_patterns`, `max_crafting_order_amount`, `ae2_crafting`, `omni_max_fast_*`, `omni_computation.{optimizer,cache,execution}`, `omni_profile_exact_returns`, `omni_return_profile_sample_interval`, `sequence_array.matter_rewrite`, and `matter_*`) and 2 retired client keys (`tooltips`, `matter_sequence_tooltip_mode`).
3. Relocates legacy flat/moved keys (`sequence_array.singularity_*` → `singularity_hub.*`, `force_load_chunks` → `multiblocks.force_load_chunks`, flat `pattern_pages`/`idle_power`/`omni_*` → categorized tables, client `dynamic_effect_level` → `visual.dynamic_effect_level`).
4. Merges legacy `raw_ore_tags` + `log_tags` into `item_tags` only if `item_tags` is absent (an existing `item_tags`, including `[]`, takes precedence).
5. **Exact-schema guard:** If any unknown key, mismatched table type, or unparseable TOML remains after migration, the guard saves a rotating backup (`<name>-1.toml.bak` through `-5.toml.bak`) and regenerates the file with defaults. Always edit valid keys cleanly to avoid triggering a reset.

NeoForge fills missing blacklist keys with empty lists and defaults `block_nbt_items` to `true` when it loads the active configuration. Existing valid values are kept.
