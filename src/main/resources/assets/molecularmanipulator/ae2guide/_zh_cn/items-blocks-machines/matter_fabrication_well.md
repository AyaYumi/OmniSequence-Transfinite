---
navigation:
  parent: omnisequence-index.md
  title: "物质构筑井"
  icon: molecularmanipulator:matter_fabrication_controller
  position: 900
item_ids:
- molecularmanipulator:matter_fabrication_controller
- molecularmanipulator:matter_fabrication_casing
- molecularmanipulator:matter_fabrication_glass
- molecularmanipulator:matter_fabrication_coil
- molecularmanipulator:matter_fabrication_stabilizer
- molecularmanipulator:matter_fabrication_core
---

# 物质构筑井

<ItemGrid>
<ItemIcon id="molecularmanipulator:matter_fabrication_controller" />
<ItemIcon id="molecularmanipulator:matter_fabrication_casing" />
<ItemIcon id="molecularmanipulator:matter_fabrication_glass" />
<ItemIcon id="molecularmanipulator:matter_fabrication_coil" />
<ItemIcon id="molecularmanipulator:matter_fabrication_stabilizer" />
<ItemIcon id="molecularmanipulator:matter_fabrication_core" />
</ItemGrid>

**物质构筑井**是万象构序的核心起步多方块。它既按单座井独立推进[构筑井研究](matter_fabrication_research.md)以解锁科技配方，又可通过[输入输出口](matter_fabrication_ports.md)或[样板总成](matter_fabrication_pattern_assembly.md)接入 [ME 网络](ae2:ae2-mechanics/me-network-connections.md)批量构筑高级材料。

## 结构与服务位

- **尺寸：** 占地 **41 × 41**，高 **27 格**（控制器位于局部 Y + 2、中心前方 15 格）。
- **内部净空：** 中央构筑场必须保持留空。完整建材清单可在 JEI 结构分类中查看。
- **一键搭建：** 放置控制器后开启**投影**检查冲突，点击**一键搭建**（每 tick 至多安放 **64 格**，优先取背包、不足再取相连 ME 存储）。也可通过[空间折叠装配器](folded_buildings.md)直接下单完整建筑包。
- **44 个服务位：** 手持[输入输出口](matter_fabrication_ports.md)或[样板总成](matter_fabrication_pattern_assembly.md)时，可用外壳位高亮为青色、已占用位为橙色——包括前方台阶 **24 格**与中央平台四周各 5 格共 **20 格**。必须替换指定外壳，摆在建筑外部无法接入。

## 电力、频道与远程连接

- **频道：** 整座井仅由控制器占用 **1 个 AE2 频道**；样板总成占 **0 频道**，成型后自动桥接至控制器节点。
- **待机耗电：** 基础 **16 AE/t**；研究与材料构筑期间另收对应功率，供电充足时两者可同时运行。
- **无线与量子连接：**
  - **远程连接侧栏：** 绑定同队[构序无线枢纽](sequence_array_controller.md)（控制器节点附加 **+512 AE/t**；端口与总成共用控制器绑定）。
  - **量子槽：** 放入配对缠绕态奇点连接已供电的 [AE2 量子桥](ae2:items-blocks-machines/quantum_bridge.md)（附加 **+512 AE/t**，未成型时即可取用施工建材）。
- **区块加载：** 服务端开启多方块强加载时，成型或施工期间自动保持结构区块加载。

## 特效与整机搬迁

- **特效档位：** 控制器内可独立设置 `0` 关、`1` 精简、`2` 完整，不影响产量；**Shift 点击**恢复沿用观看者的客户端默认。
- **整机搬迁：** 先结清所在 ME 网络的外部合成 CPU 订单，再点击**回收包裹**并于 **3 秒内**二次确认，可将整座井连同研究进度、排队任务、接口、总成、样板、催化剂及无线绑定一并封入[折叠建筑包裹](folded_buildings.md)。普通拆下控制器也会保留研究、在研任务与无线绑定。

## 控制器配方

控制器、基础结构件与手动输入输出口均无需前置研究即可制作。

<RecipeFor id="molecularmanipulator:matter_fabrication_controller" />

## 排错速查

| 现象 | 原因与处理 |
| --- | --- |
| 自动施工停住 | 查看缺料提示、清除红色冲突方块、确认世界高度余量（控制器下 2 格至上 24 格）并保持区块加载。 |
| 结构不完整 | 点击**检测**定位缺块；确认接口与总成替换的是青色高亮外壳位。 |
| 网络离线或供电不足 | 核对电缆／无线绑定／量子奇点连接，确认有 1 个空闲频道及充足 ME 能源。 |
| 加工不启动 | 检查对应研究是否在本井完成、原料与共享催化剂是否齐全、输出空间是否足够。 |

## 相关页面

- [构筑井研究与深度研究](matter_fabrication_research.md)
- [构筑井输入输出口](matter_fabrication_ports.md)
- [物质构筑井样板总成](matter_fabrication_pattern_assembly.md)
