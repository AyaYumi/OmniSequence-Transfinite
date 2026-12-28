---
navigation:
  parent: omnisequence-index.md
  title: "模拟灯笼"
  icon: molecularmanipulator:simulation_lantern
  position: 1215
item_ids:
- molecularmanipulator:simulation_lantern
---

# 模拟灯笼

<Row>
<ItemImage id="molecularmanipulator:simulation_lantern" scale="6" />
<BlockImage id="molecularmanipulator:simulation_lantern" scale="4" />
</Row>

**模拟灯笼**无需燃料或 AE 能源，既可照明，又能开启个人**模拟**状态，用于采收永不退化的[无瑕星髓母岩](star_marrow_crystals.md)以及进入**离讯之境**维度。

## 默认键位与操作

| 操作 | 默认按键 | 说明 |
| --- | --- | --- |
| 点亮 / 熄灭 | **B** | 优先操作手中灯笼（空手时操作准心所指的地面灯笼）；熄灭亮灯立即退出模拟。 |
| 进入模拟 | 长按 **G**（约 1 秒 / 20 tick）后松开 | 须手持已点亮的灯笼且未浸水。 |
| 放到地上 | **V** | 放置到有顶面支撑的方块上（普通右键不会放置）。 |
| 拾回灯笼 | 空手右键 | 从地面拿回已放置的灯笼。 |
| 切换副手 | **F** | 模拟期间允许换手以便主手握镐。 |

- **照明与绿色网格：** 手持与地面亮灯的照明半径均为 **10 格**；走出所有模拟灯笼光区后，暗处浮现绿色线框与网格。
- **物品栏锁定与退出条件：** 模拟期间手中的灯笼无法丢弃、滚轮切走或移入容器（按 **V** 放下或 **F** 换手）。手持亮灯进水、地面灯进水含水、死亡、下线或切换维度均会退出模拟。

## 获取无瑕星髓母岩

<Row>
<ItemImage id="molecularmanipulator:flawed_star_marrow_parent_rock" scale="4" />
<ItemImage id="molecularmanipulator:simulation_lantern" scale="4" />
<ItemImage id="molecularmanipulator:flawless_star_marrow_parent_rock" scale="4" />
</Row>

1. 点亮灯笼（**B**），长按 **G** 约 1 秒进入模拟，按 **F** 移到副手或按 **V** 放在地上。
2. **玩家亲自用镐挖下微瑕星髓母岩**（创造中键取块亦有效；自动挖掘机／假人无效）。
3. 掉落物永久转化为不会退化的**无瑕星髓母岩**（只要处于模拟状态，在 10 格光区外同样生效）。

## 前往离讯之境

**离讯之境**是适合搭建[星海解算主楼](star_sea_calculation_mainframe.md)的持久虚空维度。初次抵达时仅在 `(0, 64, 0)` 生成 **1 块基岩**，建议携带搭台方块。

1. 进入模拟后按 **V** 放下灯笼，走出**所有亮着模拟灯笼的 10 格光区**（含其他玩家手中的亮灯）并保持模拟开启。
2. 跳入当前维度底部虚空（`Y < 最低建筑高度 - 32`），会在受到虚空伤害前安全传送至离讯之境并结束模拟。
3. **维度规则：** 永恒午夜且无天气；维度本地时间每随机 **5–15 秒**（100–300 全局 tick）在 **0.5 倍速**与 **2 倍速**间切换，同时影响该维度内的玩家、生物与机器。

## 返回原维度

在离讯之境跳入虚空，降至 **`Y < -96`** 时会触发**信号断连**。无需灯笼或模拟状态，你会在受到虚空伤害前带着物品返回原维度，优先落在跳下前最后站稳的位置附近。若找不到安全落点或没有返程记录，则尝试返回主世界出生点附近。

## 配方

<RecipeFor id="molecularmanipulator:simulation_lantern" fallbackText="在 JEI 中查看模拟灯笼配方。" />
