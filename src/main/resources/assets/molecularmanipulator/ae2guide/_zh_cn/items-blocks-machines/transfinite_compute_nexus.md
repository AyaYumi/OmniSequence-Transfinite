---
navigation:
  parent: omnisequence-index.md
  title: "超限算枢"
  icon: molecularmanipulator:transfinite_compute_nexus
  position: 1025
item_ids:
- molecularmanipulator:transfinite_compute_nexus
---

# 超限算枢

<Row>
<BlockImage id="molecularmanipulator:transfinite_compute_nexus" scale="4" />
<ItemImage id="ae2:fluix_glass_cable" scale="4" />
<ItemImage id="ae2:crafting_terminal" scale="4" />
</Row>

**超限算枢**用**一个方块**就能像[万物演算核心](omni_computation_core.md)一样同时处理多个合成订单。接入 ME 网络后，它会自动用 AELIS 安排合成步骤。同网星算引擎达到 **L7** 后，它还能根据机器剩余空间一次送入多份材料。

## 解锁条件

默认制作超限算枢须同时满足**三项**条件：
1. 安装 **AdvancedAE**（配方依赖 AdvancedAE 材料）。
2. 在[物质构筑井](matter_fabrication_research.md)完成**Ⅵ阶：超限集成工程**。
3. 在实际达到 **L3** 的[星算引擎](star_computation_engine.md)配方树中手动解锁免费节点**单方块集成**（**0 bit**）。

## 与多方块核心的区别

- **耗电与接线：** 默认待机 **16,384 AE/t**（服务端可配置），占用 **1 频道**。六面均可接 ME 线缆或其他外部 ME 设备；若干算枢互相贴靠形成的孤立网络不会上线。
- **不支持无线枢纽与强加载：** 与多方块[万物演算核心](omni_computation_core.md)不同，超限算枢无控制器界面、无量子槽、**不支持**绑定[构序无线枢纽](sequence_array_controller.md)、不使用折叠包裹回收，且**不会**自动强加载区块（需自行加载）。
- **升级效果：** 各等级的合成存储、投料方式和超频效果见[万物演算核心](omni_computation_core.md)。
- **拆机搬迁：** 搬走前先结清订单；正常拆下会保留可恢复任务状态，放回并重连外部 ME 后继续运行。

## 配方

<RecipeFor id="molecularmanipulator:transfinite_compute_nexus" fallbackText="在 JEI 中查看构筑井配方、AdvancedAE 材料和研究要求。" />

## 排错速查

| 现象 | 原因与处理 |
| --- | --- |
| 放下后终端看不到 CPU | 接入外部 ME 线缆或设备（仅算枢相连无效），保证 **16,384 AE/t** 及网络余量与 1 个空闲频道。 |
| 配方不显示或提示锁定 | 确认已装 AdvancedAE、完成井内**Ⅵ阶：超限集成工程**并解锁 L3 **单方块集成**。 |
| 离开基地后订单停止 | 超限算枢不自强加载区块，请保持所在区块加载。 |
