---
navigation:
  parent: omnisequence-index.md
  title: "万物演算核心"
  icon: molecularmanipulator:omni_computation_controller
  position: 1020
item_ids:
- molecularmanipulator:omni_computation_controller
- molecularmanipulator:omni_computation_casing
- molecularmanipulator:omni_computation_glass
- molecularmanipulator:infinite_parallel_matrix
- molecularmanipulator:infinite_crafting_storage
- molecularmanipulator:universal_pattern_matrix
- molecularmanipulator:computation_data_entangler
- molecularmanipulator:computation_energy_stabilizer
- molecularmanipulator:computation_output_node
- molecularmanipulator:computation_crystal_pylon
---

# 万物演算核心

万物演算核心是一座大型合成 CPU。你在终端下单，它负责给机器分配材料、等待加工、收回成品。一座核心可以同时接多张单，不需要先升级星算引擎。

<Row>
<ItemImage id="ae2:crafting_terminal" scale="4" />
<BlockImage id="molecularmanipulator:omni_computation_controller" scale="4" />
<BlockImage id="molecularmanipulator:molecular_manipulator" scale="4" />
</Row>

从左到右是下单用的终端、管理订单的核心和实际制作的重写设备。编码样板放在构序阵列、重写设备或样板供应器中，原料和成品存入 ME。

![终端下单，CPU 安排步骤，原料从 ME 交给有样板的制作机器，成品返回 ME](../assets/diagrams/me-crafting-zh_cn.png)

建筑尺寸请用控制器投影确认。

## 准备

- 在[构筑井](matter_fabrication_research.md)完成一轮**Ⅲ阶：演算架构**，制作控制器和结构部件。部分结构材料还来自“构序工程”路线，按井内研究要求备齐。制作这条路线需要 ExtendedAE 和 AdvancedAE 的材料。
- 留出 **65 × 65 格、高 35 格**的空间。面向控制器正面时，向左右各留 **32 格**、上下各 **17 格**、前方 **22 格**、后方 **42 格**；放置后用投影核对。
- 一个有物品存储和终端的 ME 网络，至少一份可用配方及实际制作它的设备。
- 足够的 ME 电力和 **1 个空闲频道**。频道是网络留给设备的连接名额；核心默认基础待机耗电为 **8192 AE/t**，制作还需要额外能源。

下列是结构部件。在 JEI 结构页查齐数量，再按投影标出的位置搭建。

<ItemGrid>
<ItemIcon id="molecularmanipulator:omni_computation_controller" />
<ItemIcon id="molecularmanipulator:omni_computation_casing" />
<ItemIcon id="molecularmanipulator:omni_computation_glass" />
<ItemIcon id="molecularmanipulator:infinite_parallel_matrix" />
<ItemIcon id="molecularmanipulator:infinite_crafting_storage" />
<ItemIcon id="molecularmanipulator:universal_pattern_matrix" />
<ItemIcon id="molecularmanipulator:computation_data_entangler" />
<ItemIcon id="molecularmanipulator:computation_energy_stabilizer" />
<ItemIcon id="molecularmanipulator:computation_output_node" />
<ItemIcon id="molecularmanipulator:computation_crystal_pylon" />
</ItemGrid>

<RecipeFor id="molecularmanipulator:omni_computation_controller" fallbackText="在 JEI 中查看控制器的构筑井配方与结构材料清单。" />

## 搭建并试接订单

1. 放置控制器，打开界面并开启**投影**。先清理冲突，确认建筑不会超出世界高度。
2. 按 JEI 清单准备材料，放进背包或接到控制器的 ME 网络。点击**一键搭建**，材料先取背包，再取 ME。
3. 等待施工完成，确认结构成型并且联网。把终端、ME 存储和实际制作设备接到**同一网络**。
4. 在重写设备或构序阵列的主库中准备“橡木原木 → 橡木木板”样板，向 ME 存入至少 **4 个原木**。
5. 从终端请求 **16 个木板**，在合成确认页选择万物演算核心作为 CPU 并确认。
6. 从 AE2 合成状态界面看订单，完成后在 ME 取出成品。不要把材料或样板往 CPU 里塞。

## 成功标志

- 合成确认界面能选择这台核心。
- 订单开始、完成，木板回到 ME；负责实际制作的设备也在同网络。
- 接入符合等级的星算引擎后，可接单能力随之提高。

### 制作能力与订单上限

**合成存储**是处理订单所需的工作空间，不是 ME 物品存储容量。**配方并行量**表示订单中可同时推进的制作量；同时接多少个独立订单是另一件事。

| 同网络星算引擎状态 | 核心的接单与工作上限 |
| --- | --- |
| 没有在线有效引擎（L0） | 全部订单共享 **1 MiB 合成存储**和 **16 次 AE2 原生操作的滚动额度**。 |
| L1～L6 | AE2 按样板逐份投料。滚动操作额度为 512～16,384，每级翻倍，扣除前三个 tick 已用的操作。 |
| L7～L9 | 一次提交目标输入面能接收的完整配方。若能接下整单，首批就可发完整单。 |
| L9 持续超频 | 额外解除合成存储的固定上限。 |

L1～L8 超频使合成存储翻倍。L1～L6 的 AE2 原生操作额度也翻倍。L7 起，各订单共享每 tick 探测和提交的工作额度，单批份数由目标容量、订单余量、原料和电力决定。星讯流用完就回到常态。同网有多台星算引擎时采用效果最好的一台。

## 排错

| 看到的情况 | 怎么处理 |
| --- | --- |
| 终端找不到这台 CPU | 检查结构成型、同网络连接、电力和频道，先确保能持续负担基础待机耗电。 |
| 有 CPU，却没有想做的配方 | 把已编码样板放到构序阵列、重写设备或样板供应器；核心不保存配方。 |
| 提示合成存储不足 | 拆成小单，等待已有订单结束，或提升同网络星算引擎等级。增加普通物品存储盘不会扩大 CPU 的合成存储。 |
| 订单停在外部机器步骤 | 检查缺料、样板供应器和机器的输入输出；循环配方还要先存入启动循环的那份材料。 |
| 已做出产物但订单仍等待 | 清理 ME 和机器输出空间，检查产物是否能回到同一网络；工具和返还容器也要有去处。 |
| L9 突然恢复有限上限 | 查看超频开关和星讯流余额；达到 L9 不会自动获得无限能力。 |

用普通 AE2 样板供应器给机器投料时，把供应器朝向机器的输入面。L7 起，没有返还物的处理样板可以按同一输入面能收下的完整配方数合批。支持能核对共用物品槽或独立输入通道的目标。机器只收到一部分时，剩余材料留在供应器的发送队列，等原方向有空位再送。

拆除仍有待送材料的供应器时，一组以内的物品直接掉落。更大数量的物品和待送流体、化学品会封入**样板投料回收包**。对 ME 接口或 ME 箱使用回收包即可存回材料，当前存不下的数量会留在包内。

L7 起，阻挡模式和合成锁仍逐份检查。遇到无法核实整批容量的机器，供应器可以在全服共享额度内逐份投料。原料和电力充足时仍逐份投料，可在服务器日志中按产物名查看发生回退的供应器类型。

分子构序重写阵列等支持复用工具的机器按实际用到的工具数接单。一把工具可以覆盖多份配方。机器可能需要几个 tick 核对不同磨损状态的产物和返还物，通过后才从 CPU 接收整批材料。

### 使用联动机器时

- **ECO** 的自动合成联动支持 **21.3.1-beta3 及以上**。
- **AdvancedAE** 量子合成器、反应室的配方研究许可联动对应 **1.6.12-1.21.1**。这是这些机器的联动支持版本；制作本核心的条件是准备好配方所需的 AdvancedAE 材料，不是这项联动版本限制。

## 下一步

需要无线接入 ME 时，在右侧栏用“远程连接”绑定核心，见[构序无线枢纽设置](sequence_array_controller.md)。

断开无线枢纽后，也可在量子槽放一枚缠绕态奇点，配对另一枚放入已供电的 AE2 量子环。这种连接额外需要 **512 AE/t 和 1 个频道**。

搬迁前先结束或取消并结清订单，再用“回收包裹”整机封存。包裹会保留内部内容和无线绑定，见[折叠建筑与整机搬迁](folded_buildings.md)。如果无线枢纽被移动或替换，需要重新绑定核心。结构受损或区块卸载时，任务与材料保留，恢复工作条件后可继续。服务器开启多方块强加载时，可保持运行和施工所需区块加载。

想把同样的 CPU 功能缩进一个方块，继续阅读[超限算枢](transfinite_compute_nexus.md)。只想保持常用品库存，不需要接终端订单，则使用[构序自动合成器](molecular_auto_crafter.md)。
