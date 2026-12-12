---
navigation:
  parent: items-blocks-machines/event_horizon_singularity_hub.md
  title: "天枢物质复制"
  icon: molecularmanipulator:singularity_sequence_matter_bucket
  position: 1
item_ids:
- molecularmanipulator:singularity_sequence_matter_bucket
---

# 天枢物质复制

<Row>
<ItemImage id="molecularmanipulator:black_hole" scale="5" />
<ItemImage id="molecularmanipulator:singularity_sequence_matter_bucket" scale="5" />
<ItemImage id="minecraft:diamond" scale="5" />
</Row>

在[视界奇点天枢](event_horizon_singularity_hub.md)或[单方块奇点天枢](compact_singularity_hub.md)中放入[微型黑洞](black_and_white_holes.md)并供电，天枢就会生产**奇点序质**并存入 ME 网络。把要复制的物品放进样品槽，天枢就会用存好的序质复制它。

![能源和黑洞生产序质，ME 流体库存保存序质，样品复制品进入 ME 物品库存](../assets/diagrams/singularity-copy-zh_cn.png)

## 阶段一：生产奇点序质

在**奇点序质生成槽**放入最多 **64 个微型黑洞**（不消耗）并配备 ME **流体存储**：
- **默认产量：** 每个黑洞每 **20 tick** 产 **20 mB**（64 个黑洞满速 **1,280 mB / 20 tick**）。只要有黑洞、能源和流体空间即自动产液（与资源采集完全独立）。
- **供电顺序：** 默认先用 FE，再用 AE。
  - **FE：** **1,000 FE / mB**（从主控相邻六面抽取，单黑洞满额一轮 `20,000 FE`）。
  - **AE：** **256 AE / mB**（从相连 ME 网络抽取，单黑洞满额一轮 `5,120 AE`）。
  - **单轮严格不混用：** 只要优先能源能抽到任何非零电量（即使不足 1 mB 所需），本轮也不会切用备选能源补足。

## 阶段二：复制样品物品

在**复制样品槽**放入 1 件目标物品并配备 ME **物品存储**：
- **消耗与速度：** 每复制 1 件消耗 **1,000 mB**（1 桶）已存奇点序质，上限 **1 件/tick**（直接消耗库存流体，不重复收取产液能耗）。
- **样品限制：** 原件留在样品槽。默认不能复制改过名、附过魔或存有额外数据的物品。如果服务器允许复制，这些信息也会保留。
- **禁用物品：** 服务器可以禁止复制指定物品。样品仍可取出，不消耗序质，也不影响序质生产和资源采集。
- **存储已满：** 天枢会先保管复制品和需要退回的序质，等 ME 有空间后再送回。

## 排错速查

| 现象 | 原因与处理 |
| --- | --- |
| 有物品存储却没有序质 | 必须配备 ME **流体存储**（普通物品存储盘无法存流体）。 |
| FE 不足，机器也没用 AE | 每轮只用一种能源。补足 FE，或断开 FE 线缆改用 AE。服主也可以调整供电顺序。 |
| 序质库存一直不涨 | 先取出样品测试，可能是复制消耗速度大于当前产液速度。 |
| 放了样品却没有复制品 | 确认 ME 中有至少 **1,000 mB** 序质和足够的物品存储空间，再确认服务器允许复制这件样品。 |
