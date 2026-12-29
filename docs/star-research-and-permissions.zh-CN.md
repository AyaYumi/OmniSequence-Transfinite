# 星算研究节点与配方权限（数据包 / KubeJS）

**星算研究**（`molecularmanipulator:star_research`）与**配方权限锁**（`molecularmanipulator:recipe_lock`）配合使用，供整合包作者通过**星算引擎（九环天体仪）**的永久团队研究来控制指定配方的制作许可。受限配方在 JEI 中依然可见，缺乏许可时由服务端拒绝执行。本体系与单井独立保存的[物质构筑井研究](matter-research-api.zh-CN.md)互不替代。普通游玩无需编写脚本，见[中文 README](../README.zh-CN.md)。

当前对应 **OmniSequence: Transfinite `26.1.0.0`** · **Minecraft `26.1.2` / NeoForge / Java 25**。
[English](star-research-and-permissions.md) · [API 索引](README.zh-CN.md) · [天体仪升级规则](star-orrery-upgrades.zh-CN.md)

Minecraft 26.1.2 的数据包格式为 `101.1`。下文 KubeJS 示例用于说明 JSON 声明结构，脚本联动尚未在此平台验证。

---

## 1. 唯一默认研究节点与默认锁

- **默认开放：** 仅被至少一条 `recipe_lock` 显式命中的配方需要星算研究。
- **唯一内置保底节点（`StarResearchNodes`）：**
  - 节点 ID：`molecularmanipulator:material`（**单方块集成 / Single-Block Integration**），要求实际等级 `L3`、`information_cost: 0`、`prerequisites: []`，沿用旧永久 mask bit `1`。
  - 即使费用为 `0`，玩家仍须在本队已绑定、成型且 ME 在线、**实际有效等级 ≥ L3** 的星算引擎中主动点击**解锁**（或执行 `/starresearch unlock`）才写入永久进度。
- **唯一随附默认锁（[`data/molecularmanipulator/recipe/recipe_locks/material.json`](../src/main/resources/data/molecularmanipulator/recipe/recipe_locks/material.json)）：**
  - 声明 ID：`molecularmanipulator:recipe_locks/material`，要求 `molecularmanipulator:material`（默认 `mode: "all"`）。
  - 仅限制两条配方：`molecularmanipulator:molecular_manipulator`（分子构序重写阵列，仍需井内Ⅲ阶构序工程）与 `molecularmanipulator:transfinite_compute_nexus`（超限算枢，仍需井内Ⅵ阶超限集成工程与 AdvancedAE）。
  - 物质构筑井、构序阵列、万物演算核心等多方块控制器**无**默认星算研究锁。
- **旧节点与覆盖：** 旧版 `foundation`、`quantum`、`terminal`、`transfinite` 不再提供默认定义，但旧存档已买 ID 与位标记完整保留，整合包可用原完整 ID（命名空间 `molecularmanipulator`）重新声明并沿用进度。覆盖默认节点须使用完全相同的 ID `molecularmanipulator:material`（数据包路径 `data/molecularmanipulator/recipe/material.json`）；`event.remove` 不能删掉内置保底定义。若要取消默认单方块制作限制，应删除配方锁 `molecularmanipulator:recipe_locks/material`。

---

## 2. KubeJS 与数据包示例

保存至 `kubejs/server_scripts/star_research_permissions.js`（标准 `event.custom(...)`，无需额外 KubeJS 插件）：

```js
ServerEvents.recipes(event => {
  // 1) 定义星算研究节点（RecipeHolder ID 即节点 ID）
  event.custom({
    type: 'molecularmanipulator:star_research',
    title: '自定义星算研究',
    required_level: 4,
    information_cost: 1024,
    prerequisites: ['molecularmanipulator:material']
  }).id('pack:custom')

  // 2) 锁规则一：演示全部五种匹配字段（mode 默认 all）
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

  // 3) 锁规则二：mode 为 any 时满足本条任一节点即可
  event.custom({
    type: 'molecularmanipulator:recipe_lock',
    requires: ['pack:custom', 'molecularmanipulator:material'],
    mode: 'any',
    match: { recipe_ids: ['minecraft:piston'] }
  }).id('pack:recipe_locks/piston')
})
```

取消默认单方块锁：

```js
ServerEvents.recipes(event => {
  event.remove({ id: 'molecularmanipulator:recipe_locks/material' })
})
```

数据包写法将相同 JSON 写入 `data/<namespace>/recipe/<path>.json`（26.1.2 使用单数目录 `recipe/`）。执行 `/reload` 后立即重建目录与 `RecipeLockIndex`（不清空团队永久存档），配方树界面通过 `@GuiSync(28) StarResearchMenuNodes` 动态同步全部节点（超 5 项自动滚动，无 5/32 项上限）。

---

## 3. Schema 与组合判定规则

### `molecularmanipulator:star_research`

| 字段 | 类型与约束 | 说明 |
| --- | --- | --- |
| `title` | 必填字符串 | 显示标题或翻译键（空白时回退显示节点 ID）。 |
| `required_level` | 必填精确整数 `1..9` | 校验当前操作核心的实际 `getBenefits().level()`（不借用他核）。 |
| `information_cost` | 必填非负 64 位整数 `0..9223372036854775807` | 一次性消耗星光情报（拒小数／字符串／负数；超 `2^53 - 1` 请在数据包 JSON 写整数字面量；0 费用仍须手动解锁）。 |
| `prerequisites` | 可选节点 ID 数组，默认 `[]` | 全部前置须有当前有效定义且由本队永久解锁。 |

迭代拓扑校验会将缺前置、自引用、循环依赖及下游节点标为无效；无效的 `material` 覆盖不会回退到默认 fallback。

### `molecularmanipulator:recipe_lock`

| 字段 | 要求与行为 |
| --- | --- |
| `requires` | 必填非空 `star_research` 的 `RecipeHolder` ID 数组（不是标题）。 |
| `mode` | 可选 `"all"`（默认）或 `"any"`。 |
| `match` | 必填筛选对象，至少一个正向字段非空：`recipe_ids`（精确配方 ID）、`recipe_id_regex`（对完整 `namespace:path` 执行 Java `Pattern.matches()`）、`recipe_types`（如 `minecraft:crafting`、`ae2:inscriber`）、`namespaces`，以及可选 `exclude_ids`。 |

- **组合规则：** 同字段多值为 **OR**；多非空正向字段为 **AND**（再应用 `exclude_ids`）；同一配方命中多条锁为 **AND**。
- **严格闭失败：** `requires` 中只要有任意节点未定义或拓扑无效（即使存档已有记录或规则为 `any`），整条锁即拒绝命中配方的制作。
- **JEI 配方页提示：** 仅在 JEI 具体配方页追加研究要求（含构筑井物品／流体／通用 AE 输出槽），按真实 `all`/`any` 组合显示。适配目标为 JEI **`29.54.0.123`** 和 AE2 内置的 JEI 联动。

---

## 4. 普通玩家命令（`/starresearch`）

普通玩家可在核心中心 **8 格**（`distSqr <= 64`）内查看或购买研究（无需 OP、仅限玩家、不免除费用）：

```mcfunction
/starresearch list
/starresearch unlock molecularmanipulator:material
/starresearch unlock pack:custom
```

- 优先识别视线瞄准的主核或已成型中央外壳／观测端口（远处星位锚不可作命令目标），否则在同维度已加载区块内查找 8 格内最近的本队绑定核心，不加载区块也不自动改绑。
- `list` 列出当前目录、配置错误及已永久解锁但当前未定义的记录（点击 ID 填入聊天框）；`unlock <id>` 已解锁返回 `0`（不扣费），新解锁返回 `1`，无效返回错误。
- GUI 与命令统一经 `core.tryUnlockResearch(serverPlayer, nodeId)` 在服务端复核维度、建造／交互权限、非旁观者、`boundTeam`、非建筑恢复期、成型与 ME 在线、实际等级、永久前置及 `extractInformation(..., PlayerSource)` 实际扣费（创造模式不免除自定义节点费用）。

---

## 5. 归属、同网借权与已适配制作入口

「本队」指 FTB Teams 队伍 UUID；未安装 FTB Teams 时为玩家 UUID。

| 制作场景 | 生效许可来源 |
| --- | --- |
| 背包 2×2、工作台 3×3、切石机、锻造台 | 仅操作者本队永久研究（绝不借用附近电缆或引擎）。 |
| 无 ME 节点的自动机器 | 仅机器**放置时绑定团队**的永久研究。 |
| ME 机器（含构序设备与构筑井） | 绑定团队永久研究 **∪** 通过自身活跃 ME 节点取得的同网授权。 |
| AE2 ME 工作台终端 | 操作者本队永久研究 **∪** 当前打开**终端操作节点**所在在线网络的授权。 |
| 已适配的外部非 ME 机器 | 绑定团队永久研究 **∪** **相邻、在线且朝向该机器**的 AE2 样板供应器所在网络的授权。 |

- **网络授权并集：** 同一真实 `IGrid` 内所有**在线且已成型**星算引擎对应团队永久研究的并集。借权仅用于临时制作，不写入本队永久进度，也不可充当永久前置。
- **通用首次绑定（`RecipeMachineOwnership`）：** 玩家放置时写入 `persistentData`（构筑井与天体仪用原生归属）。旧档或非玩家放置的无主机器可在 **8 格内**用**空主手 + Shift 右键**首次绑定，已绑定机器不会改绑。
- **断网边界：** 下一次新作业准入立即重查；已获准的本模组批次与 AE2 分子装配室／ExtendedAE `CraftingThread`（带单次 `molecularmanipulator:admitted_craft`）结算完该次作业后失效，熔炉／篝火／压印器／ExtendedAE `RecipeExecutor`／AdvancedAE 反应室在各自检查点重查。

### 当前已适配入口清单

| 类别 | 覆盖范围与边界 |
| --- | --- |
| **原版（11 Mixin）** | 2×2 / 3×3 合成、配方书自动填料、Shift 批量取出；熔炉／高炉／烟熏炉；篝火（放食物须**玩家与篝火同时有权限**，被拒不丢原料）；红石合成器（绕过静态缓存）；切石机与锻造台（铁砧不在范围内）。 |
| **本模组** | 物质构筑井（与井内研究叠加）、构序阵列、分子构序重写阵列、装配矩阵构序重写核心、构序自动合成器。 |
| **AE2（`26.1.15-beta`）** | ME 工作台终端（预览与制作含 Shift/craft-all）、分子装配室、压印器（含稳定虚拟 ID **`ae2:inscriber/name_press`**，默认开放）、样板供应器（带可信配方 ID 的合成样板；处理样板由目标机检查）。 |
| **ExtendedAE（`26.1-1.1.3`） & Glodium** | 扩展装配室与装配矩阵 `CraftingThread`、共享 `RecipeExecutor`（电路切片器、水晶装配器、水晶修复器）。该版本已无 `InscriberThread` 类，旧版扩展压印器钩子不启用。 |
| **AdvancedAE（严格 `26.1.7`）** | 严格版本门控：仅覆盖反应室与量子合成器。 |

构筑井整机导入配方自动保留真实来源 `sourceRecipeId`，执行时同时校验内部 ID 与来源 ID，无法借导入绕过原配方锁。

---

## 6. 永久存档与 Java API

全维度共用主世界 SavedData：

```text
<世界>/data/molecularmanipulator_star_computation_research.dat
```

`teams` 条目同时保存 `team`（UUID）、`unlock_mask`（旧 bit `0..4` 对应 `foundation`/`material`/`quantum`/`terminal`/`transfinite`）与 `unlocked_nodes`（完整排序 ID 列表，保留暂时移除的自定义节点）。读取时合并两者并迁移旧核心 `entropy_unlocks`；拆除、卸载或打包核心均不删除团队永久进度。

```java
Map<Identifier, StarResearchNodeRecipe> nodes = StarResearchNodes.nodes(level);
String error = StarResearchNodes.validationError(level, nodeId);

var data = StarComputationResearchData.get(serverLevel);
Set<Identifier> owned = data.getUnlockedNodes(teamUuid);
boolean hasNode = data.isUnlocked(teamUuid, nodeId);

// 权威玩家购买入口：仅新解锁返回 true。
boolean unlockedNow = core.tryUnlockResearch(serverPlayer, nodeId);
Set<Identifier> boundTeamNodes = core.getUnlockedResearchIds();
```

`data.addUnlock(...)` 与 `mergeUnlockMask(...)` 为不扣费的底层写入接口，仅供已完成授权／迁移的服务端代码使用。注册项：`ModContent.STAR_RESEARCH_RECIPE_TYPE` / `STAR_RESEARCH_RECIPE_SERIALIZER`；`StarResearchCommands` 自动注册。源码位置：[starcomputation](../src/main/java/com/atir/molecularmanipulator/starcomputation/)、[recipelock](../src/main/java/com/atir/molecularmanipulator/recipelock/)、[mixin](../src/main/java/com/atir/molecularmanipulator/mixin/)。
