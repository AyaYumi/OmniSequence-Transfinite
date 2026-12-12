# OmniSequence: Transfinite

[简体中文](README.zh-CN.md) · [Configuration](docs/README.md#configuration) · [API & Author Reference](docs/README.md) · [Build Dependencies](libs/README.md)

**OmniSequence: Transfinite** (`molecularmanipulator`) is a late-game **Applied Energistics 2** and **ExtendedAE** expansion for **Minecraft 1.21.1 (NeoForge, Java 21)**, version **21.3.1.2**. It introduces research-driven material fabrication, high-capacity sequence autocrafting, multi-order virtual crafting CPUs with capacity-based batch dispatch, the Nine-Ring Star Orrery network accelerator, cross-dimensional wireless ME links, foldable multiblocks, and quantum-linked resource collection and matter duplication.

Hover over any item or block in your inventory or JEI and press **G** (default AE2 GuideME key) to open the in-game guide, available in English and Simplified Chinese.

---

## Installation & Compatibility

Download the mod JAR from [CurseForge](https://www.curseforge.com/minecraft/mc-mods/omnisequence-transfinite) and place it in `mods/` alongside the required dependencies. Use matching mod builds on both client and server in multiplayer.

### Required Dependencies

| Mod | Version Requirement | Notes |
| --- | --- | --- |
| Minecraft | `1.21.1` | Requires **Java 21** |
| NeoForge | `21.1.220` or later | |
| Applied Energistics 2 | `19.2.17` or later | Compiled and verified against `19.2.18` |
| ExtendedAE | `1.21-2.2.32-neoforge` or later | Requires Glodium (`1.21-2.2-neoforge`) |
| LDLib2 | `2.2.18` or later | Required for modular controller UIs |
| AppliedEnhancements | `1.2.0` or later | Must include per-network `AelisPlannerControlApi` and 1.2.0 CPU/batch APIs |

### Recommended & Optional Compatibility

| Mod | Supported Target | Integration |
| --- | --- | --- |
| **JEI** | `19.x` (`19.27.0.340` / `19.56.0.441` / `19.70.0.469`) | Recipe/structure previews, Well pattern upload, and Star Research lock tooltips |
| **AdvancedAE** | `1.6.11` or later | Required for the default Quantum Materials → Omni-Computation → Event Horizon → Transfinite progression; Reaction Chamber & Quantum Crafter recipe locks strictly target `1.6.12-1.21.1` |
| **Neo ECO AE Extension** | `21.3.1` or later (requires **LDLib2 2.2.40+** on client & server) | Fast-path batch providers, external crafting CPU/big-order bridge, and Integrated Working Station well import |
| **Data Energistics** | Verified with `3.4.0` | Distinct persistent CPU identities for physical and virtual lanes, plus virtual-order completion |
| **ExtendedAE Plus** | Any version (Sequence Array upload); strictly `1.6.4.1` (Well upload) | Sequence Array matrix upload routing; automatic Fabrication Well upload & target selection (`1.6.4.1`) |
| **Thunderbolt Core / AE2LT** | Thunderbolt `2.0.3-beta` or later | Overloaded & Extended Overloaded Pattern Provider L7+ adaptive batch dispatch; 5 AE2LT machine well imports |
| **MEGA Cells** | Strictly `4.11.0` | Direct exact-batch admission for Decompression Service patterns |
| **MMCR** | Strictly `0.2.3` | Pattern reservation compatibility (`reserveSelectedPatternStart`) and bounded single-craft fallback |
| **Mekanism / Applied Mekanistics** | Runtime bridge | Verified multi-input item + fluid + chemical L7+ capacity proofs for standard AE2 Pattern Providers (including PRC and chemical factories) |
| **FTB Teams / FTB Quests** | FTB Teams `2101.1.0+`; FTB Quests verified with `v2101.1.38` | Team ownership for machines, research, wireless hubs, and holes; optional read-only Quest/Task Orrery upgrade conditions |
| **ExpandedAE** | **`2.1.1` (Incompatible)** | Conflicting AE2 Pattern Provider Mixin — prevented from loading together |

See [docs/README.md](docs/README.md) for the complete compatibility table and Java contracts.

---

## Core Progression & First Automated Well

![Connect the well, complete Tier I research, and install a Pattern Assembly](src/main/resources/assets/molecularmanipulator/ae2guide/assets/diagrams/first-steps-en_us.png)

1. **Prepare a powered ME network** with storage, cables, and a terminal. Well research draws ingredients exclusively from the connected ME network (not from your inventory or input ports). Automatic material ordering also requires patterns, ingredients, and an available crafting CPU.
2. **Craft and build a Matter Fabrication Well.** The controller uses standard AE2 materials and requires no Star Research. Reserve a **41 × 41 × 27** area, enable **Projection** in the controller, and click **Build** (draws blocks from inventory first, then ME storage at 64 blocks/tick).
3. **Connect ME power and a channel.** The controller uses **16 AE/t** idle and **1 channel** for the entire well. Install **Item/Fluid Input and Output Ports** in any of the **44 casing bays** for early manual processing.
4. **Complete Tier I: AE Foundation.** Deposit the listed ingredients into ME and start research (or click **Order** to craft missing items automatically). The first completion unlocks basic AE well recipes, the **Matter Fabrication Pattern Assembly**, and the **Sequence Auto Crafter**.
5. **Install a Pattern Assembly.** Replace a service-bay casing with a Pattern Assembly (**0 channels**, 36 pattern slots, 36 shared catalyst slots) to automate well recipes directly from ME terminals and JEI uploads.

### Research Tree

![Main research prerequisites, with both Tier III branches joining for Tier IV–VI](src/main/resources/assets/molecularmanipulator/ae2guide/assets/diagrams/research-route-en_us.png)

| Tier | Research Branch | Prerequisites | Key Unlocks |
| --- | --- | --- | --- |
| **I** | AE Foundation | None | Basic AE processing, Pattern Assembly, Sequence Auto Crafter |
| **Special** | Exotic Matter Studies | AE Foundation | Ghost Matter, Gravity Crystal (optional) |
| **II** | Star Marrow Materials | AE Foundation | 5 Star Marrow materials, Quantum & Terminal Star Position Anchors |
| **II** | Signal-Induced Crystallization | Star Marrow Materials | Star Signal + Water crystal proliferation using Flawless parent rock catalyst (optional) |
| **II** | Extended Materials | AE Foundation | 14 curated ExtendedAE material recipes |
| **II** | Quantum Materials | Extended Materials | 13 curated AdvancedAE material recipes *(requires AdvancedAE)* |
| **III** | Sequence Engineering | Extended + Star Marrow | Sequence Array, Molecular Sequence Rewrite Array, Assembler Matrix Rewrite Core, Infinite Storage & Parallel Matrices |
| **III** | Computation Architecture | Quantum + Star Marrow | Omni-Computation Core structure, Omniscient Computation Matrix *(requires AdvancedAE)* |
| **IV** | Event Horizon Materials | Sequence + Computation | Miniature Black/White Holes, Singularity Hub structure blocks |
| **V** | Stellar Cores | Event Horizon | Miniature Supernova, Event Horizon Singularity Hub controller, White Hole Resource Core |
| **VI** | Transfinite Integration | Stellar Cores | Transfinite Compute Nexus *(requires AdvancedAE)* |
| **IV+ Side** | Machine Imports | **Sequence ≥ 3 & Computation ≥ 3** | Imports supported recipes from external machines (ExtendedAE, AdvancedAE, Neo ECO, AE2LT, AE2CS, or custom datapacks) |

Every built-in branch has **9 rounds**: round 1 unlocks its recipes at base speed, rounds 2–8 each double processing speed, and round 9 fixes processing time at **1 tick**. The same-network **Star Computation Engine** sets the well's batch limit using the same values as Sequence Array parallelism. **Shift-Order** prepares all remaining rounds at once and completes them in a single timed run; preparation can be canceled, but started ordered runs cannot be stopped or paused.

### Star Marrow Crystal Cultivation

Craft **Primordial Crystal Cores** and travel via the **End Warp Ruin** (`X 0, Z 224` on the main End island) to the **Twin Singularity Observation Ring** (`Y 189`). Power its console with **16 AE/t or FE** (0 channels) to convert 1–64 cores into **Star Marrow Seeds** in 160 ticks. Use seeds on ExtendedAE's budding Entroized Fluix blocks to convert and repair them up to **Flawed Star Marrow Parent Rock**. Each growth tick has a **1/12** chance to degrade non-Flawless parent rock until it becomes a **Star Marrow Crystal Block**. To obtain non-degrading **Flawless Star Marrow Parent Rock**, mine a Flawed rock yourself while inside a **Simulation Lantern** session. See the [Star Marrow Crystals guide](src/main/resources/assets/molecularmanipulator/ae2guide/items-blocks-machines/star_marrow_crystals.md).

---

## Device Overview

| Goal | Device | Highlights |
| --- | --- | --- |
| Research & process materials | **Matter Fabrication Well** + **Pattern Assembly** | 41 × 41 × 27 multiblock; 1 channel; 44 bay positions; supports items, fluids, generic `AEKey` resources, and shared catalysts |
| Store huge pattern libraries & autocraft | **Sequence Array** | 61 × 61 × 29 multiblock; 7,200 slots by default (up to 10,800 across 14 Quantum Crystals); 9 built-in auto-stocking slots; optional Auto Upload & one-click Migrate Patterns |
| Single-block batch crafting/smithing/stonecutting | **Molecular Sequence Rewrite Array** | 360 pattern slots (10 pages); 8 AE/t; requires Well research + L3 **Single-Block Integration** |
| Upgrade ExtendedAE Assembler Matrix | **Assembler Matrix Sequence Rewrite Core** | Installs in an Assembler Matrix crafter position; 16 AE/t; replaces matrix crafting execution with Omni batch & tool-wear rewriting |
| Keep stock targets with ingredient reserves | **Sequence Auto Crafter** | 9 slots; 128 AE/t; outputs to ME or adjacent containers without needing a crafting CPU |
| Multi-order high-throughput crafting CPU | **Omni-Computation Core** | 65 × 65 × 35 multiblock; 8,192 AE/t; spawns virtual CPU lanes at any tier; activates per-network AELIS planning; L7+ capacity-based batch dispatch |
| Single-block Omni crafting CPU | **Transfinite Compute Nexus** | 16,384 AE/t default; 1 channel; full Omni CPU capabilities in one block; requires Well research + L3 **Single-Block Integration** (no wireless hub / no chunk loading) |
| Accelerate devices on the same ME network | **Star Computation Engine (Nine-Ring Star Orrery)** | 27-block core + 928-block foundation + up to 9 anchor rings (L0–L9); 16 AE/t; 1 channel; optional Star Signal overclocking |
| Produce & store Star Signal Flow | **Star Sea Calculation Mainframe** + **Star Signal Storage Cell** | 5 × 5 × 9 structure; night or Detached Signal Realm (8× output); 128 bit for 1,024 AE per local tick; 256 MiB signal cell |
| Bulk resource generation & item copying | **Event Horizon Singularity Hub** / **Compact Singularity Hub** | 97 × 97 × 129 multiblock (Compact is creative/command-only); 4 AE/t; collects tagged resources and duplicates samples with Sequence Matter |
| Wireless ME links across dimensions | **Sequence Wireless Hub** | 64 AE/t hub idle + 512 AE/t per connected receiver; 32 dense channels; unlimited range & cross-dimensional; no research required |
| Portable multiblock deployment & remote UI | **Spatial Folding Assembler**, **Star Chart Calibrator**, **Building Access Terminal** | Order 7 complete building packages via ME, reclaim working multiblocks with full inventory/settings, or remotely open up to 64 same-dimension machines |
| Entity/item transport & exotic physics | **Miniature Black/White Holes**, **Gravity Crystal**, **Ghost Matter**, **Simulation Lantern** | Nearest same-team hole teleportation (White Holes self-chunkload); 5 × 5 × 5 gravity surfaces/lifts; water-suppressed hazardous catalyst; personal simulation & Detached Signal Realm entry |

### Notable Automation Details

- **Per-network AELIS activation:** When at least one formed, active **Omni-Computation Core** or **Transfinite Compute Nexus** is online on an ME network, new crafting requests on that network automatically use AELIS. When the last one goes offline, new requests revert to vanilla AE2.
- **L7+ Standard AE2 Pattern Provider batching:** At Star Orrery **L7+**, Omni CPUs can push multiple complete crafts at once through standard AE2 and ExtendedAE Pattern Providers (with blocking and crafting lock disabled, no remainders, and non-overlapping inputs/outputs). Single-ingredient patterns probe target insertion directly; multi-ingredient patterns also batch into verified storage layouts (vanilla Chests/Double Chests/Barrels/Hoppers/Dispensers/Droppers, `ItemStackHandler`, `FluidTank`, configured ME Interfaces, non-void Basic Cells in ME Chests, and verified Mekanism machines/factories/PRC). Breaking a provider with pending deliveries packs large or non-item remainders into a **Recovered Pattern Input** parcel.
- **Sequence Array pattern tools:** **Auto upload** (off by default) routes newly encoded crafting, smithing, and stonecutting patterns from same-network AE2 encoding terminals into the main library; hold **Shift** while clicking Encode to keep a pattern in the terminal. **Migrate patterns** synchronously moves existing physical patterns from public `PatternContainer` slots and mounted storage cells on click without moving processing patterns.

---

## Sequence Wireless Hub

Craft a **Sequence Wireless Hub** from 1 AE2 Quantum Link Chamber surrounded by 8 Quantum Rings (no research required). Connect it to your main ME network with a cable.

1. Disconnect external ME cables from the target machine and empty any Quantum Entangled Singularity from its quantum slot.
2. Open the machine's **Remote Connection** sidebar, pick a loaded same-team hub, and click **Connect Selected Hub** (or sneak-right-click the hub with an AE2 **Memory Card**, right-click the receiver to bind, and sneak-right-click to unbind).

Supported receivers: **Matter Fabrication Well** (ports and Pattern Assemblies manage the controller's binding), **Sequence Array**, **Molecular Sequence Rewrite Array**, **Sequence Auto Crafter**, **Star Computation Engine**, multiblock **Omni-Computation Core**, and both **Singularity Hub** variants. The **Transfinite Compute Nexus** and **Star Sea Calculation Mainframe** require wired ME connections.

- **Power & channels:** Hub consumes **64 AE/t** and 0 channels (exposing 32 dense channels by default). Each connected receiver adds **+512 AE/t** to its own node idle power and still uses its normal channels.
- **Chunk loading & ownership:** Wireless links do **not** load chunks; keep both ends loaded. Ownership binds to the placer's FTB Team (or player UUID without FTB Teams). Moving or replacing a hub requires rebinding receivers.

---

## Nine-Ring Star Orrery & Star Signal Flow

Even at **L0**, a Star Computation Engine requires the full **27-block central core** (1 core, 22 casings, 4 horizontal observation ports) and **928-block foundation** (520 Engraved Plinths + 408 Gilded Plinths, core positioned **37 blocks** above the lowest plinth layer). Use JEI's **Star Orrery Structure** preview or order a complete **Star Orrery L1 / L2 / L3** package (**979 / 1,011 / 1,051 blocks** total).

- **Ring expansion:** Open the **Upgrade** tab to assemble rings from your inventory and connected ME network. Rings L1–L3 use **24 / 32 / 40 Reference Anchors** (cumulative 24 / 56 / 96); L4–L6 use **48 / 56 / 64 Quantum Anchors** (cumulative 48 / 104 / 168); L7–L9 use **72 / 80 / 88 Terminal Anchors** (cumulative 72 / 152 / 240). L4–L9 must be upgraded one level at a time; defaults add no extra energy, quest, or research cost. Missing inner-ring anchors lower the effective tier. Stacking multiple engines on one network does not multiply bonuses.
- **Single-Block Integration (L3):** At **actual L3**, open **Recipe Tree**, select **Single-Block Integration**, and click **Unlock** (**0 bit**, no prerequisites, permanent team unlock). By default, this is the only Star Research node and only restricts crafting **Molecular Sequence Rewrite Array** and **Transfinite Compute Nexus** (in addition to their own Well research). Multiblock controllers have no default Star Research lock. See [docs/star-research-and-permissions.md](docs/star-research-and-permissions.md).
- **Star Sea Calculation Mainframe:** Place on a flat **5 × 5** foundation with **9 clear blocks** above and connect ME to the **bottom front-center white socket** (1 channel, 0 idle AE/t) with a **Star Signal Storage Cell** (256 MiB) in the network. Runs at night (`13000–22999` ticks) in normal skylit non-fixed-time dimensions, or anytime in the **Detached Signal Realm** (**8× output** at the same per-tick cost, with dimension time alternating between 0.5× and 2× every 5–15 seconds). All 25 blocks directly above the roof must have light **≤ 7**. Defaults: **128 bit** for **1,024 AE** per operating local tick.

---

## Folding, Deploying & Relocating Multiblocks

| <img src="src/main/resources/assets/molecularmanipulator/textures/item/folded_building_package.png" width="48" height="48" alt="Folded Building Package" /> | <img src="src/main/resources/assets/molecularmanipulator/textures/item/star_chart_calibrator.png" width="48" height="48" alt="Star Chart Calibrator" /> | <img src="src/main/resources/assets/molecularmanipulator/textures/item/building_access_terminal.png" width="48" height="48" alt="Building Access Terminal" /> |
| --- | --- | --- |
| **Folded Building Package:** carry an entire multiblock | **Star Chart Calibrator:** preview, align, and unfold | **Building Access Terminal:** remotely open up to 64 machines |

1. **Order fresh packages:** Connect a **Spatial Folding Assembler** (2 AE/t) to ME to expose 7 craftable complete building packages (**Matter Fabrication Well**, **Sequence Array**, **Omni-Computation Core**, **Event Horizon Singularity Hub**, and **Star Orrery L1 / L2 / L3**). Orders consume the controller and all standard blocks.
2. **Unfold with the Calibrator:** Keep the package in your inventory, right-click the site with a **Star Chart Calibrator**, adjust base Y and facing, clear any red conflicts (including the Singularity Hub's 566-block central light well; total size **97 × 97 × 129**, controller at **base Y + 65**), and confirm. Pressing **Esc** only hides the panel; click **Cancel Point** to move the site or **Interrupt and Reclaim Building** to cancel an active deployment.
3. **Relocate working multiblocks:** Finish construction/upgrades, settle all active ME crafting CPU jobs on the grid, stop Singularity Hub collection, and use the controller's **Reclaim Package** control (supported for Well, Sequence Array, multiblock Omni Core, Event Horizon Singularity Hub, and formed Star Orrery L0–L9). Singularity Hubs automatically dock moving parts before sealing.
4. **World backup notice:** Archived multiblock data is stored in `<world>/data/molecularmanipulator/buildings/`; the package item only holds an archive reference. Back up the entire world folder rather than copying package items between saves.
5. **Building Access Terminal:** Sneak-right-click up to **64** supported machines to bind them and open their menus remotely within the **same dimension** (target chunks must already be loaded).

During construction, the projection clears as blocks are placed. Set `visual.dynamic_effect_level` in the client config to `1` for fewer effects or `0` to turn off the construction animation. This does not change how fast the structure is built.

---

## Resource Collection, Matter Duplication & Troubleshooting

- **Singularity Collection:** Collects **1,000** of every configured tagged item simultaneously every **20 ticks** (default `#c:raw_ores`, `#c:raw_materials`, `#minecraft:raw_ores`, `#minecraft:logs`, `#c:logs`). The multiblock hub has a 40-tick startup phase before its first 20-tick cycle (60 ticks total); the Compact Hub starts on the first 20-tick cycle. Every listed item must fit into ME storage for a cycle to execute.
- **Matter Duplication:** Holds up to **64 Miniature Black Holes** (20 mB Sequence Matter per hole per 20 ticks; **1,000 FE/mB** or **256 AE/mB**, default priority `["fe", "ae"]`, strict non-mixing per cycle). Copying consumes **1,000 mB** per item at up to **1 item/tick**, retaining the sample and all components. Requires both ME **fluid** and **item** storage.
- **Black & White Holes:** Bind to the placer's FTB Team (or player UUID) when placed. Miniature Black Holes pull non-player entities within a 24 × 24 × 24 box (radius 12) and teleport them to the nearest loaded same-team, same-dimension Miniature White Hole. White Holes always force-load their own chunk regardless of `multiblocks.force_load_chunks`.

| Symptom | What to Check |
| --- | --- |
| Multiblock will not form | Structure projection, missing/wrong blocks, obstructions (e.g., light well), and loaded chunks |
| Well research will not start | Ingredients in the well's **ME network** (not backpack/ports), prerequisite completion counts, power, and pending refunds |
| Recipe reports research locked | Well research branch; for Rewrite Array and Transfinite Compute Nexus, also manually unlock L3 **Single-Block Integration** |
| Production stops | ME power, available channels, ingredients, shared catalysts, and item/fluid output space |
| Large multiblock effects drop FPS | Use the controller **Effects** button (`0` off, `1` reduced, `2` full; Shift-click restores client default) |

---

## Configuration & Author Documentation

Gameplay settings live in `config/omnisequence-transfinite-server.toml` (an instance-wide NeoForge **COMMON** config, not `serverconfig/`), and rendering settings live in `config/omnisequence-transfinite-client.toml`. Edit while the game or server is stopped and restart to apply.

See [docs/README.md](docs/README.md) for:
- All 24 server fields, client fields, and automatic config migration/schema-guard rules
- Matter Fabrication Well recipe, research, and machine-import APIs (Datapack, KubeJS, Java)
- Star Research nodes, recipe permission locks, and Star Orrery L4–L9 upgrade rules
- Batch Provider SPI v1 and BigInteger Exact-Count Provider APIs

### Building from Source

Requires **Java 21** and local compile-only JARs under `libs/` (see [libs/README.md](libs/README.md)):

```sh
./gradlew build apiJavadoc
```

On Windows, run `gradlew.bat build apiJavadoc`. Output JAR: `build/libs/omnisequence-transfinite-21.3.1.2.jar`. Generated public Javadoc: `build/docs/api/`.

[MIT License](LICENSE) · [Third-Party Notices](THIRD_PARTY_NOTICES.md)
