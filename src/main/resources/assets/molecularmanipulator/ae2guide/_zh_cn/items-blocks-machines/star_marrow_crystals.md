---
navigation:
  parent: omnisequence-index.md
  title: "星髓晶体、晶核与晶种"
  icon: molecularmanipulator:star_marrow_crystal
  position: 1210
item_ids:
- molecularmanipulator:primordial_crystal_core
- molecularmanipulator:star_marrow_seed
- molecularmanipulator:star_marrow_crystal
- molecularmanipulator:star_marrow_crystal_block
- molecularmanipulator:star_marrow_crystal_dust
- molecularmanipulator:star_marrow_alloy_ingot
- molecularmanipulator:star_chart_circuit_board
- molecularmanipulator:star_chart_processor
- molecularmanipulator:star_marrow_crystal_bud_small
- molecularmanipulator:star_marrow_crystal_bud_medium
- molecularmanipulator:star_marrow_crystal_bud_large
- molecularmanipulator:star_marrow_crystal_cluster
- molecularmanipulator:heavily_damaged_star_marrow_parent_rock
- molecularmanipulator:damaged_star_marrow_parent_rock
- molecularmanipulator:flawed_star_marrow_parent_rock
- molecularmanipulator:flawless_star_marrow_parent_rock
---

# 星髓晶体、晶核与晶种

<Row>
<ItemImage id="molecularmanipulator:primordial_crystal_core" scale="5" />
<ItemImage id="molecularmanipulator:star_marrow_seed" scale="5" />
<BlockImage id="molecularmanipulator:flawed_star_marrow_parent_rock" scale="4" />
<ItemImage id="molecularmanipulator:star_marrow_crystal" scale="5" />
</Row>

**星髓晶体**通过类比[赛特斯石英母岩](ae2:items-blocks-machines/budding_certus.md)的方式在星髓母岩上培育，再经[物质构筑井](matter_fabrication_well.md)加工成驱动星算引擎与星讯体系的五种核心材料。

## 1. 末地坐标遗迹与双生奇点观测环

先合成**原初晶核**：

<RecipeFor id="molecularmanipulator:primordial_crystal_core" />

1. 前往末地主岛南侧 **`X 0, Z 224`** 附近的坐标遗迹，按顺序记下三枚**古老坐标刻石**符号（同一世界种子固定不变）。
2. 将**末影珍珠**（可复用）放入**坐标跃迁盘**插槽，空手右键三个坐标按键调至对应符号，站上台面空手右键中心传送至**双生奇点观测环**（新实验室着陆高度 **Y 189**）。
3. 向**供电台**接入 **16 AE/t**（占 0 频道）或等效 **FE**。
4. 手持 **1–64 个原初晶核**右键**输入托架**，再空手右键输入托架或供电台启动。通电 **160 tick（8 秒）**后（整叠与单个耗时相同），空手右键**输出托架**收取 1:1 产出的**星髓晶种**。（仅限手动存取；按住 Shift 空手右键输入托架可取回未开工晶核。）

## 2. 转化母岩与晶体培育

手持**星髓晶种**右键 ExtendedAE 的恩特罗化福鲁伊克斯母岩，每次消耗 1 颗晶种推进一级：

`完全 → 多半 → 半 → 几乎未恩特罗化福鲁伊克斯母岩 → 重损星髓母岩 → 破损 → 微瑕星髓母岩`

<Row>
<BlockImage id="molecularmanipulator:star_marrow_crystal_bud_small" scale="4" />
<BlockImage id="molecularmanipulator:star_marrow_crystal_bud_medium" scale="4" />
<BlockImage id="molecularmanipulator:star_marrow_crystal_bud_large" scale="4" />
<BlockImage id="molecularmanipulator:star_marrow_crystal_cluster" scale="4" />
</Row>

- **生长与采集：** 六个开放面（空气或水源）均可长出小／中／大晶芽并成熟为晶簇；挖掘晶簇掉落 **3 个星髓晶体**（受时运加成；精准采集掉落晶簇本身）。
- **退化与无瑕母岩：** 每次长芽或进阶生长，微瑕、破损与重损母岩均有 **1/12** 概率降级直至变为不再长芽的**星髓晶体块**。**无瑕星髓母岩**永不退化——通过[模拟灯笼](simulation_lantern.md)进入模拟并亲手挖下微瑕母岩即可获得。

<RecipeFor id="molecularmanipulator:star_marrow_crystal_block" />

## 3. 井内星髓材料与星讯诱导结晶

完成[构筑井研究](matter_fabrication_research.md)中的**Ⅱ阶：星髓材料工程**即可解锁全部五种星髓材料（以及量子与终末星位锚，基础耗时均为 400 tick / 20 秒）：

<RecipeFor id="molecularmanipulator:star_chart_circuit_board" />
<RecipeFor id="molecularmanipulator:star_chart_processor" />
<RecipeFor id="molecularmanipulator:star_marrow_crystal_dust" />
<RecipeFor id="molecularmanipulator:star_marrow_alloy_ingot" />
<RecipeFor id="molecularmanipulator:star_signal_storage_component" />

### 可选支线：星讯诱导结晶

完成**Ⅱ阶：星讯诱导结晶**后，在[样板总成](matter_fabrication_pattern_assembly.md)的**催化剂**页放入 **1 块无瑕星髓母岩**（不消耗），消耗 **8,000 mB 水** + **1,024 bit [星讯流](star_signal_flow.md)** 即可批量产出 **64 个星髓晶体**（基础 400 tick、512 AE/t）。

<RecipeFor id="molecularmanipulator:star_marrow_crystal" />
