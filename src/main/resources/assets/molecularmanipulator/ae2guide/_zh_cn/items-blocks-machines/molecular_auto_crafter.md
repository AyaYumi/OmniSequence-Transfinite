---
navigation:
  parent: omnisequence-index.md
  title: "构序自动合成器"
  icon: molecularmanipulator:molecular_auto_crafter
  position: 1040
item_ids:
- molecularmanipulator:molecular_auto_crafter
---

# 构序自动合成器

<Row>
<BlockImage id="molecularmanipulator:molecular_auto_crafter" scale="4" />
<ItemImage id="ae2:crafting_pattern" scale="4" />
<ItemImage id="ae2:smithing_table_pattern" scale="4" />
<ItemImage id="ae2:stonecutting_pattern" scale="4" />
</Row>

**构序自动合成器**有 **9 个补货槽**，支持**合成、锻造和切石**样板。它直接从 [ME 网络](ae2:ae2-mechanics/me-network-connections.md)取料，自动补足指定数量的成品，不需要合成 CPU。放在这里的样板不会出现在终端的可合成列表中。完成[构筑井研究](matter_fabrication_research.md)的**Ⅰ阶：AE 基础构筑**即可解锁，默认不需要星算研究。

## 槽位配置与原料保留

点击槽位齿轮或右键样板打开配置页：
- **成品上限：** 达到目标数量即自动暂停；**`0` 表示不限量**（不是停止，停机请关闭开关或取出样板）。
- **原料保留量（最多 9 项输入）：** 为每种原料设定留底线（`0` 表示不留底），仅消耗超出保留量的库存，且不会为缺料自动下单。
- **精确优先替代：** 对开启替代的合成样板，先检查样板指定的精确原料在扣除保留量后是否充足；仅当精确原料不足时才检索可替代原料。
- **提交生效：** 修改数值后必须点击**设定**、**保存全部**或按 **Enter** 提交。

## 输出目标与库存统计模式

<Row>
<BlockImage id="molecularmanipulator:molecular_auto_crafter" scale="3" />
<BlockImage id="minecraft:chest" scale="3" />
</Row>

原料始终从 ME 提取，成品与返还容器可选择输出至 ME 或相邻容器：

| 输出方式 | 库存统计方式 | 行为说明 |
| --- | --- | --- |
| **ME 输出**（默认） | ME 网络库存 | 成品与返还物送回 ME，并按 ME 库存判断是否达标。 |
| **附近容器输出** | **实际输出目标库存**（默认） | 向已启用方向的相邻容器输出，并按这些相邻容器内的成品数量判断是否达标。 |
| **附近容器输出** | **ME 网络库存** | 向相邻容器输出，但按 ME 网络中的成品数量控制启停。 |

- **供电和速度：** 占 **1 个频道**，待机耗电 **128 AE/t**，合成时另计 AE2 的制作耗电。升级同一网络的[星算引擎](star_computation_engine.md)可以提高每 tick 的产量。缺少原料或存储已满时，机器会自动再试，间隔从 5 tick 延长到 10 tick，最长 20 tick。
- **无线与拆机保留：** 支持绑定[构序无线枢纽](sequence_array_controller.md)（附加 **+512 AE/t**）；正常拆下保留样板、配置与无线绑定。
- **同类功能：** [构序阵列](sequence_array_controller.md)的**自动合成**页同样提供 9 个输出至 ME 的独立补货槽。

## 配方

<RecipeFor id="molecularmanipulator:molecular_auto_crafter" fallbackText="在 JEI 中查看构筑井配方、材料和研究要求。" />

## 排错速查

| 现象 | 原因与处理 |
| --- | --- |
| 不开始制作 | 检查电力、1 个空闲频道、槽位启动开关，以及数值是否已点击**设定／保存全部**提交。 |
| ME 有原料但提示等待 | 检查原料保留量；低于或等于保留量的库存不会被使用。 |
| 箱子已满仍继续工作 | 检查库存统计是否误选为“ME 网络库存”，改选**实际输出目标库存**并核对输出方向。 |
