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

[视界奇点天枢](event_horizon_singularity_hub.md)与[单方块奇点天枢](compact_singularity_hub.md)的**资源采集**页可一键**同时产出服务端配置名单中的全部物品**，直接送入 [ME 存储](ae2:ae2-mechanics/import-export-storage.md)。无需样品、微型黑洞或奇点序质。

## 默认参数与运行规则

- **默认标签范围：** `#c:raw_ores`、`#c:raw_materials`、`#minecraft:raw_ores`、`#minecraft:logs`、`#c:logs`。服务端合并去重后按精确物品 ID、标签、模组命名空间及注册 ID 正则黑名单排除物品。
- **默认产量：** 每 **20 tick**（20 TPS 下约 1 秒）产出列表中**每种资源各 1,000 个**。
- **启动延迟：**
  - **多方块天枢：** 点击开始后先经历 **40 tick** 启动期，再等待首个 20 tick 周期（共计 **60 tick** 产出首批）。运动未开启、暂停或归位均可正常采集。
  - **单方块天枢：** 跳过 40 tick 启动期，首个周期 **20 tick** 即产出。
- **全量空间校验：** 每轮先模拟插入列表中的所有资源；只要**任意一种**物品在 ME 中无空间或被过滤拒收，整轮都会暂停等待。
- **独立运行：** 启停采集不影响运动动画或[天枢物质复制](singularity_matter_duplication.md)；离线或暂停期间不补产。

## 排错速查

| 现象 | 原因与处理 |
| --- | --- |
| 资源列表为空 | 检查服务端 `singularity_collection.item_tags` 和采集黑名单。 |
| 显示采集中却无产出 | 等待多方块 40 tick 启动期结束，并确认 ME 存储对列表中的**所有**物品均有空间。 |
| 重启或修复后停止 | 确认结构成型、区块加载与 ME 在线，若显示停止请重新点击**开始采集**。 |
