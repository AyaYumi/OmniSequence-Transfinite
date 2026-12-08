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

**星算引擎（九环天体仪）**是面向同一 [ME 网络](ae2:ae2-mechanics/me-network-connections.md)的全局加速核心：提升[物质构筑井](matter_fabrication_well.md)加工速度、提高构序设备单刻并行上限，并扩展[万物演算核心](omni_computation_core.md)与[超限算枢](transfinite_compute_nexus.md)的合成存储与派发吞吐。同一网络仅取**最佳的一座在线引擎**，多座不叠加。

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

## 逐环扩建（L1–L9）

打开**升级**页即可逐环补建。正确位置已有的星位锚计入数量，缺件按事务优先从玩家背包、不足再从相连 ME 取用（遇到阻挡自动回滚）。

| 等级 | 本环新增 | 累计基准锚 | 累计量子锚 | 累计终末锚 |
| --- | --- | ---: | ---: | ---: |
| **L1 / L2 / L3** | 24 / 32 / 40 基准 | 24 / 56 / 96 | 0 | 0 |
| **L4 / L5 / L6** | 48 / 56 / 64 量子 | 96 | 48 / 104 / 168 | 0 |
| **L7 / L8 / L9** | 72 / 80 / 88 终末 | 96 | 168 | 72 / 152 / 240 |

- **L1–L3** 搭齐后自动生效；**L4–L9** 须在升级页严格逐级升级（默认无额外升级能量、研究或任务费用）。
- 有效等级始终等于 `min(从第一环起连续完整的实物环数, 本机认证等级)`，内环缺件会拉低可用等级。

## L3 星算研究：单方块集成

核心实际达到 **L3**、已成型在线且绑定本队后，打开**配方树**选中**单方块集成**点击**解锁**（**0 bit**、无前置、本队永久有效）。这是唯一默认星算研究，默认仅额外限制单方块[分子构序重写阵列](molecular_sequence_rewrite_array.md)与[超限算枢](transfinite_compute_nexus.md)（仍须完成各自井内研究）。同一在线 ME 网络可临时借用他队已成型引擎的制作许可，离网后失效。

## 同网增益与星讯超频

可选**超频**每 tick 从 ME 消耗[星讯流](star_signal_flow.md)（由[星海解算主楼](star_sea_calculation_mainframe.md)生产）。**L1–L8 超频**使全部四项收益翻倍；**L9 持续超频**解除构序并行与 CPU 合成存储的固定上限，并将构筑井生产耗时压缩至 **1 tick**。

| 等级 | 构序并行（常态 / 超频） | CPU 派发（常态 / 超频） | CPU 合成存储（常态 / 超频） | 井速度（常态 / 超频） | 超频耗星讯（bit/t） |
| --- | ---: | ---: | ---: | ---: | ---: |
| **L0** | 1 / — | 16 / — | 1 MiB / — | ×1 / — | — |
| **L1** | 4,096 / 8,192 | 512 / 1,024 | 1 GiB / 2 GiB | ×2 / ×4 | 2 |
| **L2** | 16,384 / 32,768 | 1,024 / 2,048 | 4 GiB / 8 GiB | ×3 / ×6 | 4 |
| **L3** | 65,536 / 131,072 | 2,048 / 4,096 | 16 GiB / 32 GiB | ×4 / ×8 | 8 |
| **L4** | 262,144 / 524,288 | 4,096 / 8,192 | 64 GiB / 128 GiB | ×8 / ×16 | 16 |
| **L5** | 1,048,576 / 2,097,152 | 8,192 / 16,384 | 256 GiB / 512 GiB | ×12 / ×24 | 32 |
| **L6** | 4,194,304 / 8,388,608 | 16,384 / 32,768 | 1 TiB / 2 TiB | ×16 / ×32 | 64 |
| **L7** | 16,777,216 / 33,554,432 | 按容量合批 | 4 TiB / 8 TiB | ×32 / ×64 | 128 |
| **L8** | 67,108,864 / 134,217,728 | 按容量合批 | 16 TiB / 32 TiB | ×48 / ×96 | 256 |
| **L9** | 268,435,456 / 解除上限 | 按容量合批 | 64 TiB / 解除上限 | ×64 / **1 tick** | 512 |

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
