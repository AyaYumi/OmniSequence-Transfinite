---
navigation:
  title: "万象构序：超限"
  icon: molecularmanipulator:matter_fabrication_controller
  position: 80
---

# 万象构序：超限

<Row>
<BlockImage id="molecularmanipulator:matter_fabrication_controller" scale="4" />
<BlockImage id="molecularmanipulator:molecular_center_controller" scale="4" />
<BlockImage id="molecularmanipulator:omni_computation_controller" scale="4" />
<BlockImage id="molecularmanipulator:event_horizon_singularity_hub" scale="4" />
</Row>

**万象构序：超限**是面向 [Applied Energistics 2](ae2:getting-started.md) 与 ExtendedAE 的后期自动化扩展：涵盖研究驱动的物质构筑、大容量构序自动合成、多订单虚拟合成 CPU、九环星算天体仪全网加速、跨维度无线 ME 连接、多方块空间折叠搬迁，以及视界奇点资源采集与物质复制。

## 快速入门

![先接通物质构筑井，完成一阶研究，再安装样板总成接入 ME 自动合成](assets/diagrams/first-steps-zh_cn.png)

1. 准备一套有电的 [ME 网络](ae2:ae2-mechanics/me-network-connections.md)，配齐物品存储、终端与可用[频道](ae2:ae2-mechanics/channels.md)。构筑井研究仅从相连 ME 网络取料。
2. 搭建[物质构筑井](items-blocks-machines/matter_fabrication_well.md)（41 × 41 × 27），接通控制器（1 频道，待机 16 AE/t）。
3. 在[构筑井研究](items-blocks-machines/matter_fabrication_research.md)页完成**Ⅰ阶：AE 基础构筑**，解锁基础 AE 构筑工艺、[物质构筑井样板总成](items-blocks-machines/matter_fabrication_pattern_assembly.md)与[构序自动合成器](items-blocks-machines/molecular_auto_crafter.md)。
4. 在服务位装上样板总成，即可接入 [ME 自动合成](ae2:ae2-mechanics/autocrafting.md)批量加工。

![终端下达订单，CPU 规划步骤，样板设备执行配方，ME 负责原料与成品存储](assets/diagrams/me-crafting-zh_cn.png)

> **进度说明：** AdvancedAE 并非启动必需，但推进默认主线的量子材料、演算架构、视界、恒星与超限分支时需要安装它。

## 指南目录

### 物质构筑体系
- [物质构筑井](items-blocks-machines/matter_fabrication_well.md) — 负责科技研究与高级材料构筑的核心多方块。
- [构筑井研究与深度研究](items-blocks-machines/matter_fabrication_research.md) — 六阶主线研究树、九轮并行扩产与整机配方导入。
- [构筑井输入输出口](items-blocks-machines/matter_fabrication_ports.md) — 用于手动或管道投料取货的物品／流体服务端口。
- [物质构筑井样板总成](items-blocks-machines/matter_fabrication_pattern_assembly.md) — 0 频道 ME 样板接口，内置 36 槽全井共享催化剂库存。

### 构序合成与演算 CPU
- [构序阵列控制器](items-blocks-machines/sequence_array_controller.md) — 默认 7,200 槽大型样板库、9 个自动补货槽，以及**构序无线枢纽**。
- [分子构序重写阵列](items-blocks-machines/molecular_sequence_rewrite_array.md) — 单方块 360 槽批量合成／锻造／切石机。
- [装配矩阵构序重写核心](items-blocks-machines/assembler_matrix_sequence_rewrite_core.md) — 装入 ExtendedAE 装配矩阵的批量重写执行核心。
- [构序自动合成器](items-blocks-machines/molecular_auto_crafter.md) — 9 槽自动补货机，支持原料保留量与相邻容器输出。
- [万物演算核心](items-blocks-machines/omni_computation_core.md) — 多订单虚拟合成 CPU，自动启用同网 AELIS 与 L7+ 按容量合批派发。
- [超限算枢](items-blocks-machines/transfinite_compute_nexus.md) — 单方块万物演算合成 CPU。

### 星算天体仪、星髓与星讯
- [星算引擎](items-blocks-machines/star_computation_engine.md) — 九环天体仪（L0–L9），为同网设备提供加速与容量上限，并在 L3 解锁免费**单方块集成**。
- [星髓晶体、晶核与晶种](items-blocks-machines/star_marrow_crystals.md) — 末地坐标遗迹、双生奇点观测环、晶体培育与五种星髓材料。
- [星海解算主楼](items-blocks-machines/star_sea_calculation_mainframe.md) — 5 × 5 × 9 建筑，在夜晚或离讯之境生产星讯流。
- [星讯存储](items-blocks-machines/star_signal_flow.md) — 256 MiB 星讯存储元件与创造星讯磁盘。
- [模拟灯笼](items-blocks-machines/simulation_lantern.md) — 开启个人模拟获取无瑕星髓母岩，并前往离讯之境。

### 奇点天枢、空间折叠与奇异物理
- [视界奇点天枢](items-blocks-machines/event_horizon_singularity_hub.md) — 97 × 97 × 129 巨型多方块，提供[资源采集](items-blocks-machines/singularity_resource_collection.md)与[物质复制](items-blocks-machines/singularity_matter_duplication.md)。
- [单方块奇点天枢](items-blocks-machines/compact_singularity_hub.md) — 创造模式／指令专用的单方块奇点天枢。
- [微型黑洞与微型白洞](items-blocks-machines/black_and_white_holes.md) — 同维度同队最近出口传送与微型超新星。
- [引力水晶与幽灵物质](items-blocks-machines/nomai_materials.md) — 5 × 5 × 5 引力表面／升降场与水抑幽灵催化剂。
- [折叠建筑与整机搬迁](items-blocks-machines/folded_buildings.md) — 从 ME 下单完整新建建筑包，或整机封存搬迁已有建筑。
- [建筑访问终端](items-blocks-machines/building_access_terminal.md) — 同维度远程打开至多 64 座已绑定机器的界面。

<SubPages icons={true} />
