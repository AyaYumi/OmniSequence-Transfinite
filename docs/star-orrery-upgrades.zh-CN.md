# 天体仪升级规则（数据包 / KubeJS 配置）

整合包作者可通过 `molecularmanipulator:star_orrery_upgrade` 配方声明，自定义**星算引擎（九环天体仪）L4–L9** 的认证条件、校准能量与自动搭建行为。结构搭建与日常使用见[中文 README](../README.zh-CN.md)或游戏内 **G** 指南。

当前对应 **OmniSequence: Transfinite `26.1.0.0`**，**Minecraft `26.1.2` / NeoForge / Java 25**，模组 ID 为 `molecularmanipulator`。
[English](star-orrery-upgrades.md) · [API 索引](README.zh-CN.md) · [构筑井与研究 API](matter-research-api.zh-CN.md)

Minecraft 26.1.2 的数据包格式为 `101.1`。下文 KubeJS 示例用于说明 JSON 声明结构，脚本联动尚未在此平台验证。

---

## 1. 默认 L1–L9 星位锚要求

- **L1–L3** 为固定内置自动星环阶梯，不可被自定义升级配方覆盖，也不能跳过。
- **L4–L9** 默认文件位于 `data/molecularmanipulator/recipe/star_orrery_upgrade/l4.json` 至 `l9.json`（均设 `auto_build: true`、`energy: 0`、`ae_per_tick: 1`，仅含 `anchors` 条件）。

| 等级 | 本环新增 | 累计基准星位锚 | 累计量子星位锚 | 累计终末星位锚 | 默认能量 / 研究 / 任务 |
| --- | --- | ---: | ---: | ---: | --- |
| **L1** | +24 基准 | 24 | 0 | 0 | 无（内置） |
| **L2** | +32 基准 | 56 | 0 | 0 | 无（内置） |
| **L3** | +40 基准 | 96 | 0 | 0 | 无（内置） |
| **L4** | +48 量子 | 96 | 48 | 0 | 无 |
| **L5** | +56 量子 | 96 | 104 | 0 | 无 |
| **L6** | +64 量子 | 96 | 168 | 0 | 无 |
| **L7** | +72 终末 | 96 | 168 | 72 | 无 |
| **L8** | +80 终末 | 96 | 168 | 152 | 无 |
| **L9** | +88 终末 | 96 | 168 | 240 | 无 |

档位 ID `reference`、`quantum`、`terminal` 分别对应 `molecularmanipulator:reference_star_position_anchor`、`quantum_star_position_anchor`、`terminal_star_position_anchor`。

---

## 2. 配方 Schema（`molecularmanipulator:star_orrery_upgrade`）

升级声明是普通服务端配方，不执行合成也不产生物品。

| 顶层字段 | 要求 |
| --- | --- |
| `type` | 固定为 `"molecularmanipulator:star_orrery_upgrade"` |
| `level` | 必填精确整数（Codec 接受 `1..9`，实际可配置认证等级为 `4..9`） |
| `energy` | 必填有限非负 JSON 数字（单位 AE，允许 `0`） |
| `ae_per_tick` | 必填有限且 `> 0` 的 JSON 数字（单位 AE/t；即使 `energy: 0` 也须为正） |
| `auto_build` | 可选布尔值，默认 `false`。设为 `true` 时，开始升级会按事务优先从玩家背包、再从相连 ME 取走缺少的星位锚并自动放置；设为 `false` 时须先手搭完整星环。 |
| `conditions` | 必填非空条件树对象（可为组合组或叶子）。 |

### 条件树规则

- **规模上限：** 最大嵌套深度 **`32`**（根深度 `0`）；整棵树条件节点与目标合计最多 **`1,024`** 项。
- **组合组：** `type: "all" | "any" | "at_least"`，非空 `children` 数组（不可带 `targets`），可选 `required`（`1..children.length`，默认 `1`，供 `at_least` 使用），可选 `title`（翻译键或字面文本）。
- **叶子：** `type: "anchors" | "machines" | "research" | "nodes" | "ftb_quests"`，非空 `targets` 数组，每项 `{ "id": "...", "count": 1, "title": "" }`（不可带 `children`）。
  - `match`：`"all"`（默认）、`"any"` 或 `"at_least"`。
  - `required`：精确整数 `1..targets.length`（默认 `1`；在 `at_least` 下统计通过的目标条数，而非设备总数）。
  - `count`：精确整数 `1..2,147,483,647`（默认 `1`，不接受字符串或小数）。布尔叶子（`nodes`、`ftb_quests`）须保持 `count: 1`。
  - `same_machine`：布尔值，默认 `true`（仅影响 `research`）。
  - `formed`：布尔值，默认 `true`（仅影响 `machines`）。
  - `title`：可选显示标题覆写（支持翻译键或字面文字）。
- 不同目标独立求值，不消耗或互斥分配机器。需要 3 座同类设备时请写 `count: 3`，不要重复列出三条相同目标。

---

## 3. 五类叶子的精确判定语义

1. **`anchors`：** 目标 `id` 仅接受 `reference`、`quantum`、`terminal`，`count` 为累计实物星位锚数。`auto_build: true` 时，界面预检计入 `max(已放数, min(需求, 已放数 + 背包与ME可用数))`；运行校准期仅统计**已放好**的实物。自动搭建始终扣除实际缺件，遇到阻挡或权限不足时整笔回滚方块与材料。
2. **`machines`：** 目标 `id` 为方块注册 ID 或 `#方块标签`。统计处于核心同一实际 `IGrid`、已加载、未移除且在线的唯一主控制器 `BlockEntity`（合并为同一 `IGrid` 的量子连接计入；物品、包裹、代理部件和异网设备不计）。`formed: true` 时对天体仪、构筑井、构序阵列、万物演算核心、装配矩阵构序重写核心、视界奇点天枢及星海解算主楼调用真实成型检测（未识别的第三方控制器在线即视为通过）。
3. **`research`：** 读取同一 `IGrid` 中已加载、在线、完整成型且非施工／拆解中的物质构筑井 `completionCount`（目标研究定义仍须存在于当前 `RecipeManager`）。
   - `same_machine: true`：必须存在**同一座井**满足本叶子的全部 `targets` 与 `match`。
   - `same_machine: false`：逐目标取所有合格井中的**最大值**（绝不跨井相加）。
4. **`nodes`：** 兼容旧五位掩码检查，仅接受短 ID `foundation`、`material`、`quantum`、`terminal`、`transfinite`。仅读取 `core.getUnlockMask()`（本机绑定团队的永久解锁记录，不借用同网他队引擎，不取 GUI 观看者团队）。
5. **`ftb_quests`：** 基于反射的只读桥接，已核对 **FTB Quests `26.1.2.1`、`26.1.2.10`** 的 API。目标 `id` 须为 1–16 位十六进制字符串（可带 `0x`/`0X` 前缀），对应正 64 位有符号整数 `1..7FFFFFFFFFFFFFFF`（禁止传 JS 数字）。始终按 `core.getBoundTeam()` 查询 `ServerQuestFile.exists()`、`ServerQuestFile.getInstance()`、`getBase(long)`、`getNullableTeamData(UUID)`、`TeamData.isCompleted(QuestObject)`（Quest）及 `getProgress(Task) >= getMaxProgress()`（Task，要求 `max > 0`；父 Quest 完成不代替 Task 完成）。绝不触发完成、扣物品或创建缺失团队数据；FTB Quests 缺失、团队数据未就绪或 ID 无效时一律判定未通过。

---

## 4. 数据包与 KubeJS 示例

### 数据包覆盖

高优先级数据包使用**完全相同的配方 ID**（如 `data/molecularmanipulator/recipe/star_orrery_upgrade/l4.json`，MC 26.1.2 使用数据包格式 `101.1`，在 `pack.mcmeta` 中将 `pack.min_format` 和 `pack.max_format` 均设为 `[101, 1]`，仍使用单数目录 `recipe/`）即可覆盖内置规则。若另起不同 ID 定义同一等级却未删原声明，会触发同级冲突报错而阻塞升级。

### KubeJS 示例：替换 L7 为嵌套组合条件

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
      title: 'L7：整合包认证',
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

## 5. 校准生命周期、重载与持久化

- **有效等级公式：** 始终为 `min(连续完整实物环数, 本机认证上限)`。新核心初始 `certified = 3`。L4–L9 严格逐级推进（`target == certified + 1`）。完成一次认证后会重置 `overclocked = false`，避免旧等级超频付款跨级延续。
- **能量校准：** 当 `energy > 0` 时，`serverTick()` 在联网与条件全部满足时每 tick 调用 `extractAEPower(MODULATE)` 抽取 `min(ae_per_tick, energy - paid)`，付满前再复核一次条件才写入认证。超频与构筑井并行均不加速校准。
- **手动暂停与自动阻塞：** 点击**暂停**保留 `target` 与 `paid_ae`，清除 `running = false`（需手动点击**继续**）；断电、掉频道、结构受损、实时条件不满足或规则缺失／冲突则保留 `running = true` 并暂停推进，条件恢复后自动继续。
- **`/reload` 行为：** 运行中任务每 tick 实时查询当前 `RecipeManager`。涨价仅补差额，降价不退 AE，已完成认证永不追溯撤销。
- **按核心保存与旧档迁移：** 认证与任务保存在核心 NBT 的 `star_orrery_upgrade`（`version`、`certified_level`、`target_level`、`paid_ae`、`running`、`migration_pending`），并随 `entropy_team` 一起通过 `minecraft:custom_data` 随掉落／拆卸／整机回收携带。缺失该字段的旧档核心进入 `migration_pending`，待中央、基座与实时星环扫描全部确认后才按 `max(3, 已验证实物环数)` 完成迁移。
- **严格闭失败：** 同级多份声明、L4–L9 规则缺失或目标无效均会阻塞校准，不会回退到隐藏默认规则。
