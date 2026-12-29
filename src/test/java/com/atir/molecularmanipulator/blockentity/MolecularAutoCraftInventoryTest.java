package com.atir.molecularmanipulator.blockentity;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.crafting.execution.CraftingCpuHelper;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MolecularAutoCraftInventoryTest {
    static {
        net.neoforged.testframework.junit.EphemeralTestServerProvider.grabServer();
    }

    private static final AEKey LOG = AEItemKey.of(Items.OAK_LOG);

    @Test void adjacentLimitsResumeOneScanAndNeverReuseStockAfterWrite() {
        var handler = new ItemStacksResourceHandler(4096) {
            int reads;
            @Override public ItemResource getResource(int slot) { reads++; return super.getResource(slot); }
        };
        handler.set(0, ItemResource.of(Items.STICK), 4);
        handler.set(1, ItemResource.of(Items.OAK_LOG), 12);
        handler.set(4095, ItemResource.of(Items.STICK), 5);
        var stock = new AdjacentOutputStock(List.of(handler));
        var stick = AEItemKey.of(Items.STICK);
        var log = AEItemKey.of(Items.OAK_LOG);
        stock.track(stick);
        stock.track(log);
        assertEquals(3, stock.count(log, 3));
        assertEquals(2, handler.reads);
        assertEquals(9, stock.count(stick, 100));
        assertEquals(12, stock.count(log, 100));
        assertEquals(4096, handler.reads);
        handler.set(0, ItemResource.EMPTY, 0);
        var fresh = new AdjacentOutputStock(List.of(handler));
        fresh.track(stick);
        assertEquals(5, fresh.count(stick, 100));
    }

    @Test void adjacentLimitsKeepLongAmountsFromResourceHandlers() {
        long stored = (long) Integer.MAX_VALUE + 42;
        var handler = new ItemStacksResourceHandler(1) {
            @Override public long getAmountAsLong(int slot) { return stored; }
        };
        handler.set(0, ItemResource.of(Items.STICK), 1);
        var stock = new AdjacentOutputStock(List.of(handler));
        var stick = AEItemKey.of(Items.STICK);
        stock.track(stick);
        assertEquals(stored, stock.count(stick, Long.MAX_VALUE));
    }

    @Test
    void adjacentLimitsDistinguishComponentsAndFailClosedOnBrokenHandlers() {
        var handler = new ItemStacksResourceHandler(3) {
            @Override public ItemResource getResource(int slot) {
                if (slot == 2) throw new IllegalStateException("Unavailable inventory");
                return super.getResource(slot);
            }
        };
        var named = new ItemStack(Items.STICK, 4);
        named.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("special"));
        handler.set(0, ItemResource.of(named), named.getCount());
        handler.set(1, ItemResource.of(Items.STICK), 2);
        var stock = new AdjacentOutputStock(List.of(handler));
        var stick = AEItemKey.of(Items.STICK);
        var special = AEItemKey.of(named);
        stock.track(stick);
        stock.track(special);
        assertEquals(4, stock.count(special, 4));
        assertEquals(10, stock.count(stick, 10));
        assertEquals(20, stock.count(special, 20));
    }

    @Test
    void repeatedPatternsUseSharedIndexInsteadOfEnumeratingMountedStorage() {
        var stock = new Stock();
        var index = new KeyCounter();
        index.add(LOG, 100);
        stock.amounts.put(LOG, 100);
        for (int slot = 0; slot < 9; slot++) {
            var inventory = inventory(stock, index, LOG, 0);
            for (int query = 0; query < 9; query++) {
                assertEquals(List.of(LOG), candidates(inventory.findFuzzyTemplates(LOG)));
            }
        }
        assertEquals(0, stock.enumerations);
        assertEquals(100, stock.amounts.getLong(LOG));
    }

    @Test
    void reserveProbeIsBoundedAndSimulationDoesNotQueryTwice() {
        var stock = new Stock();
        stock.amounts.put(LOG, 1000);
        var inventory = inventory(stock, new KeyCounter(), LOG, 5);
        assertEquals(3, inventory.extract(LOG, 3, Actionable.SIMULATE));
        assertEquals(1, stock.probes);
        assertEquals(8, stock.lastProbe);
        stock.amounts.put(LOG, 6);
        assertEquals(1, inventory.extract(LOG, 3, Actionable.MODULATE));
        assertEquals(5, stock.amounts.getLong(LOG));
        assertEquals(2, stock.probes);
    }

    @Test
    void exactKeyInsertedAfterIndexRefreshIsAvailableImmediately() {
        var stock = new Stock();
        stock.amounts.put(LOG, 12);
        var inventory = inventory(stock, new KeyCounter(), LOG, 5);
        assertEquals(List.of(LOG), candidates(inventory.findFuzzyTemplates(LOG)));
        assertEquals(7, inventory.extract(LOG, 100, Actionable.MODULATE));
        assertEquals(5, stock.amounts.getLong(LOG));
    }

    @Test
    void staleHighIndexCountCannotSpendProtectedOrAlreadyConsumedInputs() {
        var stock = new Stock();
        stock.amounts.put(LOG, 12);
        var index = new KeyCounter();
        index.add(LOG, 1_000_000);
        var inventory = inventory(stock, index, LOG, 5);
        assertEquals(7, inventory.extract(LOG, 100, Actionable.SIMULATE));
        assertEquals(12, stock.amounts.getLong(LOG));
        assertEquals(7, inventory.extract(LOG, 100, Actionable.MODULATE));
        assertEquals(0, inventory.extract(LOG, 100, Actionable.MODULATE));
        assertEquals(5, stock.amounts.getLong(LOG));
        assertEquals(1_000_000, index.get(LOG));
    }

    @Test
    void staleLowIndexCountDoesNotHideLiveStockAboveReserve() {
        var stock = new Stock();
        stock.amounts.put(LOG, 100);
        var index = new KeyCounter();
        index.add(LOG, 1);
        var inventory = inventory(stock, index, LOG, 20);
        assertEquals(List.of(LOG), candidates(inventory.findFuzzyTemplates(LOG)));
        assertEquals(80, inventory.extract(LOG, Long.MAX_VALUE, Actionable.MODULATE));
        assertEquals(20, stock.amounts.getLong(LOG));
    }

    @Test
    void fuzzyVariantsRemainAvailableAndAe2StillValidatesEachCandidate() {
        var fresh = AEItemKey.of(Items.DIAMOND_PICKAXE);
        var stack = new ItemStack(Items.DIAMOND_PICKAXE);
        stack.set(DataComponents.DAMAGE, 7);
        var damaged = AEItemKey.of(stack);
        var stock = new Stock();
        stock.amounts.put(damaged, 3);
        var index = new KeyCounter();
        index.add(damaged, 3);
        index.add(LOG, 100);
        var input = input(fresh);
        var inventory = new MolecularAutoCrafter.ProtectedNetworkCraftingInventory(
                stock, () -> index, IActionSource.empty(), new IPatternDetails.IInput[]{input},
                new long[]{0}, null, (key, amount) -> fail("Unexpected refund"));
        assertEquals(List.of(fresh, damaged), candidates(inventory.findFuzzyTemplates(fresh)));
        var selected = new ArrayList<AEKey>();
        for (var template : CraftingCpuHelper.getValidItemTemplates(inventory, input, null)) {
            selected.add(template.key());
        }
        assertEquals(List.of(fresh), selected, "Fuzzy membership cannot bypass recipe validity");
        assertEquals(0, stock.enumerations);
    }

    @Test
    void acceptedFuzzyVariantUsesLiveReserveEvenWhenSharedIndexOverstatesStock() {
        var fresh = AEItemKey.of(Items.DIAMOND_PICKAXE);
        var stack = new ItemStack(Items.DIAMOND_PICKAXE);
        stack.set(DataComponents.DAMAGE, 7);
        var damaged = AEItemKey.of(stack);
        var stock = new Stock();
        stock.amounts.put(damaged, 12);
        var index = new KeyCounter();
        index.add(damaged, 1_000_000);
        var input = new IPatternDetails.IInput() {
            @Override public GenericStack[] getPossibleInputs() { return new GenericStack[]{new GenericStack(fresh, 1)}; }
            @Override public long getMultiplier() { return 1; }
            @Override public boolean isValid(AEKey candidate, Level level) { return damaged.equals(candidate); }
            @Override public AEKey getRemainingKey(AEKey template) { return null; }
        };
        var inventory = new MolecularAutoCrafter.ProtectedNetworkCraftingInventory(
                stock, () -> index, IActionSource.empty(), new IPatternDetails.IInput[]{input},
                new long[]{5}, null, (key, amount) -> fail("Unexpected refund"));
        long extracted = 0;
        for (var template : CraftingCpuHelper.getValidItemTemplates(inventory, input, null)) {
            assertEquals(damaged, template.key());
            extracted += CraftingCpuHelper.extractTemplates(inventory, template, 100);
        }
        assertEquals(7, extracted);
        assertEquals(0, stock.amounts.getLong(fresh));
        assertEquals(5, stock.amounts.getLong(damaged));
        assertEquals(1_000_000, index.get(damaged));
        assertEquals(0, stock.enumerations);
    }

    @Test
    void indexRefreshAndLiveExtractionRemainVisibleToAnExistingWrapper() {
        var stock = new Stock();
        var index = new KeyCounter();
        var inventory = inventory(stock, index, LOG, 0);
        assertEquals(0, inventory.extract(LOG, 1, Actionable.MODULATE));
        stock.amounts.put(LOG, 4);
        index.add(LOG, 4);
        assertEquals(List.of(LOG), candidates(inventory.findFuzzyTemplates(LOG)));
        assertEquals(4, inventory.extract(LOG, 4, Actionable.MODULATE));
        assertEquals(4, index.get(LOG), "Never mutate AE2's shared counter");
    }

    @Test
    void unavailableIndexStillAllowsExactLiveInputsWithoutAFullScan() {
        var stock = new Stock();
        stock.amounts.put(LOG, 10);
        var inventory = new MolecularAutoCrafter.ProtectedNetworkCraftingInventory(
                stock, () -> { throw new IllegalStateException("Listing unavailable"); },
                IActionSource.empty(), new IPatternDetails.IInput[]{input(LOG)}, new long[]{2},
                null, (key, amount) -> fail("Unexpected refund"));
        assertEquals(List.of(LOG), candidates(inventory.findFuzzyTemplates(LOG)));
        assertEquals(8, inventory.extract(LOG, 10, Actionable.MODULATE));
        assertEquals(0, stock.enumerations);
    }

    @Test
    void partialInputRefundStillTransfersOnlyUnacceptedItemsToEscrow() {
        var stock = new Stock();
        stock.insertionLimit = 3;
        var refunds = new Object2LongOpenHashMap<AEKey>();
        var inventory = new MolecularAutoCrafter.ProtectedNetworkCraftingInventory(
                stock, KeyCounter::new, IActionSource.empty(), new IPatternDetails.IInput[]{input(LOG)},
                new long[]{0}, null, (key, amount) -> refunds.addTo(key, amount));
        inventory.insert(LOG, 10, Actionable.SIMULATE);
        assertEquals(0, stock.amounts.getLong(LOG));
        inventory.insert(LOG, 10, Actionable.MODULATE);
        assertEquals(3, stock.amounts.getLong(LOG));
        assertEquals(7, refunds.getLong(LOG));
    }

    private static MolecularAutoCrafter.ProtectedNetworkCraftingInventory inventory(
            Stock stock, KeyCounter index, AEKey key, long reserve) {
        return new MolecularAutoCrafter.ProtectedNetworkCraftingInventory(stock, () -> index,
                IActionSource.empty(), new IPatternDetails.IInput[]{input(key)}, new long[]{reserve},
                null, (what, amount) -> fail("Unexpected refund"));
    }

    private static IPatternDetails.IInput input(AEKey key) {
        return new IPatternDetails.IInput() {
            @Override public GenericStack[] getPossibleInputs() { return new GenericStack[]{new GenericStack(key, 1)}; }
            @Override public long getMultiplier() { return 1; }
            @Override public boolean isValid(AEKey candidate, Level level) { return key.equals(candidate); }
            @Override public AEKey getRemainingKey(AEKey template) { return null; }
        };
    }

    private static List<AEKey> candidates(Iterable<AEKey> values) {
        var result = new ArrayList<AEKey>();
        values.forEach(result::add);
        return result;
    }

    private static final class Stock implements MEStorage {
        final Object2LongOpenHashMap<AEKey> amounts = new Object2LongOpenHashMap<>();
        int enumerations;
        int probes;
        long lastProbe;
        long insertionLimit = Long.MAX_VALUE;

        @Override
        public long insert(AEKey key, long amount, Actionable mode, IActionSource source) {
            long accepted = Math.min(amount, insertionLimit);
            if (mode == Actionable.MODULATE) amounts.addTo(key, accepted);
            return accepted;
        }

        @Override
        public long extract(AEKey key, long amount, Actionable mode, IActionSource source) {
            if (mode == Actionable.SIMULATE) { probes++; lastProbe = amount; }
            long accepted = Math.min(amount, amounts.getLong(key));
            if (mode == Actionable.MODULATE) amounts.addTo(key, -accepted);
            return accepted;
        }

        @Override
        public void getAvailableStacks(KeyCounter counter) {
            enumerations++;
            fail("Passive pattern must use AE2's shared candidate index");
        }

        @Override
        public net.minecraft.network.chat.Component getDescription() {
            return net.minecraft.network.chat.Component.literal("Auto-crafter indexed inventory test");
        }
    }
}
