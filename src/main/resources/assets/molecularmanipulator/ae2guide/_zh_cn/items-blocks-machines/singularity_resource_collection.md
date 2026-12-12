---
navigation:
  parent: items-blocks-machines/event_horizon_singularity_hub.md
  title: "天枢资源采集"
  icon: minecraft:raw_iron
  position: 0
---

# 天枢资源采集

天枢可以同时生产资源列表中的全部物品。默认资源包括粗矿与原木，整合包也可以配置其他资源。

<ItemGrid>
<ItemIcon id="minecraft:raw_iron" />
<ItemIcon id="minecraft:raw_copper" />
<ItemIcon id="minecraft:raw_gold" />
<ItemIcon id="minecraft:oak_log" />
<ItemIcon id="minecraft:spruce_log" />
<ItemIcon id="minecraft:birch_log" />
<ItemIcon id="minecraft:crimson_stem" />
<ItemIcon id="minecraft:warped_stem" />
</ItemGrid>

## 开始采集

1. 建成[视界奇点天枢](event_horizon_singularity_hub.md)，或连接[单方块奇点天枢](compact_singularity_hub.md)。
2. 打开**资源采集**页，查看当前完整资源列表。
3. 为列表中的物品提供 ME 存储空间，点击**开始采集**。
4. 多方块天枢经过 40 tick 的启动延时后开始采集，运动未启动、暂停或归位时照常产出。产物自动进入连接的 ME 网络。

默认每 **20 tick**（约 1 秒）产出列表中**每种资源各 1,000 个**。同一种物品只算一次，不用手动切换目标。点击控制器中的**指南**即可打开本页。

## 可采集的资源

默认可采集粗矿、原木等材料。具体种类、每次产量和间隔以控制器的**资源采集**页为准。服务器可以添加其他资源（例如木板），也可以禁止采集某些物品。禁用的物品不会显示在列表中。

更改采集间隔后会重新计时，不补发之前的产物。采集设置不影响[样品复制](singularity_matter_duplication.md)，每 tick 仍最多复制 1 件。

## 停止与等待

点击**停止采集**即可停止采集产出，运动状态不变。网络离线、结构不完整或存储不足时，设备等待运行条件恢复。产物不会因网络放不下而散落到地面。
