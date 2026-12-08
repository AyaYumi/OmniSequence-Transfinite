---
navigation:
  parent: omnisequence-index.md
  title: "星讯存储"
  icon: molecularmanipulator:star_signal_storage_cell
  position: 1220
item_ids:
- molecularmanipulator:star_signal_storage_component
- molecularmanipulator:star_signal_storage_cell
- molecularmanipulator:creative_star_signal_disk
---

# 星讯存储

<Row>
<ItemImage id="molecularmanipulator:star_signal_storage_component" scale="5" />
<ItemImage id="molecularmanipulator:star_signal_storage_cell" scale="5" />
<ItemImage id="molecularmanipulator:creative_star_signal_disk" scale="5" />
</Row>

从左到右：**星讯存储组件**、**星讯存储元件**与**创造星讯磁盘**。

**星讯流**是以 **bit** 计量的专用 ME 资源类型（每存储字节 8 bit）。与其他专用 [AE2 存储元件](ae2:items-blocks-machines/storage_cells.md)一样，普通物品或流体存储元件无法存放星讯流。

## 存储规格

| 物品 | 容量 | 类型数 | 待机耗电 | 获取方式 |
| --- | --- | ---: | ---: | --- |
| **星讯存储元件** | **256 MiB**（净容 `2,147,483,640` bit） | 1 | `0.5 AE/t` | 生存工作台由组件合成 |
| **创造星讯磁盘** | 无限（终端显示约 `2.1G`） | 1 | `0 AE/t` | 仅创造模式／指令 |

- **用途：** 插入与[星海解算主楼](star_sea_calculation_mainframe.md)、[星算引擎](star_computation_engine.md)（超频消耗）及[物质构筑井样板总成](matter_fabrication_pattern_assembly.md)（星讯诱导结晶）相连的 ME 驱动器或 ME 箱中。
- **终端显示：** 若终端看不到已存入的星讯流，请在终端左侧工具栏的**配置可见类型**中启用**星讯流**。

## 配方

**星讯存储组件**在完成**Ⅱ阶：星髓材料工程**后于[物质构筑井](matter_fabrication_well.md)加工（制作组件与元件本身均不需要星讯）：

<RecipeFor id="molecularmanipulator:star_signal_storage_component" />
<RecipeFor id="molecularmanipulator:star_signal_storage_cell" />
