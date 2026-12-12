---
navigation:
  parent: omnisequence-index.md
  title: "分子构序重写阵列"
  icon: molecularmanipulator:molecular_manipulator
  position: 1000
item_ids:
- molecularmanipulator:molecular_manipulator
---

# 分子构序重写阵列

<Row>
<BlockImage id="molecularmanipulator:molecular_manipulator" scale="4" />
<ItemImage id="ae2:crafting_pattern" scale="4" />
<ItemImage id="ae2:smithing_table_pattern" scale="4" />
<ItemImage id="ae2:stonecutting_pattern" scale="4" />
</Row>

**分子构序重写阵列**是一台单方块大容量样板库与高速批量合成器。内置 **360 个样板槽**（10 页 × 36 槽），无需外接[分子装配室](ae2:items-blocks-machines/molecular_assembler.md)即可在内部直接批量执行**合成**、**锻造**与**切石**样板。

## 解锁条件

默认制作本设备须**同时**满足两项研究门槛：
1. 在[物质构筑井](matter_fabrication_research.md)完成**Ⅲ阶：构序工程**。
2. 在实际达到 **L3** 的[星算引擎](star_computation_engine.md)配方树中手动解锁免费节点**单方块集成**（**0 bit**）。

## 规格与机制

- **样板容量：** 共 **360 槽**（10 页），并在样板管理终端中按每段 128 槽展示。需要外部机器的**处理样板**请放入[样板供应器](ae2:items-blocks-machines/pattern_provider.md)，本机仅执行合成、锻造与切石配方。
- **批量合成：** 同一网络的[星算引擎](star_computation_engine.md)决定每 tick 最多能做多少份。L0 为 1 份，L9 常态为 268,435,456 份，L9 超频时没有固定上限。机器会退回容器和可重复使用的催化剂，也能使用每次固定消耗耐久的工具。使用工具的大订单可能要多等几 tick。
- **耗电与连接：** 待机 **8 AE/t**、占 **1 频道**；支持通过右侧栏或记忆卡绑定[构序无线枢纽](sequence_array_controller.md)（附加 **+512 AE/t**）。
- **取消与拆机保留：** 取消订单停止未执行部分并退还未用材料，已完成产物继续等待回库。正常拆下设备会保留样板、缓存与无线绑定。

## 配方

<RecipeFor id="molecularmanipulator:molecular_manipulator" fallbackText="在 JEI 中查看构筑井配方、材料和研究要求。" />

## 排错速查

| 现象 | 原因与处理 |
| --- | --- |
| 构筑井提示配方锁定 | 确认本井已完成**Ⅲ阶：构序工程**，且同队或同网在线引擎已解锁 L3 **单方块集成**。 |
| 终端找不到可合成物品 | 检查供电、1 个空闲频道、放入的是合成／锻造／切石样板，且网络配有可用合成 CPU。 |
| 已制作但未回库 | 为成品与返还容器／工具腾出 ME 存储空间，机内缓存会自动重试交付。 |
