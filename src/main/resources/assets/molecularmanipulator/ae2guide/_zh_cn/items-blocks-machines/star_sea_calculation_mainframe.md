---
navigation:
  parent: omnisequence-index.md
  title: "星海解算主楼"
  icon: molecularmanipulator:star_sea_calculation_mainframe
  position: 1215
item_ids:
- molecularmanipulator:star_sea_calculation_mainframe
---

# 星海解算主楼

<Row>
<ItemImage id="molecularmanipulator:star_sea_calculation_mainframe" scale="4" />
<ItemImage id="molecularmanipulator:star_signal_storage_cell" scale="4" />
<ItemImage id="ae2:fluix_glass_cable" scale="4" />
</Row>

**星海解算主楼**是一件可直接落位的 **5 × 5 × 9** 一体式建筑，用于向 [ME 网络](ae2:ae2-mechanics/me-network-connections.md)生产[星讯流](star_signal_flow.md)，以供[星算引擎](star_computation_engine.md)可选超频与星讯诱导结晶使用。

## 放置与接线

- **场地要求：** 平整坚固的 **5 × 5** 地基且上方留出 **9 格**净空。手持物品瞄准地基前侧中央，虚影转为青绿色时右键放置。
- **唯一 ME 接口：** 电缆只能从**正面最底层中央的白色接口**正面接入（占 **1 频道**、**0 AE/t** 待机功耗），不支持绑定无线枢纽。
- **必需存储：** 在同一 ME 网络的驱动器或 ME 箱中装入[星讯存储元件](star_signal_flow.md)。
- **查状态与拆除：** 空手右键建筑任意部位可查看实时状态、产量与卡点；使用**铁镐或更好镐**挖掘任意实体部位即可整栋回收为 1 件物品（地基保留）。

## 运行条件与产量

| 运行环境 | 时间条件 | 屋顶上方 25 格光照（`Y + 9`） | 默认每工作刻产量 | 默认每工作刻耗能 |
| --- | --- | --- | ---: | ---: |
| **普通有天空光非固定时间维度** | 夜间（`13000–22999` tick） | 全部 25 格 **≤ 7** | **128 bit** | **1,024 AE** |
| **离讯之境**（[模拟灯笼](simulation_lantern.md)） | 全天运行（永恒午夜） | 全部 25 格 **≤ 7** | **1,024 bit**（**8×**） | **1,024 AE** |

> 屋顶光照同时计入方块光与夜间天空光。在离讯之境中，维度本地时间每 5–15 秒在 0.5× 与 2× 间切换，现实每秒的产量与能耗同步缩放。

## 配方

<RecipeFor id="molecularmanipulator:star_sea_calculation_mainframe" />

## 排错速查

| 现象 | 原因与处理 |
| --- | --- |
| 虚影持续发红 | 清理整个 5 × 5 × 9 空间、补齐 25 格坚固地基，并检查建筑高度与权限。 |
| 夜晚不解算 | 空手右键查看原因。检查正面白色接口的接线、1 个可用频道、**1,024 AE/t** 供电和星讯存储空间。屋顶 25 格的亮度都不能超过 **7**。 |
| 已入库但终端不可见 | 在 ME 终端左侧工具栏的**配置可见类型**中勾选**星讯流**。 |
