---
navigation:
  parent: omnisequence-index.md
  title: "星算引擎"
  icon: molecularmanipulator:star_computation_engine_core
  position: 1200
item_ids:
- molecularmanipulator:star_computation_engine_core
- molecularmanipulator:star_computation_engine_casing
- molecularmanipulator:star_computation_observation_port
- molecularmanipulator:star_orrery_engraved_plinth
- molecularmanipulator:star_orrery_gilded_plinth
- molecularmanipulator:reference_star_position_anchor
- molecularmanipulator:quantum_star_position_anchor
- molecularmanipulator:terminal_star_position_anchor
---

# 星算引擎

<Row>
<BlockImage id="molecularmanipulator:star_computation_engine_core" scale="4" />
<BlockImage id="molecularmanipulator:reference_star_position_anchor" scale="4" />
<BlockImage id="molecularmanipulator:quantum_star_position_anchor" scale="4" />
<BlockImage id="molecularmanipulator:terminal_star_position_anchor" scale="4" />
</Row>

把**星算引擎（九环天体仪）**接入 [ME 网络](ae2:ae2-mechanics/me-network-connections.md)，[物质构筑井](matter_fabrication_well.md)每批就能加工更多份，构序设备每 tick 也能做出更多成品。[万物演算核心](omni_computation_core.md)和[超限算枢](transfinite_compute_nexus.md)能接更大的订单、送入更多材料。每个网络只用**效果最好的在线引擎**，多台不会叠加。

## 结构组成（中央主体与基座）

即使在 **L0**，也必须同时搭齐 **27 格中央主体**与 **928 格基座**——中央 3 × 3 × 3 小立方体无法单独成型。

### 中央主体（27 格，三层展开图）

<GameScene zoom="3" background="transparent" interactive={true}>
  <ImportStructure src="../assets/structures/orrery-core-layers.snbt" />
  <IsometricCamera yaw="180" pitch="65" />
</GameScene>

- 底层与顶层各铺满 **9 块外壳**（共 18 块）。
- 中层：中心 **1 块主核**、四条水平边中央 **4 块观测端口**、四角 **4 块外壳**（合计 **1 主核 + 22 外壳 + 4 观测端口**）。

### 四层基座（928 格，37 × 37 × 4）

<GameScene zoom="0.7" background="transparent" interactive={true}>
  <ImportStructure src="../assets/structures/orrery-foundation.snbt" />
  <IsometricCamera yaw="225" pitch="45" />
</GameScene>

- 需要 **520 块雕纹基座**与 **408 块鎏金基座**，中央竖井与环间空隙留空（主核位于最低基座层上方 **37 格**）。
- **推荐快捷方式：** 通过[空间折叠装配器](folded_buildings.md)直接订购 **天体仪 L1 / L2 / L3** 完整包裹（总计 **979 / 1,011 / 1,051 格**）并用**星图定标器**展开。
- **接入 ME：** 电缆可接在主核、外壳、观测端口或有效星位锚上（占 **1 频道**、待机 **16 AE/t**；基座不导电），也可在右侧栏绑定[构序无线枢纽](sequence_array_controller.md)（+**512 AE/t**）。旋转发光星环仅为特效，真实星位锚坐标始终固定。

## 损毁修补

右键主核、附近的外壳或观测端口，也可从已绑定的建筑访问终端进入。主核丢失时先放回原位，如有**对齐主核朝向**提示，先对齐再修补。结构未成型时，可在右侧绑定本队的构序无线枢纽，或把线缆直连主核。此时只可取材搭建，不提供增益、研究共享、超频或整机回收。

**总览**可修补主体与基座，或恢复到曾经建成且允许修补的最高环。**升级**页可指定修补到哪一环，不提高认证等级，也不清空校准进度。只消耗缺失的普通方块，先取背包再取 ME；材料不够时可分批修补。**缺口投影**用蓝色标出缺口、红框标出阻挡。清除异物、加载目标区块后再试。

## 逐环扩建（L1–L9）

打开**升级**页，逐环补齐星位锚。已经放对的不用再放。缺少的星位锚先从背包取，不够再从 ME 网络取。遇到方块挡路时，本次搭建会取消，材料会退回。

| 等级 | 本环新增 | 累计基准锚 | 累计量子锚 | 累计终末锚 |
| --- | --- | ---: | ---: | ---: |
| **L1 / L2 / L3** | 24 / 32 / 40 基准 | 24 / 56 / 96 | 0 | 0 |
| **L4 / L5 / L6** | 48 / 56 / 64 量子 | 96 | 48 / 104 / 168 | 0 |
| **L7 / L8 / L9** | 72 / 80 / 88 终末 | 96 | 168 | 72 / 152 / 240 |

- **L1–L3** 搭齐后自动生效；**L4–L9** 须在升级页严格逐级升级（默认无额外升级能量、研究或任务费用）。
- 从最内环向外数，只计算连续搭好的星环，且不能超过已经解锁的等级。例如，第 3 环缺少星位锚时，即使外环完整，也最多按 L2 计算。

## L3 星算研究：单方块集成

本队的引擎达到 **L3** 并联网后，打开**配方树**，选中**单方块集成**，点击**解锁**。这项研究免费（**0 bit**），全队永久生效。

制作[分子构序重写阵列](molecular_sequence_rewrite_array.md)和[超限算枢](transfinite_compute_nexus.md)还需要完成各自的构筑井研究。连接到其他队伍已解锁的在线引擎时，可以临时使用这项许可。断开连接后，借用的许可就会失效。

## 同网增益与星讯超频

开启**超频**后，引擎每 tick 从 ME 网络消耗[星讯流](star_signal_flow.md)。星讯流由[星海解算主楼](star_sea_calculation_mainframe.md)生产。

**L1–L8 超频**时，构序设备每 tick 的产量上限、构筑井每批的加工份数和 CPU 合成存储都会翻倍。**L9 持续超频**时，这三项不再有固定上限。要缩短每批的加工时间，请在构筑井里进行[深度研究](matter_fabrication_research.md)。

| 等级 | 构序每 tick / 构筑井每批上限（常态 / 超频） | CPU 投料（常态 / 超频） | CPU 合成存储（常态 / 超频） | 超频耗星讯（bit/t） |
| --- | ---: | ---: | ---: | ---: |
| **L0** | 1 / — | 16 / — | 1 MiB / — | — |
| **L1** | 4,096 / 8,192 | 512 / 1,024 | 1 GiB / 2 GiB | 2 |
| **L2** | 16,384 / 32,768 | 1,024 / 2,048 | 4 GiB / 8 GiB | 4 |
| **L3** | 65,536 / 131,072 | 2,048 / 4,096 | 16 GiB / 32 GiB | 8 |
| **L4** | 262,144 / 524,288 | 4,096 / 8,192 | 64 GiB / 128 GiB | 16 |
| **L5** | 1,048,576 / 2,097,152 | 8,192 / 16,384 | 256 GiB / 512 GiB | 32 |
| **L6** | 4,194,304 / 8,388,608 | 16,384 / 32,768 | 1 TiB / 2 TiB | 64 |
| **L7** | 16,777,216 / 33,554,432 | 按剩余空间投料 | 4 TiB / 8 TiB | 128 |
| **L8** | 67,108,864 / 134,217,728 | 按剩余空间投料 | 16 TiB / 32 TiB | 256 |
| **L9** | 268,435,456 / 解除上限 | 按剩余空间投料 | 64 TiB / 解除上限 | 512 |

> 星讯耗尽时会自动退回常态收益，不丢失已认证等级或永久团队解锁。整机搬迁请在总览页点击**回收包裹**（详见[折叠建筑与整机搬迁](folded_buildings.md)）。

## 配方

<RecipeFor id="molecularmanipulator:star_computation_engine_core" />
<RecipeFor id="molecularmanipulator:star_computation_engine_casing" />
<RecipeFor id="molecularmanipulator:star_computation_observation_port" />
<RecipeFor id="molecularmanipulator:star_orrery_engraved_plinth" />
<RecipeFor id="molecularmanipulator:star_orrery_gilded_plinth" />
<RecipeFor id="molecularmanipulator:reference_star_position_anchor" />
<RecipeFor id="molecularmanipulator:quantum_star_position_anchor" />
<RecipeFor id="molecularmanipulator:terminal_star_position_anchor" />
