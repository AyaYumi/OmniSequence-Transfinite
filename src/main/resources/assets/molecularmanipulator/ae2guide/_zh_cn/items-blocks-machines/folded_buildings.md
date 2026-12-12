---
navigation:
  parent: omnisequence-index.md
  title: "折叠建筑与整机搬迁"
  icon: molecularmanipulator:folded_building_package
  position: 890
item_ids:
- molecularmanipulator:folded_building_package
- molecularmanipulator:folding_assembler
- molecularmanipulator:star_chart_calibrator
---

# 折叠建筑与整机搬迁

<Row>
<BlockImage id="molecularmanipulator:folding_assembler" scale="4" />
<ItemImage id="molecularmanipulator:folded_building_package" scale="4" />
<ItemImage id="molecularmanipulator:star_chart_calibrator" scale="4" />
</Row>

通过 [ME 自动合成](ae2:ae2-mechanics/autocrafting.md)订购**折叠建筑包裹**，再用**星图定标器**选择位置，展开整座建筑。也可以把已经搭好的机器打包，搬到同一存档的其他位置或维度。机器里的物品、样板、催化剂、研究进度和无线连接设置都会保留。

## 下单新建包（空间折叠装配器）

将**空间折叠装配器**（待机 **2 AE/t**，最多排队 **64** 单）接入 ME 网络，终端即自动出现 **7 种完整新建建筑包**（无需手工放样板，下单仍消耗控制器与全部标准建材）：

| 可订购新建建筑包 | 对应指南 |
| --- | --- |
| 物质构筑井 | [物质构筑井](matter_fabrication_well.md) |
| 构序阵列 | [构序阵列控制器](sequence_array_controller.md) |
| 万物演算核心 | [万物演算核心](omni_computation_core.md) |
| 视界奇点天枢 | [视界奇点天枢](event_horizon_singularity_hub.md) |
| 天体仪 L1 / L2 / L3 | [星算引擎](star_computation_engine.md)（含中央 27 格 + 928 基座 + 前 1 / 2 / 3 环） |

> 天体仪 **L0** 及 **L4–L9** 包裹只能通过回收现有天体仪生成，不可直接订购。

## 选址与展开（星图定标器）

1. 将**折叠建筑包裹**留在背包中，手持**星图定标器**右键目标场地（操作半径 256 格）。
2. 选择包裹，调整 X/Y/Z（单点 **±1 格**，按住 Shift **±8 格**）与水平朝向。**基面 Y 是最低实体方块高度**，不是控制器高度（天体仪核心 = **基面 Y + 37**；天枢主控 = **基面 Y + 65**，整机 **97 × 97 × 129**）。
3. 核对世界投影：**浅蓝**为建筑、**金色**为边界、**红色**为冲突（包括必须留空的中央光井，须全部清除）。
4. 点击**确认空间折叠展开**。施工时，已经放好的方块会从投影中消失。包裹会锁在原来的背包格里，完工后才消耗。定标器可以重复使用。

- 按 **Esc** 只收起面板并保留定点；换址请先点**取消定点**。
- 要停止施工，重新打开定标器，点击**中断回收建筑**。不要直接拆掉建到一半的机器。

## 已有建筑整机搬迁

支持设备：**物质构筑井**、**构序阵列**、多方块**万物演算核心**、**视界奇点天枢**与已成型**星算引擎**（按连续完整实物环数标记为 `L0`–`L9`）。单方块设备（[超限算枢](transfinite_compute_nexus.md)、[单方块奇点天枢](compact_singularity_hub.md)）不使用包裹回收。

1. 结束施工、拆除或升级，结清所在 ME 网络**所有活动合成 CPU 订单**，天枢另须先停止采集。
2. 在控制器界面点击**回收包裹**并于 **0.25–3 秒**窗口内二次确认（视界奇点天枢会自动先让运动部件归位再封存，期间保持运动范围加载）。
3. 领取封存包裹（背包满时腾出一格，手持定标器右键空气领取）。
4. 在同一存档的新位置或其他维度展开，恢复 ME 连接（无线枢纽未移动或替换时自动沿用旧绑定），天枢需手动重启采集。

> **备份时请保存整个世界文件夹。** 包裹里的建筑只能展开一次。建筑数据保存在原存档的 `<世界>/data/molecularmanipulator/buildings/` 中，只把包裹物品复制到另一个存档无法还原建筑。

## 配方

<RecipeFor id="molecularmanipulator:folding_assembler" />
<RecipeFor id="molecularmanipulator:star_chart_calibrator" />

## 排错速查

| 现象 | 原因与处理 |
| --- | --- |
| ME 搜不到建筑包 | 确认空间折叠装配器已接入有电且带合成 CPU 的 ME 网络，并检查终端可合成筛选。 |
| 无法确认展开 | 清除全部红色投影冲突，核对世界高度边界与建造权限。 |
| 控制器拒绝回收 | 等待施工／研究及同网所有合成 CPU 订单结清；天枢须先停止采集。 |
| 封存包提示档案不可用 | 确认仍在原存档内，或从完整世界备份恢复 `<世界>/data/molecularmanipulator/buildings/`。 |
