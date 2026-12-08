---
navigation:
  parent: omnisequence-index.md
  title: "引力水晶与幽灵物质"
  icon: molecularmanipulator:gravity_crystal
  position: 1120
item_ids:
- molecularmanipulator:gravity_crystal
- molecularmanipulator:ghost_matter
---

# 引力水晶与幽灵物质

<Row>
<ItemImage id="molecularmanipulator:gravity_crystal" scale="5" />
<ItemImage id="molecularmanipulator:ghost_matter" scale="5" />
</Row>

两者均在[构筑井研究](matter_fabrication_research.md)的可选支线**特殊：异态物质学**（前置：Ⅰ阶 AE 基础构筑）中解锁。

## 引力水晶

无需能源，可贴装在地面、墙面或天花板上的定向引力发生器：
- **作用范围：** 以水晶为中心的 **5 × 5 × 5** 立方体，会被实体碰撞方块遮挡。
- **吸引模式（默认）：** 将范围内玩家重力转向水晶贴附面（可沿墙／天花板行走并清零摔落伤害），同时向内拉动生物与掉落物。
- **推离模式：** **空手右键**切换为推离，沿水晶朝向推开玩家、生物与掉落物（可用于搭建升降通道），不旋转玩家重力。
- **红石与豁免：** 输入**红石信号**可关闭力场（亮度由 `10` 降至 `2`）。旁观者与创造飞行玩家不受影响；玩家游泳、骑乘、睡眠、鞘翅滑翔或处于 **Antarchy** 模组主动重力控制期间，水晶会自动让出重力控制。

## 幽灵物质

**幽灵物质**既是制作引力水晶的可复用催化剂（存放在背包或样板总成**催化剂**页时完全安全），也是放进世界后的危险沉积物：
- **危险区域：** 需要下方实体支撑；对周围 **3 × 3 × 3** 范围内生物每 **5 tick 造成 1 点穿透护甲、无击退且无受击僵直的伤害**（实体墙可阻挡，掉落物及创造／旁观玩家免疫）。
- **水抑特性：** 静止水或流动水均可将其含水并抑制伤害与亮度（`7 → 0`）；水退去后危险恢复。
- **清除方式：** 生存模式下不可直接挖掘。破坏下方支撑方块会使其碎裂（**不掉落物品**），并留下持续 **60 秒**（1,200 tick）的残留危险雾气，期间仍可用水压制直至消散。

## 构筑配方

将 1 份幽灵物质放入同井任意[样板总成](matter_fabrication_pattern_assembly.md)的**催化剂**页，即可在不消耗它的前提下批量构筑引力水晶。

<RecipeFor id="molecularmanipulator:ghost_matter" />
<RecipeFor id="molecularmanipulator:gravity_crystal" />
