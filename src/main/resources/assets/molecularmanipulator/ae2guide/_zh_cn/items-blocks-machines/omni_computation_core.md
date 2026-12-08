---
navigation:
  parent: omnisequence-index.md
  title: "万物演算核心"
  icon: molecularmanipulator:omni_computation_controller
  position: 1020
item_ids:
- molecularmanipulator:omni_computation_controller
- molecularmanipulator:omni_computation_casing
- molecularmanipulator:omni_computation_glass
- molecularmanipulator:infinite_parallel_matrix
- molecularmanipulator:infinite_crafting_storage
- molecularmanipulator:universal_pattern_matrix
- molecularmanipulator:computation_data_entangler
- molecularmanipulator:computation_energy_stabilizer
- molecularmanipulator:computation_output_node
- molecularmanipulator:computation_crystal_pylon
---

# 万物演算核心

<Row>
<ItemImage id="ae2:crafting_terminal" scale="4" />
<BlockImage id="molecularmanipulator:omni_computation_controller" scale="4" />
<BlockImage id="molecularmanipulator:molecular_manipulator" scale="4" />
</Row>

**万物演算核心**是支持全等级并发多单的大型多方块[合成 CPU](ae2:items-blocks-machines/crafting_cpu_multiblock.md)。它能按需自动扩展虚拟工位、自动为所在网络启用 **AELIS** 规划，并在同网星算引擎达到 **L7+** 时执行按容量整批派发。

![终端下单，CPU 安排步骤，原料从 ME 交给有样板的制作机器，成品返回 ME](../assets/diagrams/me-crafting-zh_cn.png)

通过[构筑井研究](matter_fabrication_research.md)完成**Ⅲ阶：演算架构**后解锁（需要安装 **AdvancedAE**）。

## 结构与基础规格

<ItemGrid>
<ItemIcon id="molecularmanipulator:omni_computation_controller" />
<ItemIcon id="molecularmanipulator:omni_computation_casing" />
<ItemIcon id="molecularmanipulator:omni_computation_glass" />
<ItemIcon id="molecularmanipulator:infinite_parallel_matrix" />
<ItemIcon id="molecularmanipulator:infinite_crafting_storage" />
<ItemIcon id="molecularmanipulator:universal_pattern_matrix" />
<ItemIcon id="molecularmanipulator:computation_data_entangler" />
<ItemIcon id="molecularmanipulator:computation_energy_stabilizer" />
<ItemIcon id="molecularmanipulator:computation_output_node" />
<ItemIcon id="molecularmanipulator:computation_crystal_pylon" />
</ItemGrid>

- **尺寸：** **65 × 65 × 35** 格。面向控制器正面时：左右各 **32 格**、上下各 **17 格**、前方 **22 格**、后方 **42 格**。可使用**投影**与**一键搭建**，或通过[折叠建筑包裹](folded_buildings.md)直接展开。
- **耗电与频道：** 基础待机 **8,192 AE/t**，占用 **1 频道**（控制器六面均可接线）。核心不保存样板，样板请放进构序设备或[样板供应器](ae2:items-blocks-machines/pattern_provider.md)。
- **虚拟工位与 AELIS：** 任意等级均可自动分出虚拟工位并发执行多张独立订单，各订单共享本核心的合成存储与派发额度。只要同一 ME 网络存在成型且在线的万物演算核心或[超限算枢](transfinite_compute_nexus.md)，该网络新合成请求自动启用 AELIS；最后一台离线后恢复原生 AE2。

## 星算等级收益与 L7+ 按容量合批

| 同网星算引擎状态 | 共享合成存储 | 派发模式 |
| --- | --- | --- |
| **无引擎 / L0** | **1 MiB** | AE2 原生逐份（滚动 16 操作） |
| **L1 – L6** | **1 GiB – 1 TiB**（超频 ×2） | AE2 原生逐份（滚动 **512 – 16,384** 操作，超频 ×2） |
| **L7 – L9** | **4 TiB – 64 TiB**（L7–L8 超频 ×2） | **按容量整批派发**（单次最高可发整单，共享全服时间／工作预算） |
| **L9 持续超频** | **解除固定上限** | 按容量整批派发 |

- **L7+ 普通 AE2 / ExtendedAE 样板供应器合批：** 在关闭阻挡与合成锁、无返还物且输入不与产物重合时，自动选择可验证容量最大的输入面（跳过已有同目标或双箱另一半待发队列的面）。单原料直接模拟插入；多原料支持对已验证布局合批（原版箱子／双箱／木桶／漏斗／发射器／投掷器、`ItemStackHandler`、`FluidTank`、已配置 ME 接口、无虚空卡基础元件 ME 箱，以及受支持的 Mekanism 机器／工厂／加压反应室）。
- **样板投料回收包：** 拆除仍有待送材料的供应器时，一组以内的物品直接掉落，更大数量或流体／化学品封入**样板投料回收包**——右键 ME 接口或 ME 箱即可存回。
- **联动兼容：** 支持 **Neo ECO**（`21.3.0+`）、**Thunderbolt（`2.0.3-beta+`）／AE2LT** 过载样板供应器（开启自适应倍增并关阻挡）、**MEGA Cells（`4.11.0`）**解压、**Data Energistics** 分工位身份识别，以及 **MMCR（`0.2.3`）**单份回退。

## 无线连接与整机搬迁

- 支持绑定[构序无线枢纽](sequence_array_controller.md)（+**512 AE/t**），或在量子槽放入配对缠绕态奇点（+**512 AE/t**）。
- 搬迁前请先结清所有活动订单，再点击**回收包裹**并于 **3 秒内**确认（见[折叠建筑与整机搬迁](folded_buildings.md)）。如需单方块替代方案，见[超限算枢](transfinite_compute_nexus.md)。

## 控制器配方

<RecipeFor id="molecularmanipulator:omni_computation_controller" fallbackText="在 JEI 中查看控制器的构筑井配方与结构材料清单。" />

## 排错速查

| 现象 | 原因与处理 |
| --- | --- |
| 终端看不到这台 CPU | 检查结构成型、接入同一网络、1 个空闲频道，以及能否持续负担 **8,192 AE/t** 待机功耗。 |
| 提示合成存储不足 | 拆小订单、等待在途订单结束，或升级同网[星算引擎](star_computation_engine.md)（普通物品存储元件不增加 CPU 合成存储）。 |
| L9 突然恢复有限上限 | 检查星算引擎的超频开关及 ME 中的星讯流余额。 |
