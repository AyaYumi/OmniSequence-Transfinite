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

[视界奇点天枢](event_horizon_singularity_hub.md)与[单方块奇点天枢](compact_singularity_hub.md)的**物质复制**分为两个独立阶段：用[微型黑洞](black_and_white_holes.md)与能源生产**奇点序质**流体存入 ME，再消耗已存序质复制非黑名单样品物品。

![能源和黑洞生产序质，ME 流体库存保存序质，样品复制品进入 ME 物品库存](../assets/diagrams/singularity-copy-zh_cn.png)

## 阶段一：生产奇点序质

在**奇点序质生成槽**放入最多 **64 个微型黑洞**（不消耗）并配备 ME **流体存储**：
- **默认产量：** 每个黑洞每 **20 tick** 产 **20 mB**（64 个黑洞满速 **1,280 mB / 20 tick**）。只要有黑洞、能源和流体空间即自动产液（与资源采集完全独立）。
- **能源优先级（默认 `["fe", "ae"]`）：**
  - **FE：** **1,000 FE / mB**（从主控相邻六面抽取，单黑洞满额一轮 `20,000 FE`）。
  - **AE：** **256 AE / mB**（从相连 ME 网络抽取，单黑洞满额一轮 `5,120 AE`）。
  - **单轮严格不混用：** 只要优先能源能抽到任何非零电量（即使不足 1 mB 所需），本轮也不会切用备选能源补足。

## 阶段二：复制样品物品

在**复制样品槽**放入 1 件目标物品并配备 ME **物品存储**：
- **消耗与速度：** 每复制 1 件消耗 **1,000 mB**（1 桶）已存奇点序质，上限 **1 件/tick**（直接消耗库存流体，不重复收取产液能耗）。
- **数据组件：** 原样品保留。`block_nbt_items = true` 默认禁止复制带有自定义名称、附魔、存储数据等组件变更的样品。服务端关闭该开关后，复制品会保留这些组件。
- **黑名单：** 服务端可按精确物品 ID、物品标签、模组命名空间或注册 ID 正则禁止复制。被拦截的样品可取回，不扣序质。产液和资源采集照常运行。
- **防吞机制：** 网络短暂满容时，已完成复制品与待退序质安全暂存并自动重试交付。

## 排错速查

| 现象 | 原因与处理 |
| --- | --- |
| 有物品存储却没有序质 | 必须配备 ME **流体存储**（普通物品存储盘无法存流体）。 |
| FE 不足但充足的 AE 没接管 | 单轮不混用能源；补足 FE、断开弱 FE 线缆让 AE 接管，或修改服务端 `energy_priority`。 |
| 序质库存一直不涨 | 先取出样品测试，可能是复制消耗速度大于当前产液速度。 |
| 放了样品不出复制品 | 确认已存至少 **1,000 mB** 序质且 ME 物品空间充足，再检查样品的数据组件和服务端复制黑名单。 |
