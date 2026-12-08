---
navigation:
  parent: omnisequence-index.md
  title: "装配矩阵构序重写核心"
  icon: molecularmanipulator:assembler_matrix_molecular_core
  position: 1010
item_ids:
- molecularmanipulator:assembler_matrix_molecular_core
---

# 装配矩阵构序重写核心

<Row>
<BlockImage id="molecularmanipulator:assembler_matrix_molecular_core" scale="4" />
<BlockImage id="extendedae:assembler_matrix_pattern" scale="4" />
<BlockImage id="extendedae:assembler_matrix_frame" scale="4" />
</Row>

**装配矩阵构序重写核心**是面向 **ExtendedAE 装配矩阵**的内部加工升级部件，**并非独立单方块机器**。将其装入成型装配矩阵内部的任意**合成核心**位置后，即可用万象构序的高并行批量重写引擎接管矩阵内的配方执行。

通过[构筑井研究](matter_fabrication_research.md)完成**Ⅲ阶：构序工程**解锁（配方需消耗一台[分子构序重写阵列](molecular_sequence_rewrite_array.md)）。

## 安装与机制

- **安装位置：** 按 ExtendedAE 规则搭建完整装配矩阵（框架、墙面／玻璃、样板核心），在内部合成核心位置放入 **1 块**重写核心。样板仍存放在矩阵的**样板核心**中，本核心不带样板槽。
- **批量执行：** 接管矩阵样板核心收到的合成、锻造与切石任务，单刻并行上限跟随同网[星算引擎](star_computation_engine.md)，并支持容器返还、可复用催化剂与确定性耐久工具校验。
- **耗电与频道：** 核心自身待机 **16 AE/t**，并入装配矩阵多方块整体的 ME 连接与频道管理。
- **取消与拆机：** 取消订单会停下未执行份数并退回未用原料与工具，已完成产物等待回库；正常拆下核心会保留机内残留内容，装回有效矩阵后继续交付。

## 配方

<RecipeFor id="molecularmanipulator:assembler_matrix_molecular_core" fallbackText="在 JEI 中查看构筑井配方、材料和研究要求。" />

## 排错速查

| 现象 | 原因与处理 |
| --- | --- |
| 单独摆放不工作 | 必须装入已成型的 ExtendedAE 装配矩阵；如需独立单方块机器，请使用[分子构序重写阵列](molecular_sequence_rewrite_array.md)。 |
| 矩阵无法成型 | 核对 ExtendedAE 框架与墙体规则，重写核心仅替代合成核心，不能替代样板核心。 |
| 订单等待无进展 | 检查网络中存在空闲合成 CPU、原料齐备，且 ME 存储有空间接收成品与返还物。 |
