package com.atir.molecularmanipulator.integration.ae2;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.helpers.externalstorage.GenericStackInv;
import appeng.helpers.patternprovider.PatternProviderTarget;
import appeng.me.storage.ExternalStorageFacade;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PatternInputCapacityTest {
    static {
        net.neoforged.testframework.junit.EphemeralTestServerProvider.grabServer();
    }

    @Test
    void findsTheLastFittingBatchPastAHoleInOrderedInsertion() {
        var first = AEItemKey.of(Items.DIAMOND);
        var repeated = AEItemKey.of(Items.COAL);
        var other = AEItemKey.of(Items.GOLD_INGOT);
        var inputs = List.of(new GenericStack(first, 1), new GenericStack(repeated, 2),
                new GenericStack(other, 1), new GenericStack(repeated, 1));
        var slots = new ItemStacksResourceHandler(5);
        slots.set(0, ItemResource.of(first.toStack()), 24);
        slots.set(3, ItemResource.of(other.toStack()), 1);
        slots.set(4, ItemResource.of(first.toStack()), 62);

        // At 22–32 copies gold claims the empty slot needed by the second coal offer.
        // At 33–40 copies the first coal offer claims both empties and gold uses slot 3.
        assertEquals(21, PatternInputCapacity.limitItems(slots, inputs, 32));
        assertEquals(33, PatternInputCapacity.limitItems(slots, inputs, 33));
        assertEquals(40, PatternInputCapacity.limitItems(slots, inputs, Long.MAX_VALUE));
        assertEquals(24, slots.getAmountAsInt(0));
    }

    @Test
    void anIntSizedNativePassLetsAnotherKeyClaimTheLastEmptySlot() {
        var coal = AEItemKey.of(Items.COAL);
        var gold = AEItemKey.of(Items.GOLD_INGOT);
        long coalUnits = (long) Integer.MAX_VALUE + 2;
        int empties = Math.toIntExact(Math.ceilDiv(coalUnits, 64L));
        var goldStack = gold.toStack(1);
        // The inventory has more than an int of actual item room without an array of empty stacks.
        var slots = new ItemStacksResourceHandler(0) {
            @Override public int size() { return empties + 1; }
            @Override public ItemResource getResource(int slot) { return slot == empties ? ItemResource.of(goldStack) : ItemResource.EMPTY; }
            @Override public long getAmountAsLong(int slot) { return slot == empties ? 1 : 0; }
            @Override public long getCapacityAsLong(int slot, ItemResource resource) { return 64; }
        };
        assertEquals(coalUnits, PatternInputCapacity.limitItems(slots, List.of(new GenericStack(coal, 1)), coalUnits));
        assertEquals(0, PatternInputCapacity.limitItems(slots,
                List.of(new GenericStack(coal, coalUnits), new GenericStack(gold, 1)), 1));
    }

    @Test
    void agreesWithNativeInsertionForMixedStackLimitsAndRepeatedKeys() {
        var random = new Random(0x2EA21L);
        var keys = List.of(AEItemKey.of(Items.COAL), AEItemKey.of(Items.GOLD_INGOT), AEItemKey.of(Items.ENDER_PEARL));
        for (int trial = 0; trial < 60; trial++) {
            var original = new ItemStacksResourceHandler(random.nextInt(2, 12));
            for (int slot = 0; slot < original.size(); slot++) {
                if (random.nextBoolean()) {
                    var key = keys.get(random.nextInt(keys.size()));
                    original.set(slot, ItemResource.of(key.toStack()), random.nextInt(key.getMaxStackSize()) + 1);
                }
            }
            var inputs = new ArrayList<GenericStack>();
            int entries = random.nextInt(2, 7);
            for (int i = 0; i < entries; i++) {
                inputs.add(new GenericStack(keys.get(random.nextInt(keys.size())), random.nextInt(1, 8)));
            }
            int expected = 0;
            for (int copies = 1; copies <= 40; copies++) {
                if (nativeFits(original, inputs, copies)) expected = copies;
            }
            assertEquals(expected, PatternInputCapacity.limitItems(original, inputs, 40), "Inventory " + trial);
        }
    }

    private static boolean nativeFits(ItemStacksResourceHandler original, List<GenericStack> inputs, int copies) {
        var inventory = new ItemStacksResourceHandler(original.copyToList());
        var target = ExternalStorageFacade.ofItemHandler(inventory);
        for (var input : inputs) {
            long amount = input.amount() * copies;
            if (target.insert(input.what(), amount, Actionable.MODULATE, IActionSource.empty()) != amount) return false;
        }
        return true;
    }

    @Test
    void configuredInterfaceAccountsForSharedSlotsAndRepeatedOffersInOrder() {
        var first = AEItemKey.of(Items.DIAMOND);
        var repeated = AEItemKey.of(Items.COAL);
        var other = AEItemKey.of(Items.GOLD_INGOT);
        var inputs = List.of(new GenericStack(first, 1), new GenericStack(repeated, 2),
                new GenericStack(other, 1), new GenericStack(repeated, 1));
        var storage = new GenericStackInv(Set.of(first.getType()), null, GenericStackInv.Mode.STORAGE, 6) {
            @Override public boolean isAllowedIn(int slot, AEKey key) { return slot < 5; }
        };
        storage.setStack(0, new GenericStack(first, 24));
        storage.setStack(3, new GenericStack(other, 1));
        storage.setStack(4, new GenericStack(first, 62));
        assertEquals(21, PatternInputCapacity.limitInterface(storage, inputs, 32));
        assertEquals(40, PatternInputCapacity.limitInterface(storage, inputs, Long.MAX_VALUE / 3));
        assertEquals(24, storage.getAmount(0));
    }

    @Test
    void configuredInterfaceUsesTheLargestOfferThatWillNotOverflowAnOccupiedSlot() {
        var water = AEFluidKey.of(Fluids.WATER);
        var storage = new GenericStackInv(Set.of(water.getType()), null, GenericStackInv.Mode.STORAGE, 1);
        storage.setCapacity(water.getType(), Long.MAX_VALUE);
        storage.setStack(0, new GenericStack(water, 3));
        assertEquals(Long.MAX_VALUE - 3, PatternInputCapacity.limitInterface(storage,
                List.of(new GenericStack(water, 1)), Long.MAX_VALUE));
        assertEquals(3, storage.getAmount(0));
    }

    @Test
    void roundsALongProbeToACompleteRepresentableOfferAndRechecksIt() {
        var probes = new ArrayList<Long>();
        var adapter = new PatternProviderTarget() {
            @Override public long insert(AEKey what, long amount, Actionable mode) {
                assertEquals(Actionable.SIMULATE, mode);
                probes.add(amount);
                return Math.min(amount, Long.MAX_VALUE - 2);
            }
            @Override public boolean containsPatternInput(Set<AEKey> keys) { throw new AssertionError(); }
        };
        long whole = (Long.MAX_VALUE - 2) / 3;
        assertEquals(whole, PatternInputCapacity.probe(adapter, new GenericStack(AEItemKey.of(Items.COAL), 3),
                Long.MAX_VALUE));
        assertEquals(List.of(Long.MAX_VALUE - 1, whole * 3), probes);
    }
}
