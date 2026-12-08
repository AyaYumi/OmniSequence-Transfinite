---
navigation:
  parent: omnisequence-index.md
  title: "单方块奇点天枢"
  icon: molecularmanipulator:compact_singularity_hub
  position: 1110
item_ids:
- molecularmanipulator:compact_singularity_hub
---

# 单方块奇点天枢

<Row>
<BlockImage id="molecularmanipulator:compact_singularity_hub" scale="4" />
<ItemImage id="ae2:fluix_glass_cable" scale="4" />
</Row>

**单方块奇点天枢**是[视界奇点天枢](event_horizon_singularity_hub.md)的**创造模式／指令专用**单方块版本（`/give @s molecularmanipulator:compact_singularity_hub`），默认没有生存配方，无需搭建多方块即可直接工作。

## 规格与差异

- **一致的产出机制：** 同时提供[天枢资源采集](singularity_resource_collection.md)（跳过多方块 40 tick 启动期，首个 20 tick 即产出）与[天枢物质复制](singularity_matter_duplication.md)，沿用相同的服务端配置、耗能、黑名单与 ME 存储要求。
- **耗电与连接：** 基础待机 **4 AE/t**，占 **1 频道**（六面均可接 ME 电缆，也可在右侧栏绑定[构序无线枢纽](sequence_array_controller.md)，附加 **+512 AE/t**）。
- **无强加载与包裹回收：** 不会自动强加载区块，也不使用多方块折叠回收；正常拆下方块会保留样品、微型黑洞、待交付缓存与无线绑定。

## 排错速查

| 现象 | 原因与处理 |
| --- | --- |
| 显示网络离线 | 检查 ME 供电、1 个空闲频道及电缆／无线枢纽连接。 |
| 离开区块后停产 | 单方块天枢不自强加载区块，请保持所在区块加载。 |
| 采集或复制停滞 | 采集与复制需 ME **物品**存储，产序质另需 ME **流体**存储、微型黑洞与 FE/AE 能源。 |
