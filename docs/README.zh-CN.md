# 作者参考与配置说明

**万象构序：超限（OmniSequence: Transfinite）`26.1.0.0`** · Minecraft **`26.1.2` / NeoForge** · Java **25** · 模组 ID：`molecularmanipulator`。

[English](README.md) · [中文 README](../README.zh-CN.md) · [本地编译依赖](../libs/README.md)

本页面向整合包作者、服主和模组开发者，汇总全部数据包／KubeJS 配方文档、可选联动版本门控、Java 公共契约以及服务端／客户端 TOML 配置字段。玩家日常游玩请直接查阅[中文 README](../README.zh-CN.md)或在游戏中按 **G** 打开指南。

---

## 文档索引

| 主题 | 中文 | English |
| --- | --- | --- |
| 物质构筑井配方、研究与整机导入 | [matter-research-api.zh-CN.md](matter-research-api.zh-CN.md) | [matter-research-api.md](matter-research-api.md) |
| 星算研究节点（`star_research`）与配方权限锁（`recipe_lock`） | [star-research-and-permissions.zh-CN.md](star-research-and-permissions.zh-CN.md) | [star-research-and-permissions.md](star-research-and-permissions.md) |
| 九环星算天体仪升级规则（`star_orrery_upgrade`） | [star-orrery-upgrades.zh-CN.md](star-orrery-upgrades.zh-CN.md) | [star-orrery-upgrades.md](star-orrery-upgrades.md) |
| 万物演算供应器 API（批量 SPI v1 与 BigInteger 大数接口） | [omni-provider-api.zh-CN.md](omni-provider-api.zh-CN.md) | [omni-provider-api.md](omni-provider-api.md) |

### 三套独立进度系统

1. **井内研究（`matter_research`）：** 每座物质构筑井独立保存进度，解锁井内工艺并缩短加工耗时（默认 9 轮）。同网星算引擎决定单批并行上限。
2. **团队星算研究（`star_research` + `recipe_lock`）：** 存储在主世界 SavedData 中的团队永久制作许可。唯一内置默认节点为**单方块集成**（`molecularmanipulator:material`，实际 L3、0 bit、无前置、需手动解锁），唯一随附默认锁（`molecularmanipulator:recipe_locks/material`）仅限制 `molecularmanipulator:molecular_manipulator` 与 `molecularmanipulator:transfinite_compute_nexus`，多方块控制器无默认星算锁。
3. **天体仪单核认证（`star_orrery_upgrade`）：** 按每颗星算引擎核心独立保存，有效等级始终为 `min(连续完整实物环数, 认证上限)`（L1–L3 自动生效，L4–L9 可配置）。

整机导入研究另强制要求**构序工程 ≥ 3 且演算架构 ≥ 3**（且 `stage >= 4`），不受自定义数据包降低。

---

## 版本要求、Java 契约与可选联动矩阵

- **必需运行环境：** NeoForge `26.1.2.130+`、Minecraft `26.1.2`、Java `25`、AE2 `[26.1.15-beta,26.2)`、ExtendedAE `26.1-1.1.3-neoforge+`（Glodium `26.1-1.2-neoforge`），以及包含 `AelisPlannerControlApi.registerGridProvider`、`AelisBatchExecutionContext`、`AelisExactCraftingPlanApi`、`AelisCpuExecutionOwner`、`AelisCpuExecutionApi`、`AelisCycleRuntimeAccess`、`AelisCalculationAdmission` 与 `AelisSmartDoublingApi` 的 **AppliedEnhancements `1.2.3-mc26.1.2+`**。另见 [AppliedEnhancements API 集成指南](https://github.com/AyaYumi/AppliedEnhancements/blob/26.1.2/docs/API_INTEGRATION.md)。
- **已知互斥：** ExpandedAE `2.1.1`（存在冲突的 AE2 样板供应器 Mixin）。
- **开发规范：** 以 `compileOnly` 引用本模组与可选模组 JAR，切勿打包第三方类；在确认目标模组加载后再加载可选兼容类；始终针对 AE2 原始 `ICraftingProvider` 注册适配器，不要在 `CraftingService.getProviders()` 中用代理对象替换它。
- **线程安全：** 所有研究变更（`MatterResearchApi`）与实时控制器／研究查询均须在属主服务端线程执行；跨线程仅读取不可变快照。内部 `blockentity`、`mixin` 与渲染包不承诺二进制兼容。
- **公共 Javadoc：** 执行 `./gradlew apiJavadoc` 生成至 `build/docs/api/`；本地编译依赖准备见 [libs/README.md](../libs/README.md)。

### 可选模组适配矩阵

下表描述代码中的联动入口。标注为「旧版钩子」或「未验证」的条目尚未在 Minecraft 26.1.2 上验证，不代表已支持对应组合。仅安装 ECO 时需要 LDLib2。

| 模组（`modId`） | 版本门控 / 适配状态 | 源码内联动行为 |
| --- | --- | --- |
| **Neo ECO AE Extension**（`neoecoae`） | 可选 `[26.3.3,)`；两端均需 **LDLib2 `26.1.2.53+`** | 注册 `ECOFastPathDispatchProvider`、记账后产物排空与 `ECOExternalCrafting`、大单父任务桥接、终端库存快照，以及综合工作站构筑井导入。 |
| **Thunderbolt Core**（`thunderbolt`） | `ThunderboltOmniCpuDispatchMixin` 严格要求 **`>= 2.1.0-alpha+26.1.2`** | L7+ `IBatchCraftingProvider` 派发桥接；构筑井样板总成亦实现 `IBatchCraftingProvider`。 |
| **AE2 Lightning Tech**（`ae2lt`） | 未验证（运行时反射） | L7+ 过载／扩展过载样板供应器自适应倍增；5 种机器构筑井导入与 `ae2lt:lightning` 键支持。 |
| **ExtendedAE Plus**（`extendedae_plus`） | 未验证；构筑井上传为仅匹配 **`1.6.4.1`** 的旧版钩子 | 路由编码终端的矩阵上传至构序阵列；`1.6.4.1` 启用构筑井自动选择供应器与上传（支持重命名总成）。 |
| **AdvancedAE**（`advanced_ae`） | 可选 `[26.1.7,26.2)`；配方锁 Mixin **严格 `26.1.7`** | 启用万物演算／超限物品与研究线；`26.1.7` 为反应室与量子合成器施加 `recipe_lock`；导入反应室配方至构筑井。 |
| **MMCR**（`mmcr`） | 旧版钩子 `MmcrPatternReservationMixin`，仅 **`0.2.3`** | 清理 `MachineControllerBlockEntity` 恢复后失效的 `cachedPatternRecipe` 缓存；ME 样板接口走有界单份回退。 |
| **MEGA Cells**（`megacells`） | 未验证，`MegaCellsDecompression` 仅匹配 **`4.11.0`** | 为 `DecompressionService` / `DecompressionPattern` 提供直接精确批量准入。 |
| **Data Energistics**（`data_energistics`） | 未验证，`3.4.0` 为旧平台验证版本 | 为每个实体／虚拟万物演算工位提供独立持久身份，并支持虚拟订单结算。 |
| **UselessMod**（`useless_mod`） | 未验证（运行时桥接） | 注册大数适配器（`omnisequence:useless_multiblock_alloy_furnace_api`）与记账后直接回货（`omnisequence:useless_native_direct_return`），受 `omni_direct_native_output_return` 控制。 |
| **Mekanism / Applied Mekanistics / Mekanism Extras** | 未验证（反射 `MethodHandle`） | L7+ 普通 AE2 样板供应器多键合批验证，覆盖冶金灌注机、化学压射室、锇压缩机、提纯仓、加压反应室（PRC）及物品＋化学品工厂。 |
| **FTB Teams**（`ftbteams`） | 可选 `[26.1.2.1,)`，API 基准 `26.1.2.5` | 为构筑井、星算天体仪、构序无线枢纽、黑白洞与 `RecipeMachineOwnership` 提供队伍 UUID 归属。 |
| **FTB Quests**（`ftbquests`） | 已核对 `26.1.2.1`、`26.1.2.10` 的 API | 为天体仪升级 `ftb_quests` 叶子提供只读 Quest/Task 完成状态查询。 |
| **JEI**（`jei`），AE2 已内置联动 | 客户端 `[29.54.0.123,30)` | 配方与结构分类、星讯流原料类型、构筑井一键上传按钮、配方锁提示。 |
| **Antarchy**（`antarchy`） | 未验证（反射） | 当 Antarchy 正在强制／反转／过渡玩家重力时，引力水晶自动让出控制权。 |
| **AE2 Labeled Patterns / AE2 Utility / AE2CS / Lithium** | 未验证（按模组加载启用） | 解包分段样板容器（`ae2labeledpatterns`）；NBT 撕裂样板与 JEI 数量修复（`ae2utility`）；3 种机器构筑井导入（`ae2cs`）；运动天枢碰撞箱注入（`lithium`）。 |

---

## 配置参考

- **服务端／玩法配置：** `config/omnisequence-transfinite-server.toml`——注册为 NeoForge **`Type.COMMON`**（实例级文件，**不在** `<世界>/serverconfig/` 内）。联机时请修改服务端副本。
- **客户端渲染配置：** `config/omnisequence-transfinite-client.toml`——注册为 NeoForge **`Type.CLIENT`**。

首次启动生成默认文件后，先停服或退出游戏，再编辑已有配置节（切勿重复添加 `[节名]`），保存并重启生效。`/reload` 仅重载数据包与 KubeJS 配方，不重载 TOML。共享 AELIS 规划配置位于 AppliedEnhancements 自身配置文件中。

### 服务端／通用字段（`omnisequence-transfinite-server.toml`）

| TOML 路径 | 默认值 | 取值范围与行为 |
| --- | --- | --- |
| `sequence_array.pattern_pages` | `200` | `1..300`；每页 36 个样板槽（默认 `7,200` 槽，上限 `10,800` 槽） |
| `sequence_array.build_blocks_per_tick` | `32` | `1..256`；构序阵列每 tick 拆除的方块上限 |
| `sequence_array.idle_power` | `128` | `1..4096` AE/t；构序阵列控制器基础待机功耗 |
| `multiblocks.force_load_chunks` | `true` | 为成型或施工中的多方块范围维持模组区块加载票据（微型白洞始终强加载自身区块） |
| `singularity_hub.singularity_collection.item_tags` | `["#c:raw_ores", "#c:raw_materials", "#minecraft:raw_ores", "#minecraft:logs", "#c:logs"]` | 物品标签列表（`#` 可选）；合并去重；留空 `[]` 禁用资源采集 |
| `singularity_hub.singularity_collection.item_blacklist` | `[]` | 精确 `namespace:item` 黑名单，优先于 `item_tags` |
| `singularity_hub.singularity_collection.tag_blacklist` | `[]` | 排除命中所列物品标签的物品（`#` 可选） |
| `singularity_hub.singularity_collection.mod_blacklist` | `[]` | 按模组命名空间排除物品 |
| `singularity_hub.singularity_collection.regex_blacklist` | `[]` | 排除注册 ID 任一部分匹配 Java 正则的物品 |
| `singularity_hub.singularity_collection.batch_size` | `1000` | `1..1,000,000`；每周期每种合格物品的产出数量 |
| `singularity_hub.singularity_collection.interval_ticks` | `20` | `1..1200`；两次采集间隔 tick 数（运行期修改重置计时） |
| `singularity_hub.singularity_duplication.item_blacklist` | `[]` | 精确 `namespace:item` 复制黑名单，在两种奇点天枢上屏蔽该物品全部组件变体 |
| `singularity_hub.singularity_duplication.tag_blacklist` | `[]` | 禁止复制命中所列物品标签的物品（`#` 可选） |
| `singularity_hub.singularity_duplication.mod_blacklist` | `[]` | 按模组命名空间禁止复制物品 |
| `singularity_hub.singularity_duplication.regex_blacklist` | `[]` | 禁止复制注册 ID 任一部分匹配 Java 正则的物品 |
| `singularity_hub.singularity_duplication.block_nbt_items` | `true` | 禁止复制新增、修改或移除了数据组件的样品 |
| `singularity_hub.singularity_duplication.energy_priority` | `["fe", "ae"]` | 非空能源顺序列表（`"fe"` / `"ae"`）；单周期仅用首个可用来源，严格不混用 |
| `singularity_hub.singularity_duplication.fe_per_unit` | `1000` | `1..2,147,483,647` FE / mB 奇点序质 |
| `singularity_hub.singularity_duplication.ae_per_unit` | `256` | `1..2,147,483,647` AE / mB 奇点序质 |
| `singularity_hub.singularity_duplication.matter_per_black_hole` | `20` | `1..1,000,000` mB；单个微型黑洞每周期奇点序质产量 |
| `singularity_hub.singularity_duplication.interval_ticks` | `20` | `1..1200`；产液间隔 tick 数；卸载或错过的周期不补发 |
| `omni_computation.dispatch.omni_batch_dispatch_enabled` | `true` | 启用 L7+ 按容量合批派发；设为 `false` 回退至有界单份派发 |
| `omni_computation.dispatch.omni_compat_dispatch_max_calls_per_tick` | `16` | `1..16`；全服 L7+ 控制器每 tick 共享的单份回退推送次数上限 |
| `omni_computation.dispatch.omni_compat_dispatch_max_time_us` | `2000` | `250..2000` 微秒；全服 L7+ 派发共享软时间窗，平均 MSPT 接近 `45` 时自动收缩 |
| `omni_computation.dispatch.omni_dispatch_max_work_units` | `64` | `8..64`；每台 L7+ 控制器每 tick 派发工作单元上限（每工位事务预算 12 单元） |
| `omni_computation.dispatch.omni_coalesce_return_notifications` | `true` | 精确任务产物回收期间按 `AEKey` 合并 `postChange` 通知 |
| `omni_computation.dispatch.omni_direct_native_output_return` | `true` | 启用 UselessMod 中间产物直接返回同网绑定 CPU |
| `transfinite_compute_nexus.idle_power` | `16384` | `1..2,147,483,647` AE/t；超限算枢基础待机功耗 |
| `star_sea_calculation.output_bits_per_tick` | `128` | `1..1,000,000` bit；星海解算主楼每有效本地刻基础星讯产量 |
| `star_sea_calculation.energy_per_tick` | `1024.0` | `0.0..2,147,483,647.0` AE；每有效本地刻耗电（设为 `0` 仅免除产星讯耗电，仍须满足建筑／光照／夜间／频道与存储条件） |
| `star_sea_calculation.detached_signal_output_multiplier` | `8` | `1..1,000,000`；离讯之境星讯产出倍率，不放大单刻耗电 |

### 客户端字段（`omnisequence-transfinite-client.toml`）

| TOML 路径 | 默认值 | 取值说明 |
| --- | --- | --- |
| `visual.dynamic_effect_level` | `2` | `0` 关闭、`1` 精简、`2` 完整（仅控制大型多方块视觉特效，不影响产量） |

构筑井、构序阵列（颜色页）、万物演算核心与视界奇点天枢界面均提供独立的**特效**按钮并向所有观看者同步；Shift 点击（或 Shift+Enter／空格）恢复沿用各客户端默认。

### 资源采集与复制示例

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

- 采集和复制的黑名单分别配置，采集黑名单优先于 `item_tags`。正则按注册 ID（`namespace:path`）做子串匹配，与客户端语言无关。格式无效的标签、模组 ID 和正则会被跳过，并限频告警。每轮采集要求所有剩余资源都能存入 ME。
- 产液量为 `黑洞数 × matter_per_black_hole` mB／周期（默认 64 黑洞 = `1,280 mB`，消耗 `1,280,000 FE` 或 `327,680 AE`）。FE 从主控六面相邻 `IEnergyStorage` 抽取，AE 从相连 ME 抽取；若高优先级来源可抽出任意非零电量（哪怕不足 1 mB 所需），本轮不切换备选来源。
- 复制每件消耗 `1,000 mB` 已存奇点序质，速率上限 **1 件/tick**（独立于 `interval_ticks`）。设为 `block_nbt_items = false` 后，带有自定义名称、附魔等组件变更的样品也可在通过复制黑名单后复制。被拦截的样品可取回，不扣序质。产液、待交付产物、退款和资源采集照常运行。

### 区块加载、无线连接与样板处理

- `multiblocks.force_load_chunks` 控制成型／施工多方块（含视界奇点天枢静态 `[-48, 48]` 与运动 `[-50, 50]` 范围）的区块票据。关闭后只要运动区域由其他手段保持加载仍可正常运动与归位，缺区块自动暂停；资源采集不依赖运动。微型白洞不受此项影响，始终强加载自身区块。
- **构序无线枢纽**（`64 AE/t`、占 0 频道、默认提供 32 致密频道）在每条连接的接收端增加 `+512 AE/t`，不加载区块；接收端须无外接电缆，移动或替换枢纽后须重新绑定。
- **构筑井 JEI 上传：** 优先消耗编码终端本地槽空白样板，次从 ME 取用，投递至同维度最近已加载成型同队总成；重复处理样板不扣空白样板。
- **构序阵列自动上传与一键迁移：** 自动上传默认关闭，编码时按住 **Shift** 可临时跳过上传；一键迁移在点击时同步扫描公开 `PatternContainer` 与在线存储盘，仅迁移合成／锻造／切石样板并保留组件与重复项。存储总线物品接口仅暴露于**构序阵列控制器方块本身**（不含外壳）。

### 配置迁移与严格结构校验

启动时 `ConfigFileMigration` 与 `ConfigSchemaGuard` 同时处理 `config/` 与 `<游戏目录>/defaultconfigs/`：
1. 若新文件不存在，自动从旧文件名 `molecularmanipulator-{server,client}.toml` 复制迁移。
2. 移除 26 个已退役服务端键（含 `omni_unscaled_dispatch_attempts_per_tick`、`omni_batch_allow_substitution_patterns`、`max_crafting_order_amount`、`ae2_crafting`、`omni_max_fast_*`、`omni_computation.{optimizer,cache,execution}`、`omni_profile_exact_returns`、`omni_return_profile_sample_interval`、`sequence_array.matter_rewrite`、`matter_*`）与 2 个客户端键（`tooltips`、`matter_sequence_tooltip_mode`）。
3. 迁移旧路径与扁平键至新分组表，并在缺失 `item_tags` 时合并旧 `raw_ore_tags` 与 `log_tags`（已存在的 `item_tags`，含空列表 `[]`，优先保留）。
4. **严格架构校验：** 迁移后若仍残留未知键、节类型不匹配或无法解析的 TOML，会轮换备份（`<文件名>-1.toml.bak` 至 `-5.toml.bak`）并重置整份文件为默认值。

NeoForge 加载当前配置时会补齐缺失的黑名单键（默认 `[]`）和 `block_nbt_items`（默认 `true`），保留已有的有效值。
