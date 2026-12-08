---
navigation:
  parent: items-blocks-machines/matter_fabrication_well.md
  title: "物质构筑井样板总成"
  icon: molecularmanipulator:matter_fabrication_pattern_assembly
  position: 2
item_ids:
- molecularmanipulator:matter_fabrication_pattern_assembly
---

# 物质构筑井样板总成

<Row>
<BlockImage id="molecularmanipulator:matter_fabrication_pattern_assembly" scale="4" />
<ItemImage id="ae2:pattern_encoding_terminal" scale="4" />
<ItemImage id="ae2:pattern_access_terminal" scale="4" />
</Row>

**物质构筑井样板总成**将已成型的[物质构筑井](matter_fabrication_well.md)直接接入 [ME 自动合成](ae2:ae2-mechanics/autocrafting.md)。它替换构筑井 **44 个服务位**中的任意外壳，占用 **0 个 AE2 频道**（整座井仅控制器占 1 个频道），并原生支持物品、流体及任意已注册通用 AE 资源（如[星讯流](star_signal_flow.md)）。

通过[构筑井研究](matter_fabrication_research.md)完成**Ⅰ阶：AE 基础构筑**后解锁。

## 槽位、共享催化剂与批量队列

| 页签 | 容量 | 行为说明 |
| --- | --- | --- |
| **样板** | **36 槽** | 仅接受与已解锁构筑配方匹配的 AE2 **处理样板**；支持重命名并在样板管理终端中统一管理。 |
| **催化剂** | **36 槽** | 不消耗的前置条件，**同一座已成型构筑井内所有已加载总成共享**；不随批量放大，也不可编入样板输入。 |
| **输入** | `AEKey + long` 持久缓存 | 按合成任务 UUID 隔离保存已接收材料；点击**退回待加工原料**仅退回尚未开工的排队任务。 |
| **输出** | `AEKey + long` 持久缓存 | 产物与退款自动写回 ME；网络满容时安全暂存等待。 |

<Row>
<ItemImage id="molecularmanipulator:ghost_matter" scale="4" />
<BlockImage id="molecularmanipulator:flawless_star_marrow_parent_rock" scale="4" />
</Row>

典型共享催化剂：[幽灵物质](nomai_materials.md)（用于引力水晶）与[无瑕星髓母岩](star_marrow_crystals.md)（用于星讯诱导结晶）。取走催化剂会暂停对应批次而不丢失已投入材料。

- **执行机制：** 一座井可安装多个总成；控制器按轮询每次推进一个总成的活动批次，同时应用本井研究并行上限与同网[星算引擎](star_computation_engine.md)加速。
- **批量 CPU 兼容：** 支持[万物演算核心](omni_computation_core.md)、[超限算枢](transfinite_compute_nexus.md)、Neo ECO（`21.3.1+`）与闪电科技等 CPU 提交整批任务；加工按运行进度耗电，无需预付整批电量。
- **持久化与无线：** 正常拆下总成保留样板、催化剂与队列库存；右侧栏**远程连接**统一管理所属井控制器的[构序无线枢纽](sequence_array_controller.md)绑定。

## JEI 一键编码并上传

在 AE2 样板编码终端中查看构筑井 JEI 配方时，点击**编码并上传至构筑井**：
- 按服务端权威配方自动编码全部消耗物品、流体、通用 AE 资源及副产物（自动忽略催化剂）。
- 消耗 **1 张空白样板**（优先使用终端本地槽，为空时再从相连 ME 网络取用）。
- 自动投递至同维度最近、已加载、已成型且有空槽的**同队**总成；同队已有重复处理样板时拒绝上传且不消耗空白样板。
- **ExtendedAE Plus** 自动选址与上传联动严格适配 **`1.6.4.1`**（支持重命名总成）。

## 配方

<RecipeFor id="molecularmanipulator:matter_fabrication_pattern_assembly" />

## 排错速查

| 现象 | 原因与处理 |
| --- | --- |
| JEI 上传找不到总成 | 检查构筑井是否已成型、区块已加载、存在空样板槽，且控制器归属当前队伍。 |
| 收料后任务停在队列 | 核对本井研究解锁、ME 供电，以及**催化剂**页是否放有对应催化剂（切勿把催化剂编成样板消耗料）。 |
| 做完未收到成品 | 清理 ME 对应存储空间并查看总成的**输出**页。 |
