---
navigation:
  parent: omnisequence-index.md
  title: "视界奇点天枢"
  icon: molecularmanipulator:event_horizon_singularity_hub
  position: 1100
item_ids:
- molecularmanipulator:event_horizon_singularity_hub
- molecularmanipulator:singularity_base_casing
- molecularmanipulator:gravity_gilded_block
- molecularmanipulator:spacetime_anchor_pillar
- molecularmanipulator:singularity_ring_track
- molecularmanipulator:event_horizon_lens
- molecularmanipulator:event_horizon_flux_pillar
- molecularmanipulator:black_hole_capture_node
- molecularmanipulator:white_hole_resource_core
- molecularmanipulator:event_horizon_stabilizer
- molecularmanipulator:singularity_crystal_tower
- molecularmanipulator:singularity_base_stairs
- molecularmanipulator:singularity_base_slab
---

# 视界奇点天枢

<ItemGrid>
<ItemIcon id="molecularmanipulator:event_horizon_singularity_hub" />
<ItemIcon id="molecularmanipulator:singularity_ring_track" />
<ItemIcon id="molecularmanipulator:event_horizon_lens" />
<ItemIcon id="molecularmanipulator:black_hole_capture_node" />
<ItemIcon id="molecularmanipulator:white_hole_resource_core" />
<ItemIcon id="molecularmanipulator:singularity_crystal_tower" />
</ItemGrid>

**视界奇点天枢**是面向 [ME 网络](ae2:ae2-mechanics/me-network-connections.md)的终局资源多方块，内置两套独立子系统：[天枢资源采集](singularity_resource_collection.md)（批量产粗矿、原木等标签资源）与[天枢物质复制](singularity_matter_duplication.md)（产奇点序质并复制样品）。

结构件在**Ⅳ阶：视界物质工程**解锁，主控与白洞资源核心在**Ⅴ阶：恒星核心工程**解锁（两者各需 1 枚[微型超新星](black_and_white_holes.md)）。

## 结构、展开与运动机制

<Row>
<BlockImage id="molecularmanipulator:folding_assembler" scale="4" />
<ItemImage id="molecularmanipulator:folded_building_package" scale="4" />
<ItemImage id="molecularmanipulator:star_chart_calibrator" scale="4" />
</Row>

- **尺寸：** **97 × 97 × 129** 格，主控位于 **基面 Y + 65**（中心前方 7 格）。
- **中央光井留空：** 围绕 `Y + 64` 处白洞资源核心的中央竖井（`3 × 3`，`Y + 57` 至 `Y + 119`，共 **566 格空气**）必须完全留空。
- **搭建方式：** 强烈推荐通过[空间折叠装配器](folded_buildings.md)下单完整建筑包并用**星图定标器**展开；也可放下主控开启**投影**后**一键搭建**（64 格/tick）。基壳楼梯与台阶由天枢基壳在工作台合成。
- **运动环与晶塔：** 总览页可控制 **11 组运动部件**（3 道旋转奇点环 + 8 座升降晶塔）的**启动／继续运动**与**归位并停止**。运动扫描范围为 **101 × 101**（`±50`），遇到障碍或运动区块卸载时自动暂停。资源采集与物质复制不依赖运动状态。

## 耗电、远程连接与整机搬迁

- **耗电与频道：** 基础待机 **4 AE/t**，占用 **1 频道**。
- **远程接网：** 支持绑定[构序无线枢纽](sequence_array_controller.md)（+**512 AE/t**），或在总览量子槽放入配对缠绕态奇点（+**512 AE/t**，施工期即可取料）。两种连接方式不可同时使用。
- **区块加载：** 服务端开启多方块强加载时自动保持静态与运动范围区块加载。
- **整机搬迁：** 先停止资源采集并结清外部 ME 合成 CPU 订单，点击**回收包裹**并于 **0.25–3 秒**内确认；运动部件会自动安全归位后再封存（详见[折叠建筑与整机搬迁](folded_buildings.md)）。创造模式单方块版本见[单方块奇点天枢](compact_singularity_hub.md)。

## 核心配方

<RecipeFor id="molecularmanipulator:event_horizon_singularity_hub" fallbackText="在 JEI 中查看构筑井配方与研究要求。" />
<RecipeFor id="molecularmanipulator:white_hole_resource_core" fallbackText="在 JEI 中查看构筑井配方与研究要求。" />

## 功能子页

<SubPages icons={true} />
