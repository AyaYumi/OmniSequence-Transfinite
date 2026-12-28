package com.atir.molecularmanipulator.blockentity;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.util.AEColor;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraftforge.gametest.*;

/**
 * One AdvancedAE CPU job with many steps that extract 79 inputs and then miss the last one, plus some ready steps.
 * The blocked steps use up the shared per-tick extraction slice, so every ready step is only sent if the start of
 * the task iteration moves.
 */
@GameTestHolder("molecularmanipulator")
@PrefixGameTestTemplate(false)
public final class AdvancedAEDispatchRotationGameTests {
    private static final BlockPos ORIGIN = new BlockPos(2000, 80, 160);
    private static final int BLOCKED = 160;
    private static final int READY = 40;
    private static final int FILLERS = 79;
    private static final int PROVIDERS = (BLOCKED + 8) / 9 + (READY + 8) / 9 + 2;

    @GameTest(template = "multiblock_dismantle_empty", timeoutTicks = 2400)
    public static void blockedTasksDoNotStarveReadyTasks(GameTestHelper helper) {
        helper.assertTrue(net.minecraftforge.fml.ModList.get().isLoaded("advanced_ae"), "AdvancedAE is required");
        var level = helper.getLevel();
        for (int x = ORIGIN.getX() >> 4; x <= (ORIGIN.getX() + 2 * PROVIDERS + 4) >> 4; x++) {
            level.setChunkForced(x, ORIGIN.getZ() >> 4, true);
            level.getChunk(x, ORIGIN.getZ() >> 4);
        }
        var providers = new ArrayList<PatternProviderBlockEntity>();
        var chests = new ArrayList<ChestBlockEntity>();
        var plan = new ArrayList<Future<ICraftingPlan>>();
        helper.startSequence()
                .thenExecuteAfter(5, () -> build(level, providers, chests))
                .thenExecuteAfter(95, () -> encode(level, providers))
                .thenExecuteAfter(40, () -> stock(helper))
                .thenExecuteAfter(60, () -> {
                    var source = source(level); // the calculation thread cannot look up block entities
                    plan.add(grid(level).getCraftingService().beginCraftingCalculation(level, () -> source,
                            key("final", 0), 1, CalculationStrategy.REPORT_MISSING_ITEMS));
                })
                .thenWaitUntil(() -> helper.assertTrue(plan.get(0).isDone(), "Crafting plan is still calculating"))
                .thenExecute(() -> submit(helper, plan.get(0)))
                .thenWaitUntil(() -> {
                    var sent = new java.util.BitSet(READY);
                    for (var chest : chests) {
                        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                            var stack = chest.getItem(slot);
                            if (!stack.hasTag() || !stack.getTag().getString("kind").equals("raw")) continue;
                            int index = stack.getTag().getInt("index");
                            helper.assertTrue(index >= 0 && index < READY && !sent.get(index) && stack.getCount() == 1,
                                    "Unexpected or duplicate input: " + index);
                            sent.set(index);
                        }
                    }
                    helper.assertTrue(sent.cardinality() == READY, "Ready steps sent: " + sent.cardinality() + " of " + READY);
                })
                .thenSucceed();
    }

    private static void build(ServerLevel level, List<PatternProviderBlockEntity> providers,
            List<ChestBlockEntity> chests) {
        for (var pos : BlockPos.betweenClosed(ORIGIN.offset(-1, -2, -1), ORIGIN.offset(2 * PROVIDERS + 4, 2, 4))) {
            if (level.getBlockEntity(pos) instanceof Clearable old) old.clearContent();
            level.removeBlock(pos, false);
        }
        block(level, at(0, 0, 1), "ae2:controller");
        block(level, at(0, 0, 0), "ae2:creative_energy_cell");
        block(level, at(1, 0, 0), "ae2:drive");
        // A quantum core only connects above and below.
        cable(level, at(1, 0, 1));
        cable(level, at(1, -1, 1));
        cable(level, at(2, -1, 1));
        block(level, at(2, 0, 1), "advanced_ae:quantum_core");
        for (int x = 1; x <= 2 * PROVIDERS + 2; x++) cable(level, at(x, 0, 2));
        for (int i = 0; i < PROVIDERS; i++) {
            var pos = at(4 + 2 * i, 0, 3);
            block(level, pos, "ae2:pattern_provider");
            block(level, pos.above(), "minecraft:chest");
            providers.add((PatternProviderBlockEntity) level.getBlockEntity(pos));
            chests.add((ChestBlockEntity) level.getBlockEntity(pos.above()));
        }
    }

    private static void encode(ServerLevel level, List<PatternProviderBlockEntity> providers) {
        for (int i = 0; i < 5; i++) drive(level).getInternalInventory().setItemDirect(i, AEItems.ITEM_CELL_256K.stack());
        // Blocked steps: every filler is stocked, the gate item never comes back from its chest.
        var inputs = new ArrayList<AEItemKey>();
        for (int i = 0; i < FILLERS; i++) inputs.add(key("filler", i));
        inputs.add(key("gate", 0));
        var blocked = new ArrayList<AEItemKey>();
        for (int i = 0; i < BLOCKED; i++) {
            blocked.add(key("blocked", i));
            encode(providers.get(i / 9), i % 9, inputs, blocked.get(i), 1);
        }
        int next = (BLOCKED + 8) / 9;
        var ready = new ArrayList<AEItemKey>();
        for (int i = 0; i < READY; i++) {
            ready.add(key("ready", i));
            encode(providers.get(next + i / 9), i % 9, List.of(key("raw", i)), ready.get(i), 1);
        }
        next += (READY + 8) / 9;
        encode(providers.get(next), 0, List.of(key("stone", 0)), key("gate", 0), BLOCKED);
        // One final output that needs every blocked and ready step.
        var sums = providers.get(next + 1);
        encode(sums, 0, blocked.subList(0, 80), key("sum", 0), 1);
        encode(sums, 1, blocked.subList(80, BLOCKED), key("sum", 1), 1);
        encode(sums, 2, ready, key("sum", 2), 1);
        encode(sums, 3, List.of(key("sum", 0), key("sum", 1), key("sum", 2)), key("final", 0), 1);
        providers.forEach(provider -> provider.getLogic().updatePatterns());
    }

    private static void encode(PatternProviderBlockEntity provider, int slot, List<AEItemKey> inputs, AEItemKey output,
            long amount) {
        provider.getLogic().getPatternInv().setItemDirect(slot, PatternDetailsHelper.encodeProcessingPattern(
                inputs.stream().map(input -> new GenericStack(input, 1)).toArray(GenericStack[]::new),
                new GenericStack[] {new GenericStack(output, amount)}));
    }

    private static void stock(GameTestHelper helper) {
        var level = helper.getLevel();
        var storage = grid(level).getStorageService().getInventory();
        long stored = 0;
        for (int i = 0; i < FILLERS; i++)
            stored += storage.insert(key("filler", i), BLOCKED, Actionable.MODULATE, source(level));
        for (int i = 0; i < READY; i++) stored += storage.insert(key("raw", i), 1, Actionable.MODULATE, source(level));
        stored += storage.insert(key("stone", 0), 1, Actionable.MODULATE, source(level));
        helper.assertTrue(stored == (long) FILLERS * BLOCKED + READY + 1, "Network must hold all materials: " + stored);
    }

    private static void submit(GameTestHelper helper, Future<ICraftingPlan> future) {
        var level = helper.getLevel();
        try {
            var plan = future.get();
            var result = grid(level).getCraftingService().submitJob(plan, null, null, false, source(level));
            helper.assertTrue(result.successful(), "Job not submitted: " + result.errorCode());
        } catch (InterruptedException | ExecutionException error) {
            throw new IllegalStateException(error);
        }
    }

    private static AEItemKey key(String kind, int index) {
        var stack = new ItemStack(Items.PAPER);
        stack.getOrCreateTag().putString("kind", kind);
        stack.getOrCreateTag().putInt("index", index);
        return AEItemKey.of(stack);
    }

    private static BlockPos at(int x, int y, int z) {
        return ORIGIN.offset(x, y, z);
    }

    private static void block(ServerLevel level, BlockPos pos, String id) {
        level.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.get(new ResourceLocation(id)).defaultBlockState());
    }

    private static void cable(ServerLevel level, BlockPos pos) {
        // Dense cable: the providers need more channels than a glass cable carries.
        PartHelper.setPart(level, pos, null, null, AEParts.SMART_DENSE_CABLE.item(AEColor.TRANSPARENT));
    }

    private static DriveBlockEntity drive(ServerLevel level) {
        return (DriveBlockEntity) level.getBlockEntity(at(1, 0, 0));
    }

    private static IGrid grid(ServerLevel level) {
        return drive(level).getMainNode().getGrid();
    }

    private static IActionSource source(ServerLevel level) {
        return IActionSource.ofMachine(drive(level));
    }
}
