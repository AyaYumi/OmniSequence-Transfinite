# 物质构筑井：配方、研究与整机导入 API

整合包作者与模组开发者可通过标准数据包、KubeJS `ServerEvents.recipes` 或 Java API 为**物质构筑井**添加加工配方、多轮研究树以及整机配方导入。搭建与日常操作见[中文 README](../README.zh-CN.md)或在控制器按 **G**。

当前对应 **OmniSequence: Transfinite `26.1.0.0`**，**Minecraft `26.1.2` / NeoForge / Java 25**，AE2 **`26.1.15-beta`**，AppliedEnhancements **`1.2.3-mc26.1.2`**。模组 ID：`molecularmanipulator`。
[English](matter-research-api.md) · [API 索引](README.zh-CN.md) · [万物演算供应器 API](omni-provider-api.zh-CN.md)

| 配方类型 | 作用 |
| --- | --- |
| `molecularmanipulator:matter_fabrication` | 物质构筑井执行的加工配方 |
| `molecularmanipulator:matter_research` | 解锁配方并缩短加工耗时的单井研究分支 |
| `molecularmanipulator:matter_machine_import` | 声明整台外部机器的配方导入、字段映射与研究生成 |

三者均位于 `data/<namespace>/recipe/`（26.1.2 单数目录）。研究进度**按每座构筑井控制器独立保存**，不属于玩家也不属于全网。

Minecraft 26.1.2 的数据包格式为 `101.1`。下文 KubeJS 示例用于说明 JSON 声明结构，脚本联动尚未在此平台验证。

---

## 1. 快速上手（KubeJS）

保存至 `kubejs/server_scripts/well_research.js` 并执行 `/reload`：

```js
ServerEvents.recipes(event => {
  event.custom({
    type: 'molecularmanipulator:matter_research',
    title: '石材深度研究',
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

### 用 `prerequisite_levels` 将配方锁在更高完成次数之后

单条研究的首轮即开放其 `unlocks`。若需前置完成多次（如万物演算 9/9）才解锁某配方，可新建门槛研究并设置 `prerequisite_levels`：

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

- JSON/KubeJS 接受正整数或 `"max"`（不接受 `0` 或负数）；Java `withPrerequisiteLevels` 中以 `0` 表示 `"max"`。
- `prerequisite_levels` 中的键会自动并入 `prerequisites`；未列出的前置默认要求 1 次。超过父研究 `depths` 长度的数值不会被自动调低，将导致无法开始。

---

## 2. 研究定义 Schema（`molecularmanipulator:matter_research`）

| 字段 | 要求与默认值 |
| --- | --- |
| `title` | 必填字符串或翻译键，不能为空或仅含空白字符 |
| `stage` | 可选非负显示阶段，默认 `1`（`0` 为特殊研究，无罗马阶数前缀） |
| `sort_order` | 可选排序整数，默认 `0`（相同时按 ID 排序） |
| `prerequisites` | 可选前置研究 ID 列表，默认 `[]`（自引用／循环无效） |
| `prerequisite_levels` | 可选映射 `{ 研究 ID: 正整数 | "max" }`，默认 `{}` |
| `ingredients` | 必填基础轮物品耗材：`[{ ingredient: ..., count: 正 long }]`（仅支持物品） |
| `duration` | 可选每轮耗时（tick，`>= 1`），默认 `1200` |
| `ae_per_tick` | 可选有限非负功耗，默认 `256.0` |
| `required_mods` | 可选必需模组 ID 列表，默认 `[]` |
| `unlocks` | 可选解锁的完整构筑**配方 ID**（非物品 ID），默认 `[]` |
| `depths` | 省略时使用下表的默认 9 轮。显式提供时，数组必须至少包含 1 项，不能为 `[]`。 |

`depths` 单项字段：
- `material_multiplier`：正 long，默认 `1`（若提供 `ingredients` 则忽略倍率）
- `ingredients`：可选本轮完整替代耗材（`[]` 表示免费一轮）
- `parallel`：仅为旧数据包保留的可选正 long，不再决定并行。
- `speed_multiplier`：正 long，默认 `1`，加工耗时为基础 tick 数除以倍率后向上取整。`processing_ticks` 为非负整数，默认 `0`，大于零时优先使用该固定耗时。

> **JavaScript `2^53 - 1` 精度提示：** `matter_research` 的所有 long 字段（`count`、`material_multiplier`、`parallel`、`speed_multiplier`）均支持十进制字符串，超过 `2^53 - 1` 时务必加引号（如 `'9223372036854775807'`）。费用乘法溢出时直接拒绝开始，不会变成负数。

### 默认九轮并行与速度模型

| 累计完成次数 | 默认耗材倍率 | 加工速度或固定耗时 |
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

- 同一配方有多个归属研究时，取各分支已完成轮次中的最短加工耗时。无归属且 `requires_research: false` 的配方继承本井 `molecularmanipulator:research/ae_foundation` 的加工速度。没有适用的已完成研究时按原速加工。研究自身 `duration` 不变。
- **单批并行上限**与同网构序阵列的并行数一致：无星算引擎或 L0 为 `1`，L1 为 `4096`，此后每级乘 `4`。L1–L8 超频翻倍，L9 超频解除固定上限。实际批量仍受原料、供能与数值容量限制。

---

## 3. 构筑配方 Schema（`molecularmanipulator:matter_fabrication`）

| 字段 | 要求与默认值 |
| --- | --- |
| `ingredients` | 可选计数物品输入列表 `{ ingredient: ..., count: 1..2147483647 }`（数值整数，默认 `1`） |
| `catalysts` | 可选不消耗催化剂（格式同 `ingredients`）；由同井全部已加载样板总成共享提供，不随批量放大，也不写入自动编码样板 |
| `results` | 可选物品产物，最多 **6** 种，`{ id: ..., count: ... }` |
| `fluid_input` | 可选单种流体输入 `{ id: ..., amount: ... }`（mB），**不计入** 12 项输入上限 |
| `fluid_result` | 可选单种流体产物 `{ id: ..., amount: ... }`（mB） |
| `ae_inputs` | 可选通用 `GenericStack` 输入（`#t` 为类型 ID，`#` 为数值 JSON long `1..Long.MAX_VALUE`，加各类型特有字段） |
| `ae_outputs` | 可选通用 `GenericStack` 输出，最多 **6** 种（与 `results` 独立计上限） |
| `processing_time` | 可选基础 tick，默认 `400`（钳制 `>= 1`） |
| `ae_per_tick` | 可选基础功耗，默认 `64.0`（钳制 `>= 0`） |
| `requires_research` | 可选布尔值，默认 `false` |

**加载期校验（不合规直接加载失败）：**
- `ingredients.size() + catalysts.size() + ae_inputs.size() <= 12`。
- `ingredients`、`fluid_input`、`ae_inputs` 至少存在一项。
- `results.size() <= 6` 且 `ae_outputs.size() <= 6`（分别校验）；至少存在一种物品、流体或 AE 产物。
- 含 `ae_inputs` 或 `ae_outputs` 的配方必须走**样板总成**（手动输入输出口直接拒绝）。`#` 使用 AE2 数值 `Codec.LONG`，不可写带引号字符串。
- Java `MatterFabricationRecipe` 保留 6、7、8、9、10、11 参数构造器；第 11 项可空 `sourceRecipeId` 供运行时整机导入通过 `withSourceRecipeId(...)` 附加以保留配方锁校验。

---

## 4. 整机配方导入（`molecularmanipulator:matter_machine_import`）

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
      title: '熔炉研究',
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

- **强制双Ⅲ阶门槛（`MachineResearchGate`）：** 所有内置及自定义整机导入研究均自动追加 **`sequence_array >= 3`**、**`omni_computation >= 3`** 与 **`stage >= 4`**，且在研究启动与配方执行时均重查（旧记录、管理命令或自定义前置均无法降低该门槛）。
- 生成 ID：研究为 `molecularmanipulator:research/machine/<namespace>/<path>`，导入配方位于 `molecularmanipulator:fabrication/import/machine/<namespace>/<path>/`。请保持声明 ID 稳定。
- **字段映射（`inputs` / `outputs`）：** 针对源配方经其序列化器**重新编码后的 JSON** 使用 JSON Pointer（`/path/0`，空字符串代表根；`~1`=`/`、`~0`=`~`），支持 `items`、`fluids`、`resources` 及 `ae_keys`（`{ key_type, amount_path, amount_default, fields, field_paths }`，不可覆写 `#t`/`#`）。
- `inputs.fluids` 可指向 `{ "ingredient": "#minecraft:water", "amount": 200 }`；多选流体标签固定解析为一种匹配流体，优先源流体。无法解析时跳过整条配方。`outputs.fluids` 仍需具体流体栈。
- **12 项内置整机导入声明**（AE2LT、AE2CS 尚未在 26.1.2 验证；`MatterRecipeBridge.MACHINES`，可按序列化器被自定义声明覆盖）：
  - `neoecoae`：`integrated_working_station`
  - `ae2lt`：`crystal_catalyzer`、`lightning_assembly_chamber`、`lightning_simulation_room`、`overload_processing_factory`、`firmament_conversion_core`
  - `ae2cs`：`crystal_aggregator`、`circuit_etcher`、`crystal_pulverizer`
  - `extendedae`：`crystal_assembler`、`circuit_cutter`
  - `advanced_ae`：`reaction_chamber`（序列化器为 `advanced_ae:react`）

---

## 5. 内置研究树（11 项静态分支）

全部 11 项内置研究均为 9 轮，第 2–9 轮采用显式可持续扩产耗材。`quantum_materials`、`omni_computation`、`event_horizon`、`stellar_fabrication` 与 `transfinite_fabrication` 需要安装 **AdvancedAE**。

| 研究 ID（前缀 `molecularmanipulator:research/`） | 阶段 | 前置（默认 1 次） | 耗时 / 功耗 | 首轮开放 |
| --- | --- | --- | --- | --- |
| `ae_foundation` | Ⅰ | 无 | 600 t / 256 AE/t | 7 条 AE 工艺、样板总成、构序自动合成器 |
| `nomai_materials` | 特殊 0 | `ae_foundation` | 600 t / 256 AE/t | 幽灵物质、引力水晶 |
| `star_marrow_materials` | Ⅱ | `ae_foundation` | 900 t / 512 AE/t | 全部 5 种星髓材料（`star_chart_circuit_board`、`star_chart_processor`、`star_marrow_crystal_dust`、`star_marrow_alloy_ingot`、`star_signal_storage_component`）、量子与终末星位锚 |
| `star_marrow_crystallization` | Ⅱ | `star_marrow_materials` | 1200 t / 512 AE/t | `fabrication/internal/star_marrow_crystal`（水 8,000 mB + 星讯流 1,024 bit + 保留无瑕母岩催化剂 → 64 星髓晶体，400 t，512 AE/t） |
| `eae_materials` | Ⅱ | `ae_foundation` | 900 t / 512 AE/t | 14 条固定 ExtendedAE 起步工艺（不受双Ⅲ阶三轮限制） |
| `quantum_materials` | Ⅱ | `eae_materials` | 1200 t / 1024 AE/t | 13 条固定 AdvancedAE 起步工艺（不受双Ⅲ阶三轮限制） |
| `sequence_array` | Ⅲ | `eae_materials`、`star_marrow_materials` | 1200 t / 1024 AE/t | 构序阵列部件、分子构序重写阵列、装配矩阵重写核心、无限存储与无限并行矩阵 |
| `omni_computation` | Ⅲ | `quantum_materials`、`star_marrow_materials` | 1800 t / 2048 AE/t | 万物演算核心部件、全知演算矩阵 |
| `event_horizon` | Ⅳ | `sequence_array`、`omni_computation` | 1800 t / 4096 AE/t | 微型黑／白洞、9 种视界奇点天枢结构块 |
| `stellar_fabrication` | Ⅴ | `event_horizon` | 2400 t / 8192 AE/t | 微型超新星、视界奇点主控中枢、白洞资源核心 |
| `transfinite_fabrication` | Ⅵ | `stellar_fabrication` | 3600 t / 16384 AE/t | 超限算枢 |

- 旧档一次性迁移映射：`ae_foundation` → 星髓/EAE/量子；`omni_computation` → 超限；`event_horizon` → 恒星；旧版双生奇点观测环的水晶转板残留任务自动退还原星髓晶体。
- 独立的星算配方锁（`recipe_lock`）会在井内研究之外叠加检查（默认仅 `molecularmanipulator:material` 限制重写阵列与超限算枢）。

---

## 6. 运行机制、服务端口与已知限制

- **扣料与下单：** 研究材料仅从控制器连接的 ME 网络扣除，重叠物品／标签通过联合分配求解。**下单**准备下一轮，**Shift 下单**汇总剩余全部轮次并一次性研究到满阶；下单研究正式开始后拒绝停止或暂停，存在待退款时阻止开始新研究。
- **服务端口与样板总成（44 个服务位）：**
  - 物品输入／输出口 16 槽，流体输入／输出口 4 罐 × `2,147,483,647` mB；输出口开启自动输出后每 5 tick 向已选方向输出。
  - **同类手动接口仅首个生效：** 控制器按 `(z, x, y)` 顺序注册，每种手动接口仅第一个安装的端口生效。
  - **流体罐点击行为：** 左键按端口类型单向操作（创造模式不消耗容器）；右键支持双向存取（即使在创造模式也执行实际容器交换且检查背包空间）。
  - 样板总成含 36 样板槽与 36 全井共享催化剂槽，实现 `OmniBatchCraftingProvider` 持久 `AEKey + long` 队列；控制器按轮询每次推进一个总成的活动批次。
- **已知匹配限制：** 同产物且可替代原料重叠的配方在重载或拆分后可能命中更靠前的配方；无样板排队任务仅在样板定义消失时触发退款。

---

## 7. 管理指令（`/matter_research`）

需要 OP 2 级权限。省略坐标时瞄准 16 格内的物质构筑井控制器；服务端控制台必须填写已加载区块坐标 `x y z`。

```mcfunction
/matter_research unlock_all [x y z]
/matter_research complete <研究 ID> <true|false> [x y z]
/matter_research set <研究 ID> <次数: 0..9223372036854775807> [x y z]
```

次数自动按该研究 `depths` 长度钳制，并结束受影响分支的在研任务（不退也不补扣已投入材料）。

---

## 8. Java API（`com.atir.molecularmanipulator.research.MatterResearchApi`）

编译时以 `compileOnly` 引入 OmniSequence JAR。所有变更方法必须在控制器所属服务端线程调用（否则抛 `IllegalStateException`）；实时查询同样建议在属主服务端线程执行。

```java
// 查询入口
List<RecipeHolder<MatterResearchRecipe>> defs = MatterResearchApi.definitions(serverLevel);
int count = MatterResearchApi.completionCount(controller, "molecularmanipulator:research/ae_foundation");
boolean done = MatterResearchApi.isCompleted(controller, "molecularmanipulator:research/ae_foundation");
boolean unlocked = MatterResearchApi.isRecipeUnlocked(controller, "molecularmanipulator:molecular_center_controller");
boolean usable = MatterResearchApi.canUseRecipe(controller, fabricationHolder);
MatterResearchApi.ProductionProfile profile = MatterResearchApi.productionProfile(controller, fabricationHolder);
boolean met = MatterResearchApi.prerequisitesMet(research, defs, controller.getResearch()::completionCount);
int reqLevel = MatterResearchApi.requiredPrerequisiteLevel(research, parentHolder);

// 变更入口（仅属主服务端线程；调用方自行检查权限）
boolean started = MatterResearchApi.start(controller, "molecularmanipulator:research/ae_foundation");
boolean orderedNext = MatterResearchApi.orderMissing(controller, researchId);
boolean orderedMax = MatterResearchApi.orderMissing(controller, researchId, true);
boolean stoppedPrep = MatterResearchApi.stopPreparation(controller, researchId);
boolean paused = MatterResearchApi.setPaused(controller, "molecularmanipulator:research/sequence_array", true);
int effective = MatterResearchApi.setCompletionCount(controller, "molecularmanipulator:research/ae_foundation", 999L);
int afterSet = MatterResearchApi.setCompleted(controller, "molecularmanipulator:research/sequence_array", true);
int processed = MatterResearchApi.unlockAll(controller);
```

- `canUseRecipe` / `isRecipeUnlocked` 同时校验井内研究、全局 `RecipeLocks`（含 `sourceRecipeId`）及 `MachineResearchGate`。
- `productionProfile` 仅计算 `(parallel, ticks)` 上限，不校验配方锁也不预留原料。
- `MatterResearchRecipe#withPrerequisiteLevels(Map<Identifier, Integer>)` 返回替换前置等级映射后的新记录（Java 中 `0` 对应 JSON `"max"`）。
