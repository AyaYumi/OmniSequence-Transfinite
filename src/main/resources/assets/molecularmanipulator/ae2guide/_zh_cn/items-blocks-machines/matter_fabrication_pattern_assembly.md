---
navigation:
  parent: items-blocks-machines/matter_fabrication_well.md
  title: "物质构筑井样板总成"
  icon: molecularmanipulator:matter_fabrication_pattern_assembly
  position: 2
item_ids:
- molecularmanipulator:matter_fabrication_pattern_assembly
---

# 物质构筑井样板总成

<Row>
<BlockImage id="molecularmanipulator:matter_fabrication_pattern_assembly" scale="4" />
<ItemImage id="ae2:pattern_encoding_terminal" scale="4" />
<ItemImage id="ae2:pattern_access_terminal" scale="4" />
</Row>

把**物质构筑井样板总成**装在[物质构筑井](matter_fabrication_well.md)的任意一个**服务位**，就能从 [ME 终端](ae2:ae2-mechanics/autocrafting.md)下单加工。每座井有 **44 个服务位**。总成不占频道，只有控制器占用 **1 个频道**。总成可接收物品、流体和[星讯流](star_signal_flow.md)等 ME 资源。

通过[构筑井研究](matter_fabrication_research.md)完成**Ⅰ阶：AE 基础构筑**后解锁。

## 放入样板和催化剂

| 页面 | 存放内容 | 用法 |
| --- | --- | --- |
| **样板** | **36 槽** | 仅接受与已解锁构筑配方匹配的 AE2 **处理样板**；支持重命名并在样板管理终端中统一管理。 |
| **催化剂** | **36 槽** | 放入配方需要的催化剂，不要把它写进样板。同一座井中已加载的总成共用这些催化剂。催化剂不会消耗，做多份也不用多放。 |
| **输入** | 待加工的材料 | 各订单的材料分开存放。点击**退回待加工原料**只会退回还没开工的材料。 |
| **输出** | 成品和退回的材料 | 总成自动把它们送回 ME。网络放不下时先留在总成里，腾出空间后再送回。 |

<Row>
<ItemImage id="molecularmanipulator:ghost_matter" scale="4" />
<BlockImage id="molecularmanipulator:flawless_star_marrow_parent_rock" scale="4" />
</Row>

典型共享催化剂：[幽灵物质](nomai_materials.md)（用于引力水晶）与[无瑕星髓母岩](star_marrow_crystals.md)（用于星讯诱导结晶）。取走催化剂会暂停对应批次而不丢失已投入材料。

- **加工顺序：** 一座井可以装多个总成，构筑井会轮流处理各总成的订单。同一网络的[星算引擎](star_computation_engine.md)决定一次能加工多少份，井内的深度研究决定每批要多久。
- **批量投料：** [万物演算核心](omni_computation_core.md)、[超限算枢](transfinite_compute_nexus.md)、Neo ECO（21.3.1 及以上）和闪电科技等合成 CPU 可以一次送入多份材料。构筑井边加工边耗电。
- **拆卸与连接：** 拆下总成会保留样板、催化剂、原料和成品。点击侧栏的**远程连接**，可以给整座井绑定[构序无线枢纽](sequence_array_controller.md)。
- **打开总成：** 从支持跳转的合成监视器打开总成，和右键方块看到的是同一个界面。从子菜单返回时也会回到这台总成。

## JEI 一键编码并上传

在 AE2 样板编码终端中查看构筑井 JEI 配方时，点击**编码并上传至构筑井**：
- 自动写入配方消耗的材料和全部产物，包括流体、其他 ME 资源和副产物。催化剂不会写进样板。
- 消耗 **1 张空白样板**（优先使用终端本地槽，为空时再从相连 ME 网络取用）。
- 优先选同一维度中离你最近、有空位且属于本队的总成。构筑井必须已成型，区块必须已加载。已有相同样板时，不会重复上传，也不消耗空白样板。
- 使用 **ExtendedAE Plus 1.6.4.1** 时，自动选择和上传也能找到改过名的总成。

## 配方

<RecipeFor id="molecularmanipulator:matter_fabrication_pattern_assembly" />

## 排错速查

| 现象 | 原因与处理 |
| --- | --- |
| JEI 上传找不到总成 | 检查构筑井是否已成型、区块已加载、存在空样板槽，且控制器归属当前队伍。 |
| 收料后任务停在队列 | 核对本井研究解锁、ME 供电，以及**催化剂**页是否放有对应催化剂（切勿把催化剂编成样板消耗料）。 |
| 做完未收到成品 | 清理 ME 对应存储空间并查看总成的**输出**页。 |
