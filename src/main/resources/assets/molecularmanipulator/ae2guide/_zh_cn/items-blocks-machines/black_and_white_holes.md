---
navigation:
  parent: omnisequence-index.md
  title: "微型黑洞与微型白洞"
  icon: molecularmanipulator:black_hole
  position: 1110
item_ids:
- molecularmanipulator:black_hole
- molecularmanipulator:white_hole
- molecularmanipulator:miniature_supernova
---

# 微型黑洞与微型白洞

<Row>
<ItemImage id="molecularmanipulator:black_hole" scale="6" />
<ItemImage id="molecularmanipulator:white_hole" scale="6" />
<ItemImage id="molecularmanipulator:miniature_supernova" scale="6" />
</Row>

从左到右：**微型黑洞**（吸取入口，亮度 4）、**微型白洞**（传送出口，亮度 15）与**微型超新星**（不可放置的终局合成材料，用于[视界奇点天枢](event_horizon_singularity_hub.md)与白洞资源核心）。

微型黑洞与白洞在**Ⅳ阶：视界物质工程**解锁，微型超新星在**Ⅴ阶：恒星核心工程**解锁。微型黑洞还可放入天枢槽位生产奇点序质（见[天枢物质复制](singularity_matter_duplication.md)）。

## 传送与区块机制

- **队伍绑定：** 黑洞和白洞都归放置者的 FTB 队伍所有。未安装 FTB Teams 时归放置者本人所有。换队后需要重新放置。
- **牵引与捕获：** 只要同维度存在已加载的同队**微型白洞**，**微型黑洞**就会牵引周围 **24 × 24 × 24**（半径 **12 格**）内的所有非玩家实体（掉落物、生物等），在距中心 **1.35 格**内将其传送至**最近**同队白洞上方 **0.85 格**并给予轻微上抛速度（实体真实转移而非复制）。**玩家不会被吸取或传送。**
- **区块加载：** **微型白洞始终保持所在区块加载**，不受服务器自动加载设置影响。微型黑洞不会自动加载区块，只有在区块已加载时才能吸取物体。
- **零功耗无线缆：** 无需 ME 或电力；传送生物时注意在白洞上方留出安全落点与围栏。

## 配方

三者均在[物质构筑井](matter_fabrication_well.md)加工（基础 400 tick / 20 秒、4,096 AE/t；因使用通用 AE 输入，必须通过[样板总成](matter_fabrication_pattern_assembly.md)制作）。

<RecipeFor id="molecularmanipulator:black_hole" fallbackText="在 JEI 中查看构筑井配方与研究要求。" />
<RecipeFor id="molecularmanipulator:white_hole" fallbackText="在 JEI 中查看构筑井配方与研究要求。" />
<RecipeFor id="molecularmanipulator:miniature_supernova" fallbackText="在 JEI 中查看构筑井配方与研究要求。" />

## 排错速查

| 现象 | 原因与处理 |
| --- | --- |
| 黑洞不吸取实体 | 确认同维度存在同队白洞且黑洞区块已加载；更换 FTB 队伍后须重新放置。 |
| 传送到了另一个白洞 | 黑洞始终自动选择**最近**的同队白洞，调整出口距离即可。 |
