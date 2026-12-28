package com.atir.molecularmanipulator.research;

import static org.junit.jupiter.api.Assertions.assertEquals;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class ResearchCycleSeedFloorsTest {
    static {
        if (net.neoforged.fml.loading.LoadingModList.get() == null) {
            net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        }
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test
    void retainsMinimumSeedForDirectGrowingSelfCycles() {
        var seed = key(Items.AMETHYST_SHARD);
        var dust = key(Items.REDSTONE);
        var patterns = Map.<AEKey, Collection<IPatternDetails>>of(
                seed, List.of(pattern(List.of(in(seed, 1), in(dust, 1)), List.of(out(seed, 2)))));

        assertEquals(1L, ResearchCycleSeedFloors.seedFloor(patterns::get, seed));
        assertEquals(0L, ResearchCycleSeedFloors.seedFloor(patterns::get, dust));
    }

    @Test
    void respectsMultiUnitAndMultiSlotSelfCycleSeedRequirements() {
        var seed = key(Items.AMETHYST_SHARD);
        var dust = key(Items.REDSTONE);
        var fourToEight = Map.<AEKey, Collection<IPatternDetails>>of(
                seed, List.of(pattern(List.of(in(seed, 4), in(dust, 1)), List.of(out(seed, 8)))));
        assertEquals(4L, ResearchCycleSeedFloors.seedFloor(fourToEight::get, seed));

        var twoSlotsToThree = Map.<AEKey, Collection<IPatternDetails>>of(
                seed, List.of(pattern(List.of(in(seed, 1), in(seed, 1), in(dust, 1)), List.of(out(seed, 3)))));
        assertEquals(2L, ResearchCycleSeedFloors.seedFloor(twoSlotsToThree::get, seed));
    }

    @Test
    void countsReusableContainerRemainderAsGrowingOutputAndIgnoresNonGrowingCatalysts() {
        var seed = key(Items.QUARTZ);
        var dust = key(Items.GLOWSTONE_DUST);
        var plate = key(Items.IRON_INGOT);

        var reusableDuplicator = Map.<AEKey, Collection<IPatternDetails>>of(
                seed, List.of(pattern(List.of(reusableIn(seed, 1), in(dust, 1)), List.of(out(seed, 1)))));
        assertEquals(1L, ResearchCycleSeedFloors.seedFloor(reusableDuplicator::get, seed));

        var nonGrowingCatalyst = Map.<AEKey, Collection<IPatternDetails>>of(
                seed, List.of(pattern(List.of(in(seed, 1), in(dust, 1)), List.of(out(seed, 1), out(plate, 1)))));
        assertEquals(0L, ResearchCycleSeedFloors.seedFloor(nonGrowingCatalyst::get, seed));
    }

    @Test
    void retainsSeedForMultiStepGrowingCyclesWithExactMinimumStartupAmount() {
        var a = key(Items.DIAMOND);
        var b = key(Items.EMERALD);
        var dust = key(Items.REDSTONE);

        // 1 A -> 1 B, 2 B + dust -> 3 A: requires 2 A to produce 2 B and fire the growing step.
        var patterns = Map.<AEKey, Collection<IPatternDetails>>of(
                b, List.of(pattern(List.of(in(a, 1)), List.of(out(b, 1)))),
                a, List.of(pattern(List.of(in(b, 2), in(dust, 1)), List.of(out(a, 3)))));

        assertEquals(2L, ResearchCycleSeedFloors.seedFloor(patterns::get, a));
        assertEquals(2L, ResearchCycleSeedFloors.seedFloor(patterns::get, b));
    }

    @Test
    void combinesDirectAndIndirectSeedCostsBeforeCheckingGrowth() {
        var a = key(Items.DIAMOND);
        var b = key(Items.EMERALD);
        var patterns = new HashMap<AEKey, Collection<IPatternDetails>>();
        patterns.put(b, List.of(pattern(List.of(in(a, 1)), List.of(out(b, 1)))));
        patterns.put(a, List.of(pattern(List.of(in(a, 1), in(b, 1)), List.of(out(a, 3)))));
        assertEquals(2L, ResearchCycleSeedFloors.seedFloor(patterns::get, a));

        patterns.put(a, List.of(pattern(List.of(in(a, 1), in(b, 1)), List.of(out(a, 2)))));
        assertEquals(0L, ResearchCycleSeedFloors.seedFloor(patterns::get, a));
    }

    @Test
    void externalSupplyOfOneIngredientDoesNotReplaceOtherRequiredSeeds() {
        var a = key(Items.DIAMOND);
        var b = key(Items.EMERALD);
        var ore = key(Items.DIAMOND_ORE);
        var grow = pattern(List.of(in(a, 1), in(b, 1)), List.of(out(a, 3)));
        var patterns = new HashMap<AEKey, Collection<IPatternDetails>>();
        patterns.put(b, List.of(pattern(List.of(in(a, 1)), List.of(out(b, 1))),
                pattern(List.of(in(ore, 1)), List.of(out(b, 1)))));
        patterns.put(a, List.of(grow));
        assertEquals(1L, ResearchCycleSeedFloors.seedFloor(patterns::get, a));
        patterns.put(a, List.of(grow, pattern(List.of(in(b, 1)), List.of(out(a, 1)))));
        assertEquals(0L, ResearchCycleSeedFloors.seedFloor(patterns::get, a));
    }

    @Test
    void mergesSharedIntermediateDemandBeforeRoundingToWholeBatches() {
        var a = key(Items.DIAMOND);
        var b = key(Items.EMERALD);
        var c = key(Items.QUARTZ);
        var patterns = Map.<AEKey, Collection<IPatternDetails>>of(
                b, List.of(pattern(List.of(in(a, 3)), List.of(out(b, 2)))),
                c, List.of(pattern(List.of(in(b, 1)), List.of(out(c, 1)))),
                a, List.of(pattern(List.of(in(b, 1), in(c, 1)), List.of(out(a, 4)))));
        assertEquals(3L, ResearchCycleSeedFloors.seedFloor(patterns::get, a));
    }

    @Test
    void usesWholeBatchesForStartupButExactRatiosForGrowth() {
        var a = key(Items.DIAMOND);
        var b = key(Items.EMERALD);
        var patterns = Map.<AEKey, Collection<IPatternDetails>>of(
                b, List.of(pattern(List.of(in(a, 3)), List.of(out(b, 2)))),
                a, List.of(pattern(List.of(in(a, 1), in(b, 1)), List.of(out(a, 3)))));
        assertEquals(4L, ResearchCycleSeedFloors.seedFloor(patterns::get, a));
    }

    @Test
    void selectsOnlyOneAlternativePerSlot() {
        var a = key(Items.DIAMOND);
        var b = key(Items.EMERALD);
        var either = input(a, 1, false, b);
        var patterns = Map.<AEKey, Collection<IPatternDetails>>of(
                b, List.of(pattern(List.of(in(a, 2)), List.of(out(b, 1)))),
                a, List.of(pattern(List.of(in(a, 1), either), List.of(out(a, 3)))));
        assertEquals(2L, ResearchCycleSeedFloors.seedFloor(patterns::get, a));
    }

    @Test
    void ignoresConservingCompactingAndUnpackingCycles() {
        var ingot = key(Items.IRON_INGOT);
        var block = key(Items.IRON_BLOCK);
        var patterns = Map.<AEKey, Collection<IPatternDetails>>of(
                block, List.of(pattern(List.of(in(ingot, 9)), List.of(out(block, 1)))),
                ingot, List.of(pattern(List.of(in(block, 1)), List.of(out(ingot, 9)))));

        assertEquals(0L, ResearchCycleSeedFloors.seedFloor(patterns::get, ingot));
        assertEquals(0L, ResearchCycleSeedFloors.seedFloor(patterns::get, block));
    }

    @Test
    void returnsZeroWhenCycleHasDirectOrIndirectAcyclicBootstrap() {
        var seed = key(Items.AMETHYST_SHARD);
        var dust = key(Items.REDSTONE);
        var intermediate = key(Items.GOLD_INGOT);
        var ore = key(Items.RAW_GOLD);

        var directBootstrap = Map.<AEKey, Collection<IPatternDetails>>of(
                seed, List.of(
                        pattern(List.of(in(seed, 1), in(dust, 1)), List.of(out(seed, 2))),
                        pattern(List.of(in(ore, 4)), List.of(out(seed, 1)))));
        assertEquals(0L, ResearchCycleSeedFloors.seedFloor(directBootstrap::get, seed));

        var indirectBootstrap = Map.<AEKey, Collection<IPatternDetails>>of(
                seed, List.of(
                        pattern(List.of(in(seed, 1), in(dust, 1)), List.of(out(seed, 2))),
                        pattern(List.of(in(intermediate, 1)), List.of(out(seed, 1)))),
                intermediate, List.of(pattern(List.of(in(ore, 1)), List.of(out(intermediate, 1)))));
        assertEquals(0L, ResearchCycleSeedFloors.seedFloor(indirectBootstrap::get, seed));
    }

    @Test
    void directSelfCycleFastPathIsUnaffectedByDeepUnrelatedCatalystSubtree() {
        var seed = key(Items.NETHER_STAR);
        var catalysts = List.of(
                key(Items.STONE), key(Items.COBBLESTONE), key(Items.DIRT), key(Items.SAND),
                key(Items.GRAVEL), key(Items.CLAY_BALL), key(Items.BRICK), key(Items.GLASS));
        var patterns = new HashMap<AEKey, Collection<IPatternDetails>>();
        patterns.put(seed, List.of(pattern(List.of(in(seed, 1), in(catalysts.getFirst(), 1)), List.of(out(seed, 2)))));
        for (int i = 0; i < catalysts.size() - 1; i++) {
            patterns.put(catalysts.get(i), List.of(
                    pattern(List.of(in(catalysts.get(i + 1), 1)), List.of(out(catalysts.get(i), 1)))));
        }

        assertEquals(1L, ResearchCycleSeedFloors.seedFloor(patterns::get, seed));
    }

    @Test
    void deductSeedFloorsReducesOnlyProtectedKeysAndNeverGoesNegative() {
        var cyclic = key(Items.AMETHYST_SHARD);
        var partial = key(Items.DIAMOND);
        var normal = key(Items.IRON_INGOT);

        var stock = Map.of(cyclic, 1L, partial, 100L, normal, 64L);
        var floors = Map.of(cyclic, 1L, partial, 4L);

        assertEquals(Map.of(partial, 96L, normal, 64L), MatterResearchProgress.deductSeedFloors(stock, floors));
    }

    private static AEItemKey key(Item item) {
        return AEItemKey.of(item);
    }

    private static GenericStack out(AEKey key, long amount) {
        return new GenericStack(key, amount);
    }

    private static IPatternDetails.IInput in(AEKey key, long amount) {
        return input(key, amount, false);
    }

    private static IPatternDetails.IInput reusableIn(AEKey key, long amount) {
        return input(key, amount, true);
    }

    private static IPatternDetails.IInput input(AEKey key, long amount, boolean reusable, AEKey... alternatives) {
        var options = new ArrayList<>(List.of(key));
        options.addAll(List.of(alternatives));
        return new IPatternDetails.IInput() {
            @Override
            public GenericStack[] getPossibleInputs() {
                return options.stream().map(k -> new GenericStack(k, 1)).toArray(GenericStack[]::new);
            }

            @Override
            public long getMultiplier() {
                return amount;
            }

            @Override
            public boolean isValid(AEKey candidate, Level level) {
                return options.contains(candidate);
            }

            @Override
            public AEKey getRemainingKey(AEKey template) {
                return reusable && key.equals(template) ? key : null;
            }
        };
    }

    private static IPatternDetails pattern(List<IPatternDetails.IInput> inputs, List<GenericStack> outputs) {
        var inputArray = new ArrayList<>(inputs).toArray(IPatternDetails.IInput[]::new);
        var outputList = List.copyOf(outputs);
        return new IPatternDetails() {
            @Override
            public AEItemKey getDefinition() {
                return AEItemKey.of(Items.PAPER);
            }

            @Override
            public IInput[] getInputs() {
                return inputArray;
            }

            @Override
            public List<GenericStack> getOutputs() {
                return outputList;
            }
        };
    }
}
