---
navigation:
  parent: omnisequence-index.md
  title: "构序阵列控制器"
  icon: molecularmanipulator:molecular_center_controller
  position: 1030
item_ids:
- molecularmanipulator:molecular_center_controller
- molecularmanipulator:molecular_center_casing
- molecularmanipulator:molecular_center_glass
- molecularmanipulator:molecular_center_coil
- molecularmanipulator:molecular_center_stabilizer
- molecularmanipulator:molecular_center_core
- molecularmanipulator:sequence_wireless_hub
---

# 构序阵列控制器

<Row>
<BlockImage id="molecularmanipulator:molecular_center_controller" scale="4" />
<ItemImage id="ae2:crafting_pattern" scale="4" />
<ItemImage id="ae2:smithing_table_pattern" scale="4" />
<ItemImage id="ae2:stonecutting_pattern" scale="4" />
</Row>

**构序阵列**能存放样板，批量完成**合成、锻造和切石**。默认可放 **7,200 张样板**（200 页，每页 36 张），服务器最多可调到 **300 页，共 10,800 张**。另有 **9 个自动补货槽**，不用合成 CPU 就能维持成品库存。

通过[构筑井研究](matter_fabrication_research.md)完成**Ⅲ阶：构序工程**后解锁。

## 结构与核心特性

<ItemGrid>
<ItemIcon id="molecularmanipulator:molecular_center_controller" />
<ItemIcon id="molecularmanipulator:molecular_center_casing" />
<ItemIcon id="molecularmanipulator:molecular_center_glass" />
<ItemIcon id="molecularmanipulator:molecular_center_coil" />
<ItemIcon id="molecularmanipulator:molecular_center_stabilizer" />
<ItemIcon id="molecularmanipulator:molecular_center_core" />
</ItemGrid>

- **尺寸：** **61 × 61 × 29** 格。控制器位于水平中央，相对控制器向下留 **6 格**、向上留 **22 格**。可使用**投影**与**一键搭建**（默认 32 格/tick），或通过[空间折叠装配器](folded_buildings.md)直接下单完整建筑包。
- **14 颗量子水晶分片存储：** 成型后主库样板分片存于结构内的 **14 颗构序阵列量子水晶**（每颗 772 槽）。拆下水晶会保留其样板分片，一键搭建会优先取用已存样板的水晶。
- **接入 ME：** 线缆可以接在外壳上，占 **1 个频道**，默认待机耗电 **128 AE/t**。[ME 存储总线](ae2:items-blocks-machines/storage_bus.md)必须贴在**控制器**上。它只能访问主样板库，不能访问补货槽和量子槽。
- **每 tick 的产量：** 同一网络的[星算引擎](star_computation_engine.md)决定每座阵列能做出多少件成品。L0 每 tick 1 件，L1 常态 4,096 件，L9 常态 268,435,456 件，L9 超频时没有固定上限。AE2 合成 CPU、AdvancedAE 量子计算机和阵列自动补货共用这个上限。配方一次产出多件时，超出的部分会在后续 tick 继续产出。退回的容器和工具不计入产量。

## 样板管理与自动补货

- **样板管理终端：** 按每段 128 槽清晰分段展示。
- **自动上传（默认关闭）：** 在总控页开启后，同网原生 AE2 编码终端新编码的合成／锻造／切石样板将直接入库；点击编码时按住 **Shift** 可临时跳过上传留在终端。重复配方返还空白样板，处理样板保留在终端。
- **一键迁移样板：** 点击一次，从同一网络的公开样板槽和在线存储盘搬入合成、锻造和切石样板。重复样板也会保留。处理样板、只读配方和放不下的样板留在原处。
- **自动合成页（9 槽）：** 直接从 ME 取料维持成品上限并送回 ME，支持原料保留量（成品上限 `0` 表示不限量）；详细匹配与保留逻辑见[构序自动合成器](molecular_auto_crafter.md)。

## 控制器配方

<RecipeFor id="molecularmanipulator:molecular_center_controller" fallbackText="在 JEI 中查看控制器的构筑井配方与结构材料清单。" />

---

## 构序无线枢纽

<BlockImage id="molecularmanipulator:sequence_wireless_hub" scale="4" />

**构序无线枢纽**为受支持的万象构序设备提供无限距离、跨维度的无线 ME 连接，无需研究解锁，在建造天体仪前即可直接合成。

### 绑定与支持设备

1. 用线缆将枢纽接入主 ME 网络（枢纽自身耗电 **64 AE/t**、占用 **0 频道**、默认传输 **32 个致密频道**、发光等级 **0**）。
2. 移除目标接收机器的外接 ME 线缆，并清空其量子槽中的奇点。
3. 在机器右侧栏打开**远程连接**，选中同队已加载枢纽点击**连接所选枢纽**；也可用 AE2 [记忆卡](ae2:items-blocks-machines/memory_card.md)（**潜行右键**枢纽录入，**右键**接收机器绑定，**潜行右键**接收机器解绑）。空手右键枢纽可查看在线状态与连接数。

- **支持接收设备：** [物质构筑井](matter_fabrication_well.md)（端口与总成共用控制器绑定）、**构序阵列**、[分子构序重写阵列](molecular_sequence_rewrite_array.md)、[构序自动合成器](molecular_auto_crafter.md)、[星算引擎](star_computation_engine.md)、多方块[万物演算核心](omni_computation_core.md)、[视界奇点天枢](event_horizon_singularity_hub.md)与[单方块奇点天枢](compact_singularity_hub.md)（[超限算枢](transfinite_compute_nexus.md)与[星海解算主楼](star_sea_calculation_mainframe.md)须接实体线缆）。
- **无线连接：** 每台接收设备额外消耗 **512 AE/t**，频道用量不变。两端必须属于同一队伍；未安装 FTB Teams 时，须由同一玩家放置。无线连接不会自动加载区块，请保持**两端区块都已加载**。移动或更换枢纽后，逐台重新绑定接收设备。

<RecipeFor id="molecularmanipulator:sequence_wireless_hub" fallbackText="工作台：中央放 1 个 AE2 量子链接仓，周围放 8 个量子环；无需研究。" />

## 量子槽与整机搬迁

断开无线枢纽后，控制器量子槽也可放入配对缠绕态奇点连接 [AE2 量子桥](ae2:items-blocks-machines/quantum_bridge.md)（附加 **+512 AE/t**，施工期即可供料）。搬迁前先结清外部 ME 合成 CPU 订单，点击**回收包裹**并于 **3 秒内**二次确认（详见[折叠建筑与整机搬迁](folded_buildings.md)）。
