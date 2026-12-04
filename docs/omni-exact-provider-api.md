# Exact-count provider API / 大数供应器接口

Use this API when your provider needs batch or output counts above `long`. It
accepts an exact logical batch count and returns exact amounts for each resource.
For ordinary whole batches within `long`, start with the [atomic batch API](omni-batch-provider-api.md).
Players can use the machines without implementing either interface; see the [player guide](../README.md).

机器需要处理超出 long 的批次数或产物数量时，可使用本页接口。
普通整批接单先看[批量接口](omni-batch-provider-api.zh-CN.md)。玩家无需实现这些接口，
搭建与操作见[玩家指南](../README.zh-CN.md)。

Current for OmniSequence 21.3.0.8, Minecraft 1.21.1, Java 21, AE2 19.2.18, AppliedEnhancements 1.2.0+ (compile API 1.2.0).
[API index](README.md) · [Atomic batch SPI](omni-batch-provider-api.md)

This capability tracks logical recipe/output amounts with `BigInteger`. It is
separate from the long-count `OmniBatchDelivery` SPI and from AppliedEnhancements
planning metadata. Register against the original AE `ICraftingProvider`; never
replace it in `CraftingService.getProviders`.

## Public contracts

| Type | Contract |
| --- | --- |
| `OmniBigIntegerCraftingProvider` | Capacity query and exact-count push using one extracted unit prototype |
| `OmniBigIntegerProviderAdapterRegistry` | Provider/pattern predicate and capability factory; priority, stable ID and native fallback |
| `OmniBigIntegerOutput` | Exact amount for one AEKey |
| `OmniBigIntegerBatchCallbacks` | Admission, actual output and cancellation callbacks |
| `OmniBigIntegerOutputReceiver` | Direct same-grid transfer to a live bound CPU with source debit |

Register a capability for your existing provider during integration setup. Replace
the example provider and adapter names with your own classes. The adapter must
validate and persist state according to the contracts below.

```java
OmniBigIntegerProviderAdapterRegistry.register(
        "example:exact_machine", 100,
        (provider, pattern) -> provider instanceof ExampleProvider original
                && original.ownsPattern(pattern),
        (provider, pattern) -> new ExampleExactAdapter((ExampleProvider) provider));
```

Adapters and direct implementations share the same contract. Highest priority
resolves first; ties sort by ID. Null factory results allow another adapter or the
direct interface. Predicates run without factories for capability classification.

## Admission and ownership

`getMaximumBigIntegerCrafts(pattern, unitPrototype, requested)` must return a
currently admissible positive count no larger than requested. Return zero or null
to decline. The unit prototype is the real extracted one-craft input; a provider must validate
its keys and reserve every additional finite material required by the accepted
count. An exact logical count does not create physical input ownership.

An L7+ Omni CPU can use a native atomic provider for an ordinary order. If the complete request would overflow a `long` count or per-key amount, Omni queries the exact endpoint before offering a `long` batch. A provider that accepts an inputless pattern receives an empty prototype. Both ordinary and exact jobs can bind a completion token and account for additional outputs by key.

`pushBigIntegerCraftingPattern` returns false without retaining the prototype.
Returning true commits the agreed batch and requires durable input/output ownership.
`lastAcceptedBigIntegerCrafts()` may return a smaller exact positive count when
capacity changed; null guarantees the requested count was accepted. Validate
additional material, output capacity and durable state before returning success.

`usesNativeBigIntegerBatch()` returns true only for one atomic native admission.
That provider must not be driven through a repeated-long dispatch loop. Default
false retains compatibility with segmented implementations. The optional token
overload can bind completion callbacks; older implementations can use the original
method. Do not infer or cast an opaque token to internal implementation classes.

## Output and cancellation

Outputs preserve one exact amount per AEKey. `onAdmitted` reports planned outputs
after ownership commit; `onOutputs(List<OmniBigIntegerOutput>)` reports actual output
and retains the older total-only hook by default. Callbacks must be idempotent in
a durable integration and must not execute the recipe again.

For direct output delivery, call `transferOutput(sourceGrid, key, offered, debit)`
or the batch method only for the current same-grid binding. Transfer cannot be
accepted after cancellation/unbinding. The receiver invokes the source debit for
the amount transferred; debit durable source balances exactly once. A declined
portion remains owned by the source queue and follows its normal retry path.

The default batch method transfers each key separately, collects the accepted
amounts, then calls `debitSource` once with that map. It permits partial acceptance
and does not promise an atomic all-key transaction. Overrides must document their
stronger semantics; a debit callback must complete without throwing.

No general numeric ABI negotiation is exposed by these capability types. Bind to
the current documented method signatures and isolate optional class loading.
`OmniBatchCraftingApi.apiVersion()` negotiates the atomic batch SPI only.

## Complete plans and secondary outputs

Read `AelisExactCraftingPlanApi.read(plan)` and its `executionRequirement()`
before building an exact CPU ledger. Exact pattern counts replace the complete
ledger; do not add them to the long task map. Use the plan returned when metadata
is attached or copied.

Omni stores scaled tasks with distinct encoded definitions in their native units.
When a known wrapper shares its base definition, the exact CPU ledger multiplies
each batch count by its scale and adds the unscaled remainder once.
If an optional rewrite cannot be reconciled, continue with the
complete original work. Record every AEKey output separately, including
byproducts, and report actual accepted output rather than planned production.
For plans requiring exact execution, Omni excludes ordinary AE2 CPUs from automatic
selection and rejects explicit submission to one. Independent executors validate
plans at submission. Cancellation and rollback still follow material ownership.

The optional ECO integration requires 21.3.0 or later. Single crafts, full
batches, final one-craft remainders and blocking fallback retain the original
crafting-job UUID. Job-directed byproducts and surplus stay in CPU storage;
only the amount actually awaited advances expected-output progress.

When confirming an ECO plan, check its full reservation against the captured
`PlannerInventorySnapshot`. Pass `amountOf(key)` and `isUnbounded(key)` to the
`PlannerAmount` overload of `ECOBigOrderAdmission.hasStoredAmount` to preserve
finite stock above `Long.MAX_VALUE`. Simulate extraction with the submitting
action source to check access to those materials.

## 中文

大数能力处理逻辑次数和按 AEKey 区分的精确产物数量。它不替代两阶段 long 批量投料，
也不自动提供规划所需的材料。注册器识别原始供应器和当前样板，返回独立能力；忙碌、
单份发配、队列映射与背压仍使用 AE 注册的对象。

容量返回值不得超过请求。提交前核对一份实际原料原型，并持有额外有限材料与产物
空间。拒绝不得留下原料，接受必须持久保存原料和产物的所有权；如果实际接受量变小，通过
`lastAcceptedBigIntegerCrafts()` 返回真实次数。原生一次原子提交才标记
`usesNativeBigIntegerBatch()`，不能把它当作普通 long 循环不断调用。

从 L7 起，普通订单也可由原生大数供应器一次接收。整单次数或某种材料、产物的总量超出 `long` 时，CPU 优先查询大数接口。无输入样板向支持它的大数供应器传入空原型。普通订单和精确订单都可用完成回调逐键登记额外产物。

输出回调保留每种资源的数量，不能再次执行配方。直接回收只允许当前同网 CPU
绑定；成功转移按回调扣减源余额一次，剩余继续由来源保存。取消后不能接收迟到输出。
默认批量方法逐键转移，最后用已接收数量映射调用一次扣减；允许部分接收，不提供
所有资源同时提交的保证。扣减回调必须可靠完成且不能抛出异常。调用方负责权限、
线程、数据持久化和具体第三方机器的语义。

通过 `AelisExactCraftingPlanApi.read(plan)` 与结构化能力查询读取完整计划。
精确样板次数替换 long 任务表，不能叠加。
保留元数据接口返回的计划。倍率样板有独立编码定义时，Omni 按其原生单位记账。
已知倍率样板和基础样板共用定义时，精确 CPU 账本先将各批次数乘以各自倍率，再加一次尾数。
可选改写无法换算时继续原始完整工作量。主产物和副产物逐 AEKey 记账，按实际接收量报告。
需要精确执行的计划会在自动选择时排除普通 AE2 CPU，显式提交到普通 AE2 CPU 也会被拒绝。
独立执行器在接单时校验计划。

可选 ECO 兼容要求 21.3.0 或更高。单份、整批、单份尾单和阻挡回退都保留原合成任务
UUID。定向返回的副产物和超产余量留在 CPU 中，只有实际等待的数量推进预计产物进度。

确认 ECO 计划时，将完整预留量与捕获的 `PlannerInventorySnapshot` 比较。
向 `ECOBigOrderAdmission.hasStoredAmount` 的 `PlannerAmount` 重载传入
`amountOf(key)` 和 `isUnbounded(key)`，保留超过 `Long.MAX_VALUE` 的有限库存数量。
使用提交者的操作来源模拟提取，检查其对这些材料的访问权限。
