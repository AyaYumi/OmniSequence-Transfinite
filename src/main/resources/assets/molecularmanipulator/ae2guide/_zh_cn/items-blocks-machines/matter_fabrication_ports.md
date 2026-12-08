---
navigation:
  parent: items-blocks-machines/matter_fabrication_well.md
  title: "构筑井输入输出口"
  icon: molecularmanipulator:matter_fabrication_item_input
  position: 1
item_ids:
- molecularmanipulator:matter_fabrication_item_input
- molecularmanipulator:matter_fabrication_item_output
- molecularmanipulator:matter_fabrication_fluid_input
- molecularmanipulator:matter_fabrication_fluid_output
---

# 构筑井输入输出口

<Row>
<BlockImage id="molecularmanipulator:matter_fabrication_item_input" scale="4" />
<BlockImage id="molecularmanipulator:matter_fabrication_item_output" scale="4" />
<BlockImage id="molecularmanipulator:matter_fabrication_fluid_input" scale="4" />
<BlockImage id="molecularmanipulator:matter_fabrication_fluid_output" scale="4" />
</Row>

从左到右依次为：**物品输入口**、**物品输出口**、**流体输入口**、**流体输出口**。四类端口均可直接制作（无需前置研究），用于为已成型的[物质构筑井](matter_fabrication_well.md)提供手动或管道交互。

## 安装与服务位规则

- **44 个共享服务位：** 端口与[样板总成](matter_fabrication_pattern_assembly.md)共用构筑井的 44 个指定外壳位。手持端口时青色为可装位置、橙色为已占用位置，须直接替换对应外壳。
- **同类端口仅首个生效：** 控制器每种类型仅绑定**一个活动端口**（按服务位扫描顺序取首个），同类重复安装不会叠加。
- **配方限制：** 手动加工要求配方涉及的所有输入与输出类型均安装对应端口；涉及通用 AE 资源（如星讯流）或共享催化剂的配方必须使用[样板总成](matter_fabrication_pattern_assembly.md)。

## 缓存容量与交互方式

| 接口类型 | 缓存容量 | 外部管道能力 |
| --- | --- | --- |
| 物品输入口 | 16 格物品槽（4 × 4） | 仅可输入（`IItemHandler`） |
| 物品输出口 | 16 格物品槽（4 × 4） | 仅可抽出 + 可选自动输出 |
| 流体输入口 | 4 独立流体罐 × **2,147,483,647 mB** | 仅可注入（优先合并至同类储罐） |
| 流体输出口 | 4 独立流体罐 × **2,147,483,647 mB** | 仅可抽出 + 可选自动输出 |

- **流体罐手动操作：**
  - **左键**流体罐：按端口类型单向操作（输入口倒入，输出口装出）。
  - **右键**流体罐：输入口与输出口均支持**双向存取**——持装液容器倒入、持空容器装出（每次 1 个容器，即使创造模式也执行实际容器交换，且要求背包能放下交换后的容器）。
- **全部退回 AE（输入口）：** 将接口缓存退回控制器相连 ME 网络，放不下的保留。
- **自动输出（输出口）：** 默认关闭且六方向全关。启用**自动输出**并多选目标世界方向后，每 **5 tick** 向相邻容器输出（不强加载未加载邻块）。
- **远程连接侧栏：** 统一管理所属井控制器的[构序无线枢纽](sequence_array_controller.md)绑定，不为端口单独建链。
- **状态保留：** 缓存非空时正常破坏、使用 AE 拆卸或整机折叠打包均可保留缓存与输出方向设置。

## 合成配方

<RecipeFor id="molecularmanipulator:matter_fabrication_item_input" />
<RecipeFor id="molecularmanipulator:matter_fabrication_item_output" />
<RecipeFor id="molecularmanipulator:matter_fabrication_fluid_input" />
<RecipeFor id="molecularmanipulator:matter_fabrication_fluid_output" />

## 排错速查

| 现象 | 原因与处理 |
| --- | --- |
| 接口显示未连接 | 确认构筑井已成型在线、接口替换的是青色高亮外壳位，且未与同类型接口重复安装。 |
| 投入原料后不加工 | 检查对应研究是否解锁、物品输入口内是否混入无关残留物品、供电及输出口空间是否足够。 |
| 自动输出无动作 | 确认开启**自动输出**、勾选了朝向目标容器的方向，且相邻容器能接收该物品／流体。 |
