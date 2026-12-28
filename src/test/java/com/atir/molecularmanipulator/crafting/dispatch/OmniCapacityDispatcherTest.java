package com.atir.molecularmanipulator.crafting.dispatch;

import static com.atir.molecularmanipulator.integration.eco.EcoMolecularTestPattern.CONTAINER;
import static com.atir.molecularmanipulator.integration.eco.EcoMolecularTestPattern.MATERIAL;
import static com.atir.molecularmanipulator.integration.eco.EcoMolecularTestPattern.OUTPUT;
import static com.atir.molecularmanipulator.integration.eco.EcoMolecularTestPattern.RETURNED;
import static org.junit.jupiter.api.Assertions.*;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.energy.IEnergyService;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.inv.ICraftingInventory;
import appeng.crafting.inv.ListCraftingInventory;
import appeng.me.service.CraftingService;
import com.atir.molecularmanipulator.api.crafting.OmniBatchAdmission;
import com.atir.molecularmanipulator.api.crafting.OmniBatchCraftingProvider;
import com.atir.molecularmanipulator.api.crafting.OmniBatchDelivery;
import com.atir.molecularmanipulator.api.crafting.OmniBatchProbe;
import com.atir.molecularmanipulator.api.crafting.OmniBigIntegerCraftingProvider;
import com.atir.molecularmanipulator.api.crafting.OmniPostAccountingOutputProvider;
import com.atir.molecularmanipulator.config.ModConfig;
import com.atir.molecularmanipulator.crafting.MolecularBatchDispatchContext;
import com.atir.molecularmanipulator.crafting.MolecularReusableBatchPlan;
import com.atir.molecularmanipulator.crafting.MolecularRemainderContext;
import com.atir.molecularmanipulator.crafting.OmniExactCraftingState;
import com.atir.molecularmanipulator.crafting.OmniExactInventory;
import com.atir.molecularmanipulator.integration.ae2.MolecularBatchCraftingProvider;
import com.atir.molecularmanipulator.integration.eco.EcoMolecularTestPattern;
import com.atir.molecularmanipulator.integration.eco.EcoOmniPlanCpuAccess;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OmniCapacityDispatcherTest {
    static { EcoMolecularTestPattern.bootstrap(); }

    private Field cachedConfig;
    private Object oldConfig;

    @BeforeEach void enableCapacity() throws Exception {
        cachedConfig = net.neoforged.neoforge.common.ModConfigSpec.ConfigValue.class.getDeclaredField("cachedValue");
        cachedConfig.setAccessible(true);
        oldConfig = cachedConfig.get(ModConfig.OMNI_BATCH_DISPATCH_ENABLED);
        cachedConfig.set(ModConfig.OMNI_BATCH_DISPATCH_ENABLED, true);
    }

    @AfterEach void restoreCapacity() throws Exception {
        cachedConfig.set(ModConfig.OMNI_BATCH_DISPATCH_ENABLED, oldConfig);
    }

    @Test void stageCountsAndRefundsOnlyTheAcceptedPrefix() throws Exception {
        var host = new Host(10);
        host.own(CONTAINER, 8);
        host.own(MATERIAL, 5);
        var provider = new Target(request -> {
            assertEquals(host.id, request.jobId());
            assertEquals(n(4), request.maximumCrafts());
            assertEquals(1, request.unitInputs()[0].get(CONTAINER));
            assertEquals(n(8), host.ecoOmni$physicalAmount(CONTAINER));
            return admission(n(4), submitted -> {
                assertEquals(n(4), submitted);
                assertEquals(n(4), host.ledger.available(host.waiting, null, OUTPUT));
                assertEquals(BigInteger.ONE, host.ecoOmni$physicalAmount(MATERIAL));
                return BigInteger.TWO;
            });
        });
        var allowance = new Allowance(7, 32, 0);
        var network = new Energy(8);
        new OmniCapacityDispatcher().tick(host, allowance, service(provider), network.service, null);

        assertEquals(1, provider.preparations);
        assertEquals(0, provider.singles);
        assertEquals(BigInteger.TWO, allowance.accepted);
        assertEquals(n(8), host.omniDispatch$remaining(host.pattern));
        assertEquals(n(6), host.ecoOmni$physicalAmount(CONTAINER));
        assertEquals(n(3), host.ecoOmni$physicalAmount(MATERIAL));
        assertEquals(BigInteger.TWO, host.ledger.available(host.waiting, null, OUTPUT));
        assertEquals(8.0, network.paid);
        assertEquals(4.0, host.ledger.energy().extractNative(4.0, Actionable.SIMULATE, amount -> 0));
        assertEquals(1, provider.flushed);
    }

    @Test void powerLossBeforeALargeSubmissionRestoresStockAndTheNextTickCanSendTheWholeBatch() throws Exception {
        int crafts = 100_000;
        var host = new Host(crafts);
        host.own(CONTAINER, crafts);
        host.own(MATERIAL, crafts);
        var energy = new Energy(2.0 * crafts);
        var submissions = new AtomicInteger();
        var provider = new Target(request -> {
            assertEquals(n(crafts), request.maximumCrafts());
            return admission(request.maximumCrafts(), count -> {
                submissions.incrementAndGet();
                return count;
            });
        });
        var powerCut = new Target(request -> {
            energy.stored = 0;
            return admission(request.maximumCrafts(), count -> fail("Power was lost before submission"));
        });
        var dispatcher = new OmniCapacityDispatcher();
        dispatcher.tick(host, new Allowance(Long.MAX_VALUE, 32, 0), service(powerCut), energy.service, null);
        assertEquals(1, powerCut.preparations);
        assertEquals(n(crafts), host.omniDispatch$remaining(host.pattern));
        assertEquals(n(crafts), host.ecoOmni$physicalAmount(MATERIAL));
        assertEquals(n(crafts), host.ecoOmni$physicalAmount(CONTAINER));
        assertEquals(BigInteger.ZERO, host.ledger.available(host.waiting, null, OUTPUT));
        assertEquals(0.0, energy.paid);

        energy.stored = 2.0 * crafts;
        dispatcher.tick(host, new Allowance(Long.MAX_VALUE, 32, 0), service(provider), energy.service, null);
        assertEquals(1, submissions.get());
        assertEquals(0, provider.singles);
        assertEquals(BigInteger.ZERO, host.omniDispatch$remaining(host.pattern));
        assertEquals(BigInteger.ZERO, host.ecoOmni$physicalAmount(MATERIAL));
        assertEquals(BigInteger.ZERO, host.ecoOmni$physicalAmount(CONTAINER));
        assertEquals(n(crafts), host.ledger.available(host.waiting, null, OUTPUT));
        assertEquals(2.0 * crafts, energy.paid);
    }

    @Test void providerCursorResumesAcrossTicksAndSkipsKnownSaturation() throws Exception {
        var host = new Host(10);
        host.own(CONTAINER, 10);
        host.own(MATERIAL, 10);
        var full = new Target(request -> OmniCapacityAdmission.UNAVAILABLE);
        var unsupported = new Provider();
        var service = service(full, unsupported, unsupported);
        var dispatcher = new OmniCapacityDispatcher();
        var network = new Energy(100);
        dispatcher.tick(host, new Allowance(10, 5, 1), service, network.service, null);
        assertEquals(1, full.preparations);
        assertEquals(0, full.singles);
        assertEquals(0, unsupported.singles);

        var allowance = new Allowance(10, 16, 1);
        dispatcher.tick(host, allowance, service, network.service, null);
        assertEquals(1, unsupported.singles);
        assertEquals(BigInteger.ONE, allowance.accepted);
        assertEquals(0, allowance.singles);
        assertEquals(1, full.preparations);
    }

    @Test void nativeSingleChecksProviderAndChargesBeforeEnteringCpu() {
        var pattern = new EcoMolecularTestPattern(CONTAINER, ignored -> null);
        var available = new Provider();
        var busy = new Provider() {
            @Override public boolean isBusy() { return true; }
        };
        var allowance = new Allowance(1, 1, 1);
        var entries = new AtomicInteger();
        var host = new OmniCpuDispatchHost() {
            @Override public int omniDispatch$executeNativeSingle(IPatternDetails selected, ICraftingProvider provider,
                    CraftingService crafting, IEnergyService energy, Level level) {
                assertSame(pattern, selected);
                assertSame(available, provider);
                assertEquals(0, allowance.singles);
                entries.incrementAndGet();
                return 1;
            }
        };

        assertFalse(OmniCapacityDispatcher.tryNativeSingle(host, allowance, pattern, busy, null, null, null));
        assertEquals(1, allowance.singles);
        assertFalse(OmniCapacityDispatcher.tryNativeSingle(host, new Allowance(1, 1, 0),
                pattern, available, null, null, null));
        assertEquals(0, entries.get());

        assertTrue(OmniCapacityDispatcher.tryNativeSingle(host, allowance, pattern, available, null, null, null));
        assertEquals(1, entries.get());
    }

    @Test void publicTerminalAcceptanceSurvivesProviderErrorAndKnownBackpressure() throws Exception {
        var host = new Host(10);
        host.own(CONTAINER, 10);
        host.own(MATERIAL, 10);
        var provider = new PublicProvider(delivery -> {
            assertEquals(host.id, delivery.request().craftingJobId());
            assertEquals(4, delivery.request().craftCount());
            delivery.accept(new OmniBatchDelivery.Receipt(OmniBatchDelivery.Ownership.PERSISTED_PROVIDER_QUEUE,
                    OmniBatchDelivery.Backpressure.SATURATED));
            throw new AssertionError("Terminal ownership was already reported");
        });
        var allowance = new Allowance(10, 32, 1);
        new OmniCapacityDispatcher().tick(host, allowance, service(provider, provider), new Energy(100).service, null);
        assertEquals(1, provider.submissions);
        assertEquals(0, provider.singles);
        assertEquals(n(4), allowance.accepted);
        assertEquals(1, provider.flushed);
        assertFalse(host.ledger.paused());
    }

    @Test void unresolvedPublicDeliveryKeepsCpuReservationAndPausesWithoutReplay() throws Exception {
        var host = new Host(10);
        host.own(CONTAINER, 10);
        host.own(MATERIAL, 10);
        var provider = new PublicProvider(delivery -> {});
        var service = service(provider);
        var network = new Energy(100);
        var dispatcher = new OmniCapacityDispatcher();
        var allowance = new Allowance(10, 32, 3);
        dispatcher.tick(host, allowance, service, network.service, null);
        dispatcher.tick(host, allowance, service, network.service, null);
        assertEquals(1, provider.submissions);
        assertEquals(0, provider.singles);
        assertEquals(BigInteger.ZERO, allowance.accepted);
        assertEquals(n(10), host.omniDispatch$remaining(host.pattern));
        assertEquals(n(6), host.ecoOmni$physicalAmount(CONTAINER));
        assertEquals(n(6), host.ecoOmni$physicalAmount(MATERIAL));
        assertEquals(n(4), host.ledger.available(host.waiting, null, OUTPUT));
        assertTrue(host.ledger.paused());
    }

    @Test void exactEndpointGetsOnePrototypeAndNoPhysicalChargeForInfiniteKey() throws Exception {
        var count = BigInteger.ONE.shiftLeft(78);
        var host = new Host(1);
        host.tasks.put(host.pattern, count);
        host.exact = OmniExactCraftingState.create(Map.of(host.pattern, count), Map.of(CONTAINER, count));
        host.stock.insertWithoutNotification(host.inventory, MATERIAL, count);
        class DualProvider extends ExactProvider implements OmniBatchCraftingProvider {
            DualProvider(Host cpu, BigInteger requested) { super(cpu, requested); }
            @Override public OmniBatchAdmission prepareOmniBatch(OmniBatchProbe probe) {
                return fail("A long-only endpoint split a batch the exact endpoint could accept whole");
            }
        }
        var exact = new DualProvider(host, count);
        var allowance = new Allowance(Long.MAX_VALUE, 32, 0);
        new OmniCapacityDispatcher().tick(host, allowance, service(exact), new Energy(Double.MAX_VALUE).service, null);
        assertEquals(1, exact.submissions);
        assertEquals(0, exact.singles);
        assertEquals(count, allowance.accepted);
        assertTrue(host.tasks.isEmpty());
        assertEquals(count, host.ledger.available(host.waiting, host.exact, OUTPUT));
        assertEquals(BigInteger.ZERO, host.ecoOmni$physicalAmount(CONTAINER));
        assertEquals(BigInteger.ZERO, host.ecoOmni$physicalAmount(MATERIAL));
    }

    @Test void ordinaryOrderCanSubmitItsWholeStockToANativeExactProvider() throws Exception {
        int count = 100_000;
        var host = new Host(count);
        host.own(CONTAINER, count);
        host.own(MATERIAL, count);
        var provider = new ExactProvider(host, n(count));
        new OmniCapacityDispatcher().tick(host, new Allowance(Long.MAX_VALUE, 32, 0), service(provider),
                new Energy(2.0 * count).service, null);
        assertEquals(1, provider.submissions);
        assertEquals(0, provider.singles);
        assertTrue(host.tasks.isEmpty());
        assertEquals(BigInteger.ZERO, host.ecoOmni$physicalAmount(MATERIAL));
        assertEquals(n(count), host.ledger.available(host.waiting, null, OUTPUT));
    }

    @Test void oneCatalystSupportsAWholeBatchAndIsReturnedOnceEvenAfterARejectedHandoff() throws Exception {
        int count = 100_000;
        var host = new Host(count, new EcoMolecularTestPattern(CONTAINER, key -> key));
        host.own(CONTAINER, 1);
        host.own(MATERIAL, count);
        var network = new Energy(count + 1);
        class Machine extends MolecularProvider {
            int pushes;
            @Override public boolean pushPattern(IPatternDetails pattern, KeyCounter[] inputs) {
                var batch = MolecularBatchDispatchContext.current(pattern, inputs);
                assertNotNull(batch);
                assertEquals(host.id, batch.craftingId());
                assertEquals(count, batch.craftCount());
                assertEquals(1, inputs[0].get(CONTAINER));
                assertEquals(count, inputs[1].get(MATERIAL));
                assertEquals(1, batch.reusablePlan().expectedRemainders(count).get(CONTAINER));
                assertEquals(BigInteger.ONE, host.ledger.available(host.waiting, null, CONTAINER));
                return ++pushes == 2;
            }
        }
        var machine = new Machine();
        var service = service(machine);
        var dispatcher = new OmniCapacityDispatcher();
        var level = EcoMolecularTestPattern.level();
        dispatcher.tick(host, new Allowance(Long.MAX_VALUE, 32, 0), service, network.service, level);
        assertEquals(BigInteger.ONE, host.ecoOmni$physicalAmount(CONTAINER));
        assertEquals(n(count), host.ecoOmni$physicalAmount(MATERIAL));
        assertEquals(BigInteger.ZERO, host.ledger.available(host.waiting, null, OUTPUT));
        dispatcher.tick(host, new Allowance(Long.MAX_VALUE, 32, 0), service, network.service, level);
        assertEquals(2, machine.pushes);
        assertTrue(host.tasks.isEmpty());
        assertEquals(BigInteger.ZERO, host.ecoOmni$physicalAmount(CONTAINER));
        assertEquals(BigInteger.ZERO, host.ecoOmni$physicalAmount(MATERIAL));
        assertEquals(n(count), host.ledger.available(host.waiting, null, OUTPUT));
        assertEquals(BigInteger.ONE, host.ledger.available(host.waiting, null, CONTAINER));
        assertEquals(count + 1.0, network.paid);
    }

    @Test void separateRefundCapacityLimitsTheActualCatalystBatch() throws Exception {
        var host = new Host(100_000, new EcoMolecularTestPattern(CONTAINER, key -> key));
        host.own(CONTAINER, 1);
        host.own(MATERIAL, 100_000);
        var machine = new MolecularProvider() {
            @Override public boolean molecularmanipulator$canBufferRefund(IPatternDetails pattern, KeyCounter refund) {
                return refund.get(MATERIAL) <= 31_337;
            }
            @Override public boolean pushPattern(IPatternDetails pattern, KeyCounter[] inputs) {
                assertEquals(1, inputs[0].get(CONTAINER));
                assertEquals(31_337, inputs[1].get(MATERIAL));
                return true;
            }
        };
        var allowance = new Allowance(Long.MAX_VALUE, 32, 0);
        new OmniCapacityDispatcher().tick(host, allowance, service(machine), new Energy(200_000).service,
                EcoMolecularTestPattern.level());
        assertEquals(n(31_337), allowance.accepted);
        assertEquals(n(68_663), host.ecoOmni$physicalAmount(MATERIAL));
        assertEquals(BigInteger.ONE, host.ledger.available(host.waiting, null, CONTAINER));
    }

    @Test void wearProofRetainsTheWholeOrderUntilTheMachineCanAcceptIt() throws Exception {
        int crafts = 4_097;
        var tool = EcoMolecularTestPattern.tool(0, crafts, UUID.randomUUID());
        var host = new Host(crafts, new EcoMolecularTestPattern(tool, key -> EcoMolecularTestPattern.worn(key, crafts)));
        host.own(tool, 1);
        host.own(MATERIAL, crafts);
        var network = new Energy(crafts + 1);
        var machine = new MolecularProvider() {
            boolean proofReady;
            int submissions;

            @Override public ReusableValidation molecularmanipulator$validateReusableBatch(
                    IPatternDetails pattern, MolecularReusableBatchPlan plan, UUID jobId) {
                assertEquals(host.id, jobId);
                assertEquals(crafts, plan.craftCount());
                return proofReady ? ReusableValidation.READY : ReusableValidation.PENDING;
            }

            @Override public boolean pushPattern(IPatternDetails pattern, KeyCounter[] inputs) {
                var batch = MolecularBatchDispatchContext.current(pattern, inputs);
                assertNotNull(batch);
                assertTrue(batch.requiresReusableProof());
                assertEquals(crafts, batch.craftCount());
                assertEquals(1, inputs[0].get(tool));
                assertEquals(crafts, inputs[1].get(MATERIAL));
                submissions++;
                return true;
            }
        };
        var service = service(machine);
        var dispatcher = new OmniCapacityDispatcher();
        var level = EcoMolecularTestPattern.level();
        dispatcher.tick(host, new Allowance(Long.MAX_VALUE, 32, 1), service, network.service, level);
        assertEquals(0, machine.submissions);
        assertEquals(n(crafts), host.omniDispatch$remaining(host.pattern));
        assertEquals(BigInteger.ONE, host.ecoOmni$physicalAmount(tool));
        assertEquals(n(crafts), host.ecoOmni$physicalAmount(MATERIAL));
        assertEquals(BigInteger.ZERO, host.ledger.available(host.waiting, null, OUTPUT));
        assertEquals(0.0, network.paid);

        machine.proofReady = true;
        dispatcher.tick(host, new Allowance(Long.MAX_VALUE, 32, 1), service, network.service, level);
        assertEquals(1, machine.submissions);
        assertTrue(host.tasks.isEmpty());
        assertEquals(BigInteger.ZERO, host.ecoOmni$physicalAmount(tool));
        assertEquals(BigInteger.ZERO, host.ecoOmni$physicalAmount(MATERIAL));
        assertEquals(n(crafts), host.ledger.available(host.waiting, null, OUTPUT));
        assertEquals(crafts + 1.0, network.paid);
    }

    @Test void independentContainersAreChargedAndReturnedPerCopy() throws Exception {
        var host = new Host(100_000, new EcoMolecularTestPattern(CONTAINER, key -> RETURNED));
        host.own(CONTAINER, 100_000);
        host.own(MATERIAL, 100_000);
        var machine = new MolecularProvider() {
            @Override public long molecularmanipulator$getBatchLimit(IPatternDetails pattern, KeyCounter outputs) {
                return outputs.get(RETURNED) == 0 ? 100_000 : 80_000;
            }
            @Override public boolean pushPattern(IPatternDetails pattern, KeyCounter[] inputs) {
                assertEquals(80_000, inputs[0].get(CONTAINER));
                assertEquals(80_000, MolecularRemainderContext.expected(pattern, inputs).get(RETURNED));
                return true;
            }
        };
        var allowance = new Allowance(Long.MAX_VALUE, 32, 0);
        new OmniCapacityDispatcher().tick(host, allowance, service(machine), new Energy(200_000).service,
                EcoMolecularTestPattern.level());
        assertEquals(n(80_000), allowance.accepted);
        assertEquals(n(20_000), host.ecoOmni$physicalAmount(CONTAINER));
        assertEquals(n(80_000), host.ledger.available(host.waiting, null, RETURNED));
    }

    @Test void inputlessJobUsesTheNativeCapacityContractWhenAvailable() throws Exception {
        var host = new Host(10, new IPatternDetails() {
            @Override public appeng.api.stacks.AEItemKey getDefinition() { return MATERIAL; }
            @Override public IInput[] getInputs() { return new IInput[0]; }
            @Override public List<GenericStack> getOutputs() { return List.of(new GenericStack(OUTPUT, 1)); }
        });
        var provider = new PublicProvider(delivery -> fail("Inputless recipe entered the public batch endpoint"));
        var allowance = new Allowance(10, 32, 1);
        new OmniCapacityDispatcher().tick(host, allowance, service(provider), new Energy(0).service, null);
        assertEquals(1, provider.singles);
        assertEquals(0, provider.submissions);
        assertEquals(BigInteger.ONE, allowance.accepted);
        assertEquals(BigInteger.ONE, host.ledger.available(host.waiting, null, OUTPUT));

        var generator = new ExactProvider(host, n(9)) {
            @Override public BigInteger getMaximumBigIntegerCrafts(IPatternDetails pattern, KeyCounter[] unit, BigInteger limit) {
                assertEquals(0, unit.length);
                return limit;
            }
            @Override public boolean pushBigIntegerCraftingPattern(IPatternDetails pattern, BigInteger crafts,
                    KeyCounter[] unit, Object token) {
                assertEquals(n(9), crafts);
                assertEquals(0, unit.length);
                assertSame(host.token, token);
                return true;
            }
        };
        new OmniCapacityDispatcher().tick(host, new Allowance(Long.MAX_VALUE, 32, 0), service(generator), new Energy(0).service, null);
        assertTrue(host.tasks.isEmpty());
        assertEquals(n(9), host.confirmed);
        assertEquals(n(10), host.ledger.available(host.waiting, null, OUTPUT));
    }

    private static BigInteger n(long value) { return BigInteger.valueOf(value); }

    /** Drives the real CPU host with the stored FE available to a tier-four furnace each tick. */
    static List<BigInteger> dispatchFurnace(EcoOmniPlanCpuAccess cpu, IPatternDetails base, int... storedFE) throws Exception {
        var batches = new java.util.ArrayList<BigInteger>();
        class Furnace extends Provider implements OmniBigIntegerCraftingProvider {
            int stored;
            @Override public boolean usesNativeBigIntegerBatch() { return true; }
            @Override public BigInteger getMaximumBigIntegerCrafts(IPatternDetails pattern, KeyCounter[] inputs,
                    BigInteger requested) {
                assertSame(base, pattern);
                assertEquals(1, inputs[0].get(MATERIAL));
                return requested.min(n(stored / 1250));
            }
            @Override public boolean pushBigIntegerCraftingPattern(IPatternDetails pattern, BigInteger count,
                    KeyCounter[] inputs) {
                assertSame(base, pattern);
                stored -= count.intValueExact() * 1250;
                assertTrue(stored >= 0);
                batches.add(count);
                return true;
            }
        }
        var fixture = new OmniCapacityDispatcherTest();
        fixture.enableCapacity();
        try {
            var dispatcher = new OmniCapacityDispatcher();
            var furnace = new Furnace();
            var crafting = service(furnace);
            var energy = new Energy(1_000_000);
            for (int stored : storedFE) {
                furnace.stored = stored;
                dispatcher.tick(cpu, new Allowance(Long.MAX_VALUE, 64, 0), crafting, energy.service, null);
            }
            return batches;
        } finally {
            fixture.restoreCapacity();
        }
    }

    private static OmniCapacityAdmission admission(BigInteger maximum, Function<BigInteger, BigInteger> submit) {
        return new OmniCapacityAdmission() {
            @Override public BigInteger maximumCrafts() { return maximum; }
            @Override public BigInteger submit(BigInteger crafts) { return submit.apply(crafts); }
        };
    }

    private static Service service(ICraftingProvider... providers) throws Exception {
        var field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        var service = (Service) ((sun.misc.Unsafe) field.get(null)).allocateInstance(Service.class);
        service.providers = List.of(providers);
        return service;
    }

    private static final class Service extends CraftingService {
        List<ICraftingProvider> providers;
        Service() { super(null, null, null); }
        @Override public Iterable<ICraftingProvider> getProviders(IPatternDetails pattern) { return providers; }
    }

    private static class Provider implements ICraftingProvider, OmniPostAccountingOutputProvider {
        int singles, flushed;
        @Override public List<IPatternDetails> getAvailablePatterns() { return List.of(); }
        @Override public boolean isBusy() { return false; }
        @Override public boolean pushPattern(IPatternDetails pattern, KeyCounter[] inputHolder) {
            singles++;
            return true;
        }
        @Override public void flushOutputsAfterCpuAccounting() { flushed++; }
    }

    private abstract static class MolecularProvider extends Provider implements MolecularBatchCraftingProvider {
        @Override public boolean molecularmanipulator$supportsBatching(IPatternDetails pattern) { return true; }
        @Override public boolean molecularmanipulator$supportsReusableBatching(IPatternDetails pattern) { return true; }
    }

    private static final class Target extends Provider implements OmniCapacityTarget {
        private final Function<OmniCapacityRequest, OmniCapacityAdmission> prepare;
        int preparations;
        Target(Function<OmniCapacityRequest, OmniCapacityAdmission> prepare) { this.prepare = prepare; }
        @Override public OmniCapacityAdmission omniDispatch$prepareTarget(OmniCapacityRequest request) {
            preparations++;
            return prepare.apply(request);
        }
    }

    private static final class PublicProvider extends Provider implements OmniBatchCraftingProvider {
        private final Consumer<OmniBatchDelivery> commit;
        int submissions;
        PublicProvider(Consumer<OmniBatchDelivery> commit) { this.commit = commit; }
        @Override public OmniBatchAdmission prepareOmniBatch(OmniBatchProbe probe) {
            assertFalse(probe.oneCraftInputs().isEmpty());
            return new OmniBatchAdmission() {
                @Override public long maxCrafts() { return 4; }
                @Override public void commit(OmniBatchDelivery delivery) {
                    submissions++;
                    commit.accept(delivery);
                }
            };
        }
    }

    private static class ExactProvider extends Provider implements OmniBigIntegerCraftingProvider {
        private final Host host;
        private final BigInteger count;
        int submissions;
        ExactProvider(Host host, BigInteger count) { this.host = host; this.count = count; }
        @Override public boolean usesNativeBigIntegerBatch() { return true; }
        @Override public BigInteger getMaximumBigIntegerCrafts(IPatternDetails pattern, KeyCounter[] unit, BigInteger limit) {
            assertEquals(count, limit);
            assertEquals(1, unit[0].get(CONTAINER));
            unit[0].clear();
            return limit;
        }
        @Override public boolean pushBigIntegerCraftingPattern(IPatternDetails pattern, BigInteger crafts, KeyCounter[] unit) {
            return fail("Exact dispatch omitted the CPU token");
        }
        @Override public boolean pushBigIntegerCraftingPattern(IPatternDetails pattern, BigInteger crafts,
                KeyCounter[] unit, Object token) {
            submissions++;
            assertSame(host.token, token);
            assertEquals(count, crafts);
            assertEquals(1, unit[0].get(CONTAINER));
            return true;
        }
    }

    private static final class Energy {
        double stored, paid;
        final IEnergyService service = (IEnergyService) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{IEnergyService.class}, (proxy, method, args) -> {
                    assertEquals("extractAEPower", method.getName());
                    double taken = Math.min(stored, (double) args[0]);
                    if (args[1] == Actionable.MODULATE) {
                        stored -= taken;
                        paid += taken;
                    }
                    return taken;
                });
        Energy(double stored) { this.stored = stored; }
    }

    private static final class Allowance implements OmniDispatchAllowance {
        private long copies;
        private int work;
        int singles;
        BigInteger accepted = BigInteger.ZERO;
        Allowance(long copies, int work, int singles) { this.copies = copies; this.work = work; this.singles = singles; }
        @Override public boolean capacityMode() { return true; }
        @Override public long remainingCopies() { return copies; }
        @Override public boolean tryWork() { if (work == 0) return false; work--; return true; }
        @Override public boolean trySingle() { if (singles == 0) return false; singles--; return true; }
        @Override public void recordAccepted(BigInteger crafts) {
            accepted = accepted.add(crafts);
            if (copies != Long.MAX_VALUE) copies -= crafts.longValueExact();
        }
        @Override public void close() {}
    }

    private static final class Host implements EcoOmniPlanCpuAccess {
        final UUID id = UUID.randomUUID();
        BigInteger confirmed;
        final ExactBatchToken token = count -> confirmed = count;
        final IPatternDetails pattern;
        final Map<IPatternDetails, Object> tasks = new LinkedHashMap<>();
        final OmniCpuDispatchLedger ledger = new OmniCpuDispatchLedger();
        final OmniExactInventory stock = new OmniExactInventory();
        final ListCraftingInventory inventory = new ListCraftingInventory(ignored -> {});
        final ListCraftingInventory waiting = new ListCraftingInventory(ignored -> {});
        OmniExactCraftingState exact;

        Host(long count) { this(count, new EcoMolecularTestPattern(CONTAINER, ignored -> null)); }
        Host(long count, IPatternDetails pattern) { this.pattern = pattern; tasks.put(pattern, n(count)); }
        void own(AEKey key, long amount) { stock.insertWithoutNotification(inventory, key, n(amount)); }
        @Override public boolean omniDispatch$enabled() { return true; }
        @Override public boolean omniDispatch$stopped() { return ledger.paused(); }
        @Override public UUID omniDispatch$jobId() { return id; }
        @Override public boolean omniDispatch$exactOrder() { return exact != null; }
        @Override public ICraftingInventory omniDispatch$physicalView() { return stock.wrap(inventory); }
        @Override public OmniCpuDispatchLedger.Energy omniDispatch$dispatchEnergy() { return ledger.energy(); }
        @Override public ExactBatchToken omniDispatch$bigIntegerToken(Map<AEKey, BigInteger> outputsPerCraft) { return token; }
        @Override public BigInteger omniDispatch$remaining(IPatternDetails pattern) {
            return (BigInteger) tasks.getOrDefault(pattern, BigInteger.ZERO);
        }
        @Override public Lease omniDispatch$reserveExact(Map<AEKey, BigInteger> inputs) {
            return OmniCpuDispatchLedger.reserve(stock, inventory, inputs);
        }
        @Override public Accounting omniDispatch$stage(OmniCpuDispatchReceipt receipt) {
            return ledger.stage(waiting, exact, receipt, actual -> {
                var remaining = omniDispatch$remaining(actual.pattern()).subtract(actual.crafts());
                if (remaining.signum() == 0) tasks.remove(actual.pattern());
                else tasks.put(actual.pattern(), remaining);
            });
        }
        @Override public void omniDispatch$markDirty() {}
        @Override public void omniDispatch$pause(OmniCpuDispatchReceipt receipt, String reason) { ledger.pause(reason); }
        @Override public OmniExactCraftingState ecoOmni$exactState() { return exact; }
        @Override public void ecoOmni$installExactState(OmniExactCraftingState state) { exact = state; }
        @Override public Map<IPatternDetails, Object> ecoOmni$tasks() { return tasks; }
        @Override public BigInteger ecoOmni$physicalAmount(AEKey key) { return stock.amount(inventory, key); }
        @Override public void ecoOmni$storePhysical(AEKey key, BigInteger amount) { stock.insertWithoutNotification(inventory, key, amount); }
        @Override public void ecoOmni$queueEmitted(AEKey key, BigInteger amount) { throw new UnsupportedOperationException(); }
        @Override public void ecoOmni$restoreRefundSnapshot(CompoundTag data, HolderLookup.Provider registries) {
            throw new UnsupportedOperationException();
        }
    }
}
