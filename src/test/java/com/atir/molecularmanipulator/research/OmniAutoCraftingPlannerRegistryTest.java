package com.atir.molecularmanipulator.research;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.CraftingPlan;
import com.atir.molecularmanipulator.api.crafting.OmniAutoCraftingPlannerRegistry;
import com.google.common.collect.ImmutableSet;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Future;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class OmniAutoCraftingPlannerRegistryTest {
    static {
        if (net.neoforged.fml.loading.LoadingModList.get() == null) {
            net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        }
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    private final List<String> registeredIds = new ArrayList<>();

    @AfterEach
    void cleanup() {
        registeredIds.forEach(OmniAutoCraftingPlannerRegistry::unregister);
        registeredIds.clear();
    }

    @Test
    void respectsAdapterPriorityAndFallsBackToCraftingService() {
        var order = new ArrayList<String>();
        var target = AEItemKey.of(Items.DIAMOND);
        Future<ICraftingPlan> expected = CompletableFuture.completedFuture(emptyPlan(target, 16));
        Future<ICraftingPlan> servicePlan = CompletableFuture.completedFuture(emptyPlan(target, 16));

        register("low", 10, (level, crafting, requester, source, what, amount, strategy) -> {
            order.add("low");
            return expected;
        });
        register("high_decline", 100, (level, crafting, requester, source, what, amount, strategy) -> {
            order.add("high_decline");
            return null;
        });

        var crafting = stubCraftingService(servicePlan, order);
        var result = OmniAutoCraftingPlannerRegistry.beginCalculation(
                stubLevel(), crafting, stubRequester(), IActionSource.empty(),
                target, 16, CalculationStrategy.CRAFT_LESS);

        assertSame(expected, result);
        assertEquals(List.of("high_decline", "low"), order);

        OmniAutoCraftingPlannerRegistry.unregister("low");
        order.clear();

        var fallback = OmniAutoCraftingPlannerRegistry.beginCalculation(
                stubLevel(), crafting, stubRequester(), IActionSource.empty(),
                target, 16, CalculationStrategy.CRAFT_LESS);
        assertSame(servicePlan, fallback);
        assertEquals(List.of("high_decline", "service"), order);
    }

    @Test
    void preventsRecursiveAdapterReentry() {
        var order = new ArrayList<String>();
        var target = AEItemKey.of(Items.EMERALD);
        Future<ICraftingPlan> servicePlan = CompletableFuture.completedFuture(emptyPlan(target, 8));

        register("reentrant", 50, (level, crafting, requester, source, what, amount, strategy) -> {
            order.add("reentrant");
            return OmniAutoCraftingPlannerRegistry.beginCalculation(
                    level, crafting, requester, source, what, amount, strategy);
        });

        var result = OmniAutoCraftingPlannerRegistry.beginCalculation(
                stubLevel(), stubCraftingService(servicePlan, order), stubRequester(),
                IActionSource.empty(), target, 8, CalculationStrategy.CRAFT_LESS);

        assertSame(servicePlan, result);
        assertEquals(List.of("reentrant", "service"), order);
    }

    @Test
    void registersMultiCraftingTrackerAccessorInMixinsConfig() throws Exception {
        var json = Files.readString(Path.of("src/main/resources/molecularmanipulator.mixins.json"));
        assertTrue(json.contains("\"MultiCraftingTrackerAccessor\""));
    }

    private void register(String id, int priority, OmniAutoCraftingPlannerRegistry.Planner planner) {
        registeredIds.add(id);
        OmniAutoCraftingPlannerRegistry.register(id, priority, planner);
    }

    private static ICraftingPlan emptyPlan(AEKey key, long amount) {
        return new CraftingPlan(new GenericStack(key, amount), 1, false, false,
                new KeyCounter(), new KeyCounter(), new KeyCounter(), Map.of());
    }

    private static Level stubLevel() {
        try {
            var field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            var unsafe = (sun.misc.Unsafe) field.get(null);
            return (Level) unsafe.allocateInstance(net.minecraft.server.level.ServerLevel.class);
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    private static ICraftingService stubCraftingService(Future<ICraftingPlan> plan, List<String> calls) {
        return (ICraftingService) Proxy.newProxyInstance(
                ICraftingService.class.getClassLoader(),
                new Class<?>[]{ICraftingService.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("beginCraftingCalculation")) {
                        calls.add("service");
                        return plan;
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
    }

    private static ICraftingRequester stubRequester() {
        return new ICraftingRequester() {
            @Override
            public ImmutableSet<ICraftingLink> getRequestedJobs() {
                return ImmutableSet.of();
            }

            @Override
            public long insertCraftedItems(ICraftingLink link, AEKey what, long amount,
                    appeng.api.config.Actionable mode) {
                return 0;
            }

            @Override
            public void jobStateChange(ICraftingLink link) {
            }

            @Override
            public IGridNode getActionableNode() {
                return null;
            }
        };
    }
}
