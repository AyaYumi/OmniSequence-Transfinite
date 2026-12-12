---
navigation:
  parent: items-blocks-machines/event_horizon_singularity_hub.md
  title: "天枢资源采集"
  icon: minecraft:raw_iron
  position: 0
---

# 天枢资源采集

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

在[视界奇点天枢](event_horizon_singularity_hub.md)或[单方块奇点天枢](compact_singularity_hub.md)的**资源采集**页点击**开始采集**。天枢会同时生产列表里的所有物品，直接存入 [ME 网络](ae2:ae2-mechanics/import-export-storage.md)。采集不需要样品、微型黑洞或奇点序质。

## 默认参数与运行规则

- **可采集物品：** 默认包括粗矿、原木等材料。服务器可以调整种类，具体以采集页的列表为准。同一种物品只算一次。
- **默认产量：** 每 **20 tick**（20 TPS 下约 1 秒）产出列表中**每种资源各 1,000 个**。
- **启动延迟：**
  - **多方块天枢：** 点击开始后先经历 **40 tick** 启动期，再等待首个 20 tick 周期（共计 **60 tick** 产出首批）。运动未开启、暂停或归位均可正常采集。
  - **单方块天枢：** 跳过 40 tick 启动期，首个周期 **20 tick** 即产出。
- **存储空间：** ME 必须能收下整批资源。只要有一种物品放不下或被存储过滤器拦住，整批采集就会暂停。
- **独立运行：** 启停采集不影响运动动画或[天枢物质复制](singularity_matter_duplication.md)；离线或暂停期间不补产。

## 排错速查

| 现象 | 原因与处理 |
| --- | --- |
| 资源列表为空 | 请服主确认服务器允许采集的物品在整合包中存在，且没有被禁止采集。 |
| 显示采集中却无产出 | 等待多方块 40 tick 启动期结束，并确认 ME 存储对列表中的**所有**物品均有空间。 |
| 重启或修复后停止 | 确认结构成型、区块加载与 ME 在线，若显示停止请重新点击**开始采集**。 |
