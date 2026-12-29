# 万物演算供应器 API（批量 SPI v1 与 BigInteger 大数接口）

面向模组开发者：将 AE2 `ICraftingProvider` 接入**万物演算核心**与**超限算枢**，支持原子 `long` 整批交付（**批量供应器 SPI v1**）或超出 `long` 的逻辑批次数与逐键精确产出（**BigInteger 大数供应器接口**）。普通 AE2 样板供应器无需实现任何接口即可正常工作；玩家搭建与使用见[中文 README](../README.zh-CN.md)。

当前对应 **OmniSequence: Transfinite `26.1.0.0`** · **Minecraft `26.1.2` / NeoForge / Java 25** · AE2 **`26.1.15-beta`** · AppliedEnhancements **`1.2.3-mc26.1.2`**。
[English](omni-provider-api.md) · [API 索引](README.zh-CN.md) · [构筑井与研究 API](matter-research-api.zh-CN.md)

---

## 1. 派发档位与 L7+ 解析顺序

以下顺序描述派发器的代码路径。版本门控与未验证的兼容钩子见[可选模组适配矩阵](README.zh-CN.md#可选模组适配矩阵)。ECO 适配基准为 `26.3.3`，两端均需 LDLib2 `26.1.2.53`。任务绑定依赖 ECO 内部调度器签名，升级 ECO 前请重新核对。

**万物演算核心**与**超限算枢**共用同一派发器与 ABI，每服务端 tick 采样一次同网有效星算等级（独立 AdvancedAE 量子 CPU 由 AdvancedAE 自行执行）。

- **L0–L6（`capacityMode = false`）：** AE2 原生逐份循环，受 4 tick 滚动接收窗口（`benefits.cpuParallel()`）与 AE2 原生 3 tick `usedOps` 约束，在活跃虚拟工位间公平轮转。
- **L7–L9（`capacityMode = true`）：** `OmniCapacityDispatcher`，受服务端配置预算控制（`omni_batch_dispatch_enabled`、`omni_dispatch_max_work_units`、`omni_compat_dispatch_max_calls_per_tick`、`omni_compat_dispatch_max_time_us`，并带每 tick 防饥饿保护）。

每个非忙碌 `(pattern, provider)` 每 tick 至多探测一次，解析顺序：
1. **AE2LT 过载专属样板（`nativeSingle`）：** Thunderbolt 闪电批量桥（`ae2lt` + `thunderbolt >= 2.1.0-alpha+26.1.2`）。
2. **无输入或超出 `long` 的纯消耗请求：** `OmniBigIntegerCraftingProvider`（§5）。
3. **标准与公开 v1 批量供应器**（存在输入且 `!AelisSmartDoublingApi.isExternallyManaged(pattern)`）：
   - 公开 v1 SPI（`OmniBatchProviderAdapterRegistry.resolve`，纯消耗且 `requestedMaxCrafts >= 2`）。
   - MEGA Cells `4.11.0` 解压服务直接大数准入。
   - 内置 `MolecularBatchCraftingProvider`（重写阵列、构序阵列、装配矩阵重写核心——同时验证容器返还与每 tick 64 磨损态的确定性复用工具）。
   - 普通 AE2 / ExtendedAE `PatternProviderLogic` 按容量合批（`PatternProviderLogicMixin`）。
4. **原生大数供应器（`usesNativeBigIntegerBatch() == true`）**处理普通纯消耗订单。
5. **NeoECOAE `26.3.3+`** 快速通道与并行供应器（`ECOFastPathFacade`、`ECOParallelCraftingProviders`）。
6. **Thunderbolt Core `>= 2.1.0-alpha+26.1.2`** `IBatchCraftingProvider`（含开启「自适应倍增」且关阻挡的 AE2LT 过载／扩展过载样板供应器）。
7. **有界单份回退：** 在全服 `omni_compat_dispatch_max_calls_per_tick` 额度内调用 AE2 原生 `pushPattern`（未验证库存、开启阻挡／合成锁、含返还物，或 MMCR ME 样板接口等自带调度供应器）。

### L7+ 普通 AE2 / ExtendedAE 样板供应器合批

普通 `PatternProviderBlockEntity`、`PatternProviderPart`、`TileExPatternProvider` 和 `PartExPatternProvider` 在线、`sendList` 为空、关闭阻挡且 `LOCK_CRAFTING_MODE == NONE`、无返还物、单输入槽仅一候选（数量 1）、输入键不与产物重合且通过 `RecipeLocks` 时自动合批：
- 比较所有活动面（跳过已有同目标或双箱另一半待发队列的面），选取可证明容量最大的一面并在入队前复核。
- **单键输入：** 通过目标输入面的 `Actionable.SIMULATE` 模拟插入探测。
- **多键输入：** 须命中已验证库存布局：原版箱子／双箱／陷阱箱／木桶／发射器／投掷器／漏斗、精确 `ItemStacksResourceHandler`（含流体时配精确的单槽 `FluidStacksResourceHandler`）、已配置 **ME 接口**（按交付顺序模拟过滤与共享槽）、装有无虚空卡 `BasicStorageCell` 的 **ME 箱**（**跳过含虚空卡元件**），或尚未验证的 **Mekanism / Applied Mekanistics / Mekanism Extras** 旧版桥接机器（冶金灌注机、化学压射室、锇压缩机、提纯仓、加压反应室 PRC［须同面暴露物品＋流体＋化学品匹配同一反应］及物品＋化学品工厂）。
- 拆除仍有待送材料的供应器时，一组以内的物品直接掉落，更大数量或非物品材料封装为**样板投料回收包**（对任意 `AECapabilities.ME_STORAGE` 面右键存回）。

---

## 2. 批量样板供应器 SPI v1（`com.atir.molecularmanipulator.api.crafting`）

自 `1.3.9` 引入，运行时 ABI 为 **`1`**。请始终调用 `OmniBatchCraftingApi.apiVersion()` 检查 ABI，不要直接读取可能被编译器内联的 `API_VERSION`。

| 类型 | 种类 | 核心签名 |
| --- | --- | --- |
| `OmniBatchCraftingApi` | `final class` | `API_VERSION = 1`、`int apiVersion()`、`boolean isOmniManagedCpu(Object craftingCpuLogic)` |
| `IOmniCraftingCpu` | `interface` | `boolean isOmniMaterialAllocator()`、`default boolean hasExactStoredItems()`、`default void clearExactStoredItems()` |
| `OmniBatchCraftingProvider` | `interface extends ICraftingProvider` | `@Nullable OmniBatchAdmission prepareOmniBatch(OmniBatchProbe probe)` |
| `OmniBatchProbe` | `record` | `(IPatternDetails pattern, List<Input> oneCraftInputs, long requestedMaxCrafts)`；`Input(int slot, AEKey key, long amount)` |
| `OmniBatchAdmission` | `interface extends AutoCloseable` | `long maxCrafts()`、`void commit(OmniBatchDelivery delivery)`、`default void close()` |
| `OmniBatchRequest` | `record` | `(UUID dispatchId, @Nullable UUID craftingJobId, IPatternDetails pattern, long craftCount, List<Input> inputs, List<GenericStack> expectedOutputs)` |
| `OmniBatchDelivery` | `interface` | `OmniBatchRequest request()`、`void accept(Receipt)`、`void reject(Rejection)`；枚举 `Ownership`、`Backpressure`、`RejectReason`；记录 `Receipt`、`Rejection` |
| `OmniBatchProviderAdapterRegistry` | `final class` | `register(id, priority, BiPredicate, BiFunction)`、`register(id, priority, Predicate, Function)`、`unregister(id)`、`revision()`、`resolve(provider, pattern)`、`supports(provider, pattern)` |
| `OmniPostAccountingOutputProvider` | `interface` | `void flushOutputsAfterCpuAccounting()` |
| `OmniPostAccountingOutputAdapterRegistry` | `final class` | `register(id, priority, Predicate, Consumer)`、`unregister(id)`、`flushAfterCpuAccounting(provider)` |

### 两阶段 Prepare / Commit / Close 材料归属契约

完整 Java 实现示例见[英文版](omni-provider-api.md#two-stage-prepare--commit--close-contract)：
- **`accept(receipt)` 是唯一所有权提交点：** 调用 `accept` 前整批材料必须已写入持久目标或供应器持久队列。若在 `accept` **之后**抛出 `RuntimeException | LinkageError | AssertionError`，Omni 仍按已接收处理以防复制；其他 JVM `Error` 继续抛出。
- **`reject(rejection)` 禁止残留副作用：** 严禁部分接收。`RejectReason.CAPACITY_CHANGED` 使本 tick 让出不试单份；其他拒收原因回滚预留后可在预算内尝试一次单份推送。
- **未表态返回：** 未调用 `accept` 也未调用 `reject` 会抛 `IllegalStateException`，CPU 保留预留并暂停任务等待对账。
- **`close()` 与每 tick 访问：** 必在 `finally` 执行（绝不删除已接收材料）。无论 `Backpressure` 枚举值如何，`OmniCapacityDispatcher` 每 tick 对同一 `(pattern, provider)` 至多探测一次；队列忙碌或满容时 `ICraftingProvider.isBusy()` 仍须返回 `true`。
- **范围：** 公开 v1 仅覆盖**纯消耗配方**；建议用 `request.dispatchId()` 去重。物质构筑井样板总成为内置参考实现。

---

## 3. 适配器注册器与记账后同步排空

声明 OmniSequence 为 `compileOnly`，仅在 `ModList.get().isLoaded("molecularmanipulator")` 时注册适配器，**切勿**在 `CraftingService.getProviders()` 中替换 AE2 原始 `ICraftingProvider`：

```java
OmniBatchProviderAdapterRegistry.register(
        "example:batch_machine", 100,
        (provider, pattern) -> provider instanceof ExampleProvider p && p.ownsPattern(pattern),
        (provider, pattern) -> new ExampleBatchAdapter((ExampleProvider) provider));
```

- 按**优先级降序**、同优先级按 **ID 升序**解析，带递归保护与原生接口回退；`supports(...)` 仅运行无副作用识别条件。
- **记账后排空：** 实现 `OmniPostAccountingOutputProvider#flushOutputsAfterCpuAccounting()` 或注册 `OmniPostAccountingOutputAdapterRegistry`，使瞬时加工机器在 AE2 完成预计产物记账后立即重试交付已有产物（严禁再次执行配方，未接收余量留在持久队列）。

---

## 4. 第三方 CPU Mixin、循环事务与智能倍增

- **CPU Mixin 共存：** 在 `CraftingCpuLogic` 中调用 `OmniBatchCraftingApi.isOmniManagedCpu(this)`，返回 `true` 时跳过自身倍增；优先使用可链式 MixinExtras 包装或 inject-and-cancel，避免对 `ICraftingProvider.pushPattern` 硬 `@Redirect`。
- **AELIS 循环事务：** 独立 CPU 首次抽料前调用 `AelisBatchExecutionContext.acquire(runtime, pattern.getDefinition(), source)`，交付前打开 `beginDispatch(actualInputs, actualCrafts)`，仅持久所有权提交后确认 `accepted()`。
- **外部智能倍增：** 通过 `AelisSmartDoublingApi.isExternallyManaged(pattern)` 避免对外部包装样板二次倍增。

---

## 5. BigInteger 大数精确供应器接口与 ECO `26.3.3+`

独立于 v1 `long` 批量 SPI（不通过 `apiVersion()` 协商版本；按当前签名绑定并隔离可选类加载），同样针对 AE2 原始 `ICraftingProvider` 注册：

| 类型 | 关键签名与职责 |
| --- | --- |
| `OmniBigIntegerCraftingProvider`（`extends ICraftingProvider`） | `default boolean usesNativeBigIntegerBatch()`（`false`）、`BigInteger getMaximumBigIntegerCrafts(pattern, unitPrototype, requested)`、`boolean pushBigIntegerCraftingPattern(pattern, count, unitPrototype)`、`default boolean pushBigIntegerCraftingPattern(pattern, count, unitPrototype, Object completionToken)`、`default BigInteger lastAcceptedBigIntegerCrafts()`（`null`） |
| `OmniBigIntegerProviderAdapterRegistry` | `register(id, priority, BiPredicate, BiFunction)`、`unregister(id)`、`resolve(provider, pattern)`、`supports(provider, pattern)` |
| `OmniBigIntegerOutput`（`record`） | `OmniBigIntegerOutput(AEKey key, BigInteger amount)`（`amount > 0`） |
| `OmniBigIntegerBatchCallbacks` | `default void onAdmitted(List<OmniBigIntegerOutput>)`、`default void onOutputs(List<OmniBigIntegerOutput>)`、`default void onOutputs(BigInteger)`、`default void onCancelled(BigInteger)` |
| `OmniBigIntegerOutputReceiver` | `BigInteger transferOutput(IGrid sourceGrid, AEKey key, BigInteger offered, Consumer<BigInteger> debitSource)`、`default Map<AEKey, BigInteger> transferOutputs(IGrid, Map<AEKey, BigInteger>, Consumer<Map<AEKey, BigInteger>>)` |

- **准入规则：** `getMaximumBigIntegerCrafts` 返回 `1..requested`（`null`/`0` 拒绝；负数或超限抛异常）。`usesNativeBigIntegerBatch() == true` 允许在 L7+ 对普通订单与大数订单（含无输入样板）执行单次原子准入，并支持通过 `lastAcceptedBigIntegerCrafts()` 返回缩小后的实际份数（`null` = 全额接收）；默认 `false` 仅准入全部输入键均无界的精确任务。
- **回调与同网直接回货：** `onOutputs` 逐键报告实际产出（幂等、禁重跑配方）。`OmniBigIntegerOutputReceiver#transferOutput` 仅接收活跃、未取消、未暂停、同属主服务端线程且同网 CPU 的**中间产物**（终产物返回 `0`），按接收量调用 `debitSource` 一次（不可抛异常）；默认 `transferOutputs` 允许逐键部分接收。
- **精确计划（`AelisExactCraftingPlanApi`）：** 精确样板次数替换 `long` 任务表；需要精确执行的计划自动排除并拒绝普通 AE2 CPU。
- **Neo ECO `26.3.3+`（`OmniEcoIntegration`）：** 为重写阵列、构序阵列、装配矩阵重写核心与构筑井样板总成注册快速通道，接入 `ECOParallelCraftingProviders.registerPostAccounting` 记账后排空与 `ECOExternalCrafting`；全路径保留原合成任务 UUID；确认 ECO 计划时结合 `PlannerInventorySnapshot` 通过 `ECOBigOrderAdmission.hasStoredAmount(PlannerAmount.of(value), inventory.amountOf(key), inventory.isUnbounded(key), simulate)` 校验超过 `Long.MAX_VALUE` 的有限库存并按提交者 `IActionSource` 模拟提取。
