---
navigation:
  parent: omnisequence-index.md
  title: "建筑访问终端"
  icon: molecularmanipulator:building_access_terminal
  position: 1005
item_ids:
- molecularmanipulator:building_access_terminal
---

# 建筑访问终端

<Row>
<ItemImage id="molecularmanipulator:building_access_terminal" scale="5" />
<BlockImage id="molecularmanipulator:matter_fabrication_controller" scale="4" />
<BlockImage id="molecularmanipulator:event_horizon_singularity_hub" scale="4" />
</Row>

**建筑访问终端**是一本随身机器目录，每台最多绑定 **64 个**受支持的万象构序设备。只要处于**同一维度**且目标区块已加载，即可不受渲染距离限制远程打开目标机器的原操作界面。

## 绑定与远程操作

1. **绑定：** 手持终端**潜行右键**目标机器，将其加入本终端目录。
2. **打开：** 手持终端**右键空气**打开列表，点击条目即可直接操作原机器界面；点击左上角**返回建筑列表**可快速切换。
3. **移除：** 仅从当前终端目录删除书签，不会拆除机器或清空库存。

- **使用边界：** 仅限同维度；终端**不提供区块加载**；远程打开界面期间请保持终端留在原背包格中（移走终端会立刻关闭远程会话）。机器原有的供电、ME 联网、成型状态与权限规则照常生效。

## 支持绑定的目标

<ItemGrid>
<ItemIcon id="molecularmanipulator:molecular_manipulator" />
<ItemIcon id="molecularmanipulator:molecular_center_controller" />
<ItemIcon id="molecularmanipulator:matter_fabrication_controller" />
<ItemIcon id="molecularmanipulator:star_computation_engine_core" />
<ItemIcon id="molecularmanipulator:omni_computation_controller" />
<ItemIcon id="molecularmanipulator:compact_singularity_hub" />
</ItemGrid>

- [分子构序重写阵列](molecular_sequence_rewrite_array.md)、[构序阵列控制器](sequence_array_controller.md)、[构序自动合成器](molecular_auto_crafter.md)。
- [物质构筑井](matter_fabrication_well.md)控制器、四类[构筑井输入输出口](matter_fabrication_ports.md)与[样板总成](matter_fabrication_pattern_assembly.md)。
- [星算引擎](star_computation_engine.md)主核（未成型主核本身可先绑定，但须成型后才可打开；成型后的外壳、观测端口及有效星位锚也可潜行右键绑定到对应主核）。
- 多方块[万物演算核心](omni_computation_core.md)、[视界奇点天枢](event_horizon_singularity_hub.md)与[单方块奇点天枢](compact_singularity_hub.md)。

不支持绑定：[超限算枢](transfinite_compute_nexus.md)、[星海解算主楼](star_sea_calculation_mainframe.md)以及无独立界面的结构件。

## 配方

<RecipeFor id="molecularmanipulator:building_access_terminal" />

## 排错速查

| 现象 | 原因与处理 |
| --- | --- |
| 条目显示不可访问 | 确认玩家与目标在**同一维度**、目标区块已加载，且星算引擎处于成型状态。 |
| 刚打开就关闭 | 不要移动背包中的终端，并确认目标未被拆除或卸载。 |
| 达到 64 条上限 | 先移除旧坐标或不再需要的机器记录后再绑定新目标。 |
