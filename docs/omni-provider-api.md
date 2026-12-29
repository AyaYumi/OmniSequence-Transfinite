# Omni Crafting Provider APIs (Batch SPI v1 & BigInteger Exact API)

For mod developers: integrate an AE2 `ICraftingProvider` with **Omni-Computation Cores** and **Transfinite Compute Nexuses** for atomic `long`-count whole-batch delivery (**Batch Provider SPI v1**) or above-`long` logical counts (**BigInteger Exact-Count API**). Standard AE2 Pattern Providers continue working without implementing either API; players see [README.md](../README.md).

Current for **OmniSequence: Transfinite `26.1.0.0`** · **Minecraft `26.1.2` / NeoForge / Java 25** · AE2 **`26.1.15-beta`** · AppliedEnhancements **`1.2.3-mc26.1.2`**.
[中文版](omni-provider-api.zh-CN.md) · [API Index](README.md) · [Well & Research API](matter-research-api.md)

---

## 1. Dispatch Tiers & L7+ Resolution Order

This order describes the dispatcher, not a list of tested modpacks. See the [optional integration matrix](README.md#optional-integration-matrix) for version gates and unverified hooks. ECO targets `26.3.3` with LDLib2 `26.1.2.53` on both sides. Its task binding uses internal ECO scheduler signatures; check those before upgrading ECO.

Both **Omni-Computation Core** and **Transfinite Compute Nexus** share the same dispatcher and ABI, sampling the network's effective Star Orrery tier once per server tick (standalone AdvancedAE Quantum CPUs execute through AdvancedAE).

- **L0–L6 (`capacityMode = false`):** Native AE2 single-craft loop bounded by a 4-tick rolling acceptance window (`benefits.cpuParallel()`) + AE2's 3-tick `usedOps` history, rotating fairly across active virtual CPU lanes.
- **L7–L9 (`capacityMode = true`):** `OmniCapacityDispatcher`, governed by server config budgets (`omni_batch_dispatch_enabled`, `omni_dispatch_max_work_units`, `omni_compat_dispatch_max_calls_per_tick`, `omni_compat_dispatch_max_time_us`, plus per-tick starvation protection).

For each non-busy `(pattern, provider)` visited at most once per tick:
1. **AE2LT native-single overload patterns:** Thunderbolt lightning bridge (`ae2lt` + `thunderbolt >= 2.1.0-alpha+26.1.2`).
2. **Inputless or `> long` consumable requests:** `OmniBigIntegerCraftingProvider` (§5).
3. **Standard & Public v1 batch providers** (inputs present and `!AelisSmartDoublingApi.isExternallyManaged(pattern)`):
   - Public v1 SPI (`OmniBatchProviderAdapterRegistry.resolve`, purely consumable, `requestedMaxCrafts >= 2`).
   - MEGA Cells `4.11.0` direct decompression admission.
   - Internal `MolecularBatchCraftingProvider` (Rewrite Array, Sequence Array, Assembler Matrix Rewrite Core — also validates container remainders & deterministic reusable tool wear at 64 wear-states/tick).
   - Standard AE2 / ExtendedAE `PatternProviderLogic` capacity-based batching (`PatternProviderLogicMixin`).
4. **Native BigInteger providers** (`usesNativeBigIntegerBatch() == true`) for ordinary consumable orders.
5. **NeoECOAE `26.3.3+`** fast-path & parallel providers (`ECOFastPathFacade`, `ECOParallelCraftingProviders`).
6. **Thunderbolt Core `>= 2.1.0-alpha+26.1.2`** `IBatchCraftingProvider` (including AE2LT Overloaded / Extended Overloaded Pattern Providers with Adaptive Doubling on and blocking off).
7. **Bounded single-craft fallback:** AE2 `pushPattern` within `omni_compat_dispatch_max_calls_per_tick` (unverified layouts, blocking/locking providers, remainders, or third-party hosts like MMCR ME Pattern Interfaces).

### Standard AE2 / ExtendedAE Pattern Provider Batching (L7+)

Standard `PatternProviderBlockEntity`, `PatternProviderPart`, `TileExPatternProvider`, and `PartExPatternProvider` automatically batch pure `AEProcessingPattern` jobs when online, `sendList` empty, blocking disabled, `LOCK_CRAFTING_MODE == NONE`, no remainders, single candidate per input slot (amount 1), non-overlapping inputs/outputs, and permitted by `RecipeLocks`.
- Selects the active face with the largest proven craft capacity (skipping targets with pending peer sends, including either half of a double chest) and re-verifies before enqueuing.
- **Single-key:** Uses `Actionable.SIMULATE` insertion probe.
- **Multi-key:** Requires a verified layout: vanilla Chest / Double Chest / Trapped Chest / Barrel / Dispenser / Dropper / Hopper, exact `ItemStacksResourceHandler` (+ exact single-tank `FluidStacksResourceHandler` for fluids), configured **ME Interface** (delivery-order slot simulation), **ME Chest** with non-void `BasicStorageCell` (**skips Void Card cells**), or a legacy, unverified bridge for **Mekanism / Applied Mekanistics / Mekanism Extras** machines (Metallurgic Infuser, Chemical Injection Chamber, Osmium Compressor, Purification Chamber, Pressurized Reaction Chamber requiring item + fluid + chemical on the same face matching one reaction, and ItemStack+Chemical factories).
- Breaking a provider with pending deliveries drops loose items up to 1 stack and packs larger or non-item remainders into a **Recovered Pattern Input** parcel (right-click any `AECapabilities.ME_STORAGE` face to insert back).

---

## 2. Batch Provider SPI v1 (`com.atir.molecularmanipulator.api.crafting`)

Introduced in `1.3.9`; runtime ABI version is **`1`**. Always query `OmniBatchCraftingApi.apiVersion()` instead of reading `API_VERSION` directly (Java may inline constants).

| Type | Kind | Key Signatures |
| --- | --- | --- |
| `OmniBatchCraftingApi` | `final class` | `API_VERSION = 1`, `int apiVersion()`, `boolean isOmniManagedCpu(Object craftingCpuLogic)` |
| `IOmniCraftingCpu` | `interface` | `boolean isOmniMaterialAllocator()`, `default boolean hasExactStoredItems()`, `default void clearExactStoredItems()` |
| `OmniBatchCraftingProvider` | `interface extends ICraftingProvider` | `@Nullable OmniBatchAdmission prepareOmniBatch(OmniBatchProbe probe)` |
| `OmniBatchProbe` | `record` | `(IPatternDetails pattern, List<Input> oneCraftInputs, long requestedMaxCrafts)`; `Input(int slot, AEKey key, long amount)` |
| `OmniBatchAdmission` | `interface extends AutoCloseable` | `long maxCrafts()`, `void commit(OmniBatchDelivery delivery)`, `default void close()` |
| `OmniBatchRequest` | `record` | `(UUID dispatchId, @Nullable UUID craftingJobId, IPatternDetails pattern, long craftCount, List<Input> inputs, List<GenericStack> expectedOutputs)` |
| `OmniBatchDelivery` | `interface` | `OmniBatchRequest request()`, `void accept(Receipt)`, `void reject(Rejection)`; enums `Ownership`, `Backpressure`, `RejectReason`; records `Receipt`, `Rejection` |
| `OmniBatchProviderAdapterRegistry` | `final class` | `register(id, priority, BiPredicate, BiFunction)`, `register(id, priority, Predicate, Function)`, `unregister(id)`, `revision()`, `resolve(provider, pattern)`, `supports(provider, pattern)` |
| `OmniPostAccountingOutputProvider` | `interface` | `void flushOutputsAfterCpuAccounting()` |
| `OmniPostAccountingOutputAdapterRegistry` | `final class` | `register(id, priority, Predicate, Consumer)`, `unregister(id)`, `flushAfterCpuAccounting(provider)` |

### Two-Stage Prepare / Commit / Close Contract

```java
public final class ExamplePatternMachine implements OmniBatchCraftingProvider {
    @Override
    public OmniBatchAdmission prepareOmniBatch(OmniBatchProbe probe) {
        if (!ownsPattern(probe.pattern())) return null;
        long capacity = Math.min(probe.requestedMaxCrafts(), computeAtomicCapacity(probe.oneCraftInputs()));
        if (capacity <= 0) {
            return new OmniBatchAdmission() {
                @Override public long maxCrafts() { return 0; }
                @Override public void commit(OmniBatchDelivery delivery) {
                    delivery.reject(OmniBatchDelivery.Rejection.reject(
                            OmniBatchDelivery.RejectReason.CAPACITY_CHANGED));
                }
            };
        }
        if (capacity == 1) return null; // Declines batching; allows single-craft fallback.
        return new OmniBatchAdmission() {
            @Override public long maxCrafts() { return capacity; }
            @Override public void commit(OmniBatchDelivery delivery) {
                var req = delivery.request();
                if (!canAcceptAll(req.inputs())) {
                    delivery.reject(OmniBatchDelivery.Rejection.reject(
                            OmniBatchDelivery.RejectReason.CAPACITY_CHANGED));
                    return;
                }
                enqueueDurableBatch(req.dispatchId(), req.inputs(), req.expectedOutputs());
                delivery.accept(new OmniBatchDelivery.Receipt(
                        OmniBatchDelivery.Ownership.PERSISTED_PROVIDER_QUEUE,
                        OmniBatchDelivery.Backpressure.RECHECK_NEXT_TICK));
            }
            @Override public void close() { releaseTemporaryProbeReservation(); }
        };
    }
}
```

- **`accept(receipt)` is the sole ownership commit point:** Inputs must already be persisted before calling `accept`. If `commit` throws `RuntimeException | LinkageError | AssertionError` **after** `accept`, Omni keeps the batch accepted to prevent duplication; other JVM `Error`s propagate.
- **`reject(rejection)` leaves zero side effects:** No partial acceptance. `RejectReason.CAPACITY_CHANGED` yields for the tick without single-craft retry; other reasons roll back and allow one separately budgeted single-craft attempt.
- **Unsettled `commit`:** Returning without calling `accept` or `reject` throws `IllegalStateException`; Omni retains the reservation and pauses the CPU job for reconciliation.
- **`close()` & per-tick visitation:** Always runs in `finally` (never delete accepted materials). `OmniCapacityDispatcher` visits each `(pattern, provider)` at most once per tick regardless of `Backpressure`. Saturated/busy providers must still return `true` from `ICraftingProvider.isBusy()`.
- **Scope:** Public v1 covers **purely consumable recipes only**; deduplicate retries with `request.dispatchId()`. `MatterFabricationPatternAssembly` is the built-in reference implementation.

---

## 3. Adapter Registries & Post-Accounting Output Flush

Always declare OmniSequence `compileOnly`, guard class loading on `ModList.get().isLoaded("molecularmanipulator")`, and **never** wrap or replace AE2's original `ICraftingProvider` in `CraftingService.getProviders()`:

```java
OmniBatchProviderAdapterRegistry.register(
        "example:batch_machine", 100,
        (provider, pattern) -> provider instanceof ExampleProvider p && p.ownsPattern(pattern),
        (provider, pattern) -> new ExampleBatchAdapter((ExampleProvider) provider));
```

- Adapters resolve by **descending `priority`**, then **ascending `id`**, with per-provider recursion guards and fallback to direct interface implementation. `supports(...)` runs predicates only (must be lightweight and side-effect-free).
- **Post-accounting flush:** Implement `OmniPostAccountingOutputProvider#flushOutputsAfterCpuAccounting()` or register via `OmniPostAccountingOutputAdapterRegistry` so instantaneous crafters flush already-produced outputs immediately **after** AE2 records expected outputs (must never re-execute the recipe; unaccepted remainders stay in persistent retry queues).

---

## 4. CPU Mixin Cooperation, Cycles & Smart Doubling

- **Third-party CPU Mixins:** Call `OmniBatchCraftingApi.isOmniManagedCpu(this)` inside `CraftingCpuLogic` and skip custom `pushPattern` scaling when `true`. Prefer chainable MixinExtras wrappers or inject-and-cancel over hard `@Redirect`.
- **AELIS Cycles:** Standalone CPUs call `AelisBatchExecutionContext.acquire(runtime, pattern.getDefinition(), source)` before extracting the first craft, open `beginDispatch(actualInputs, actualCrafts)`, and confirm `accepted()` only on durable ownership commit.
- **External Smart Doubling:** Query `AelisSmartDoublingApi.isExternallyManaged(pattern)` to avoid double-scaling externally wrapped patterns.

---

## 5. BigInteger Exact-Count Provider API & ECO `26.3.3+`

Separate from v1 `long` batches (no numeric ABI negotiation; bind to documented signatures and isolate optional class loading). Register against AE2's original `ICraftingProvider`:

| Type | Signatures & Role |
| --- | --- |
| `OmniBigIntegerCraftingProvider` (`extends ICraftingProvider`) | `default boolean usesNativeBigIntegerBatch()` (`false`), `BigInteger getMaximumBigIntegerCrafts(pattern, unitPrototype, requested)`, `boolean pushBigIntegerCraftingPattern(pattern, count, unitPrototype)`, `default boolean pushBigIntegerCraftingPattern(pattern, count, unitPrototype, Object completionToken)`, `default BigInteger lastAcceptedBigIntegerCrafts()` (`null`) |
| `OmniBigIntegerProviderAdapterRegistry` | `register(id, priority, BiPredicate, BiFunction)`, `unregister(id)`, `resolve(provider, pattern)`, `supports(provider, pattern)` |
| `OmniBigIntegerOutput` (`record`) | `OmniBigIntegerOutput(AEKey key, BigInteger amount)` (`amount > 0`) |
| `OmniBigIntegerBatchCallbacks` | `default void onAdmitted(List<OmniBigIntegerOutput>)`, `default void onOutputs(List<OmniBigIntegerOutput>)`, `default void onOutputs(BigInteger)`, `default void onCancelled(BigInteger)` |
| `OmniBigIntegerOutputReceiver` | `BigInteger transferOutput(IGrid sourceGrid, AEKey key, BigInteger offered, Consumer<BigInteger> debitSource)`, `default Map<AEKey, BigInteger> transferOutputs(IGrid, Map<AEKey, BigInteger>, Consumer<Map<AEKey, BigInteger>>)` |

- **Admission:** `getMaximumBigIntegerCrafts` returns `1..requested` (or `null`/`0` to decline; `< 0` or `> requested` throws). `usesNativeBigIntegerBatch() == true` enables single atomic admission for both ordinary and exact jobs (including inputless patterns) at L7+, supporting partial acceptance via `lastAcceptedBigIntegerCrafts()` (`null` = full count). `usesNativeBigIntegerBatch() == false` admits only exact jobs whose entire input key set is unbounded.
- **Callbacks & direct same-grid return:** `onOutputs` reports actual per-key outputs (idempotent, never re-executes). `OmniBigIntegerOutputReceiver#transferOutput` accepts **intermediate outputs only** (returns `0` for the job's final output) while the job is live, non-canceled, non-paused, on the owning server thread, and `sourceGrid == cluster.getGrid()`. Invokes `debitSource` exactly once (must not throw); default `transferOutputs` permits partial per-key acceptance.
- **Exact plans (`AelisExactCraftingPlanApi`):** Exact pattern counts replace the `long` task map; plans requiring exact execution exclude and reject ordinary AE2 CPUs.
- **Neo ECO `26.3.3+` (`OmniEcoIntegration`):** Registers fast-path providers for Rewrite Array, Sequence Array, Assembler Matrix Rewrite Core, and Matter Fabrication Pattern Assembly, `ECOParallelCraftingProviders.registerPostAccounting` output flushes, plus `ECOExternalCrafting` CPU bridging. Retains original crafting-job UUID across single crafts, batches, remainders, and blocking fallbacks. Confirms ECO plans against `PlannerInventorySnapshot` via `ECOBigOrderAdmission.hasStoredAmount(PlannerAmount.of(value), inventory.amountOf(key), inventory.isUnbounded(key), simulate)` under the submitting `IActionSource`.
