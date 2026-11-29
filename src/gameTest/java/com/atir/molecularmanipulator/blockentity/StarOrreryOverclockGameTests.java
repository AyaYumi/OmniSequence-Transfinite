package com.atir.molecularmanipulator.blockentity;

import appeng.api.config.Actionable;
import appeng.api.networking.GridHelper;
import appeng.blockentity.grid.AENetworkedBlockEntity;
import appeng.blockentity.storage.MEChestBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.me.helpers.MachineSource;
import com.atir.molecularmanipulator.ae2.StarSignalKey;
import com.atir.molecularmanipulator.building.BuildingType;
import com.atir.molecularmanipulator.registry.ModContent;
import com.atir.molecularmanipulator.starcomputation.StarComputationNetwork;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("molecularmanipulator")
@PrefixGameTestTemplate(false)
public final class StarOrreryOverclockGameTests {
    @GameTest(template = ServerRegressionFixture.TEMPLATE, timeoutTicks = 300, batch = "orrery_overclock")
    public static void savedOverclockResumesAfterStructureAndNetworkStartup(GameTestHelper helper) {
        var fixture = new ServerRegressionFixture(helper);
        for (var entry : BuildingType.STAR_ORRERY_L1.template()) {
            fixture.place(fixture.origin.offset(entry.offset()), entry.state());
        }
        var original = (StarComputationEngineCoreBlockEntity) fixture.level.getBlockEntity(fixture.origin);
        var powerPos = fixture.origin.east(64);
        var power = fixture.place(powerPos, AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState(),
                AENetworkedBlockEntity.class);
        var chest = fixture.place(powerPos.east(), AEBlocks.ME_CHEST.block().defaultBlockState(), MEChestBlockEntity.class);
        chest.setCell(new ItemStack(ModContent.STAR_SIGNAL_STORAGE_CELL.get()));
        var restored = new StarComputationEngineCoreBlockEntity[1];
        long[] savedBalance = {0};
        var signal = StarSignalKey.INSTANCE;
        var registries = fixture.level.registryAccess();

        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(original.getMainNode().isReady()
                        && power.getMainNode().isReady() && chest.getMainNode().isReady(), "AE2 nodes have initialized"))
                .thenExecute(() -> GridHelper.createConnection(original.getMainNode().getNode(), power.getMainNode().getNode()))
                .thenWaitUntil(() -> helper.assertTrue(original.getEffectiveLevel() == 1 && original.getMainNode().isActive()
                        && chest.getMainNode().isActive() && original.getMainNode().getGrid() == chest.getMainNode().getGrid(),
                        "The verified L1 Orrery shares a powered grid with its signal cell"))
                .thenExecute(() -> {
                    var grid = original.getMainNode().getGrid();
                    var storage = grid.getStorageService().getInventory();
                    helper.assertTrue(storage.insert(signal, 256, Actionable.MODULATE, new MachineSource(original)) == 256,
                            "The mounted signal cell accepts the overclock fuel");
                    original.toggleOverclock();
                    helper.assertTrue(StarComputationNetwork.forGrid(grid).overclocked(), "The original Orrery runs in paid overclock");
                    savedBalance[0] = original.getInfoBalance();

                    var saved = original.saveWithFullMetadata(registries);
                    var state = original.getBlockState();
                    fixture.level.removeBlockEntity(fixture.origin);
                    restored[0] = (StarComputationEngineCoreBlockEntity) BlockEntity.loadStatic(fixture.origin, state, saved, registries);
                    fixture.level.setBlockEntity(restored[0]);
                }).thenWaitUntil(() -> helper.assertTrue(restored[0].isFormed() && restored[0].getMainNode().isReady(),
                        "The loaded core ticks and revalidates the structure before its link reconnects"))
                .thenExecuteFor(5, () -> helper.assertTrue(restored[0].isOverclocked() && !restored[0].getMainNode().isActive()
                        && !restored[0].getBenefits().overclocked(),
                        "An offline startup keeps the switch enabled without an overclock benefit"))
                .thenExecute(() -> GridHelper.createConnection(restored[0].getMainNode().getNode(), power.getMainNode().getNode()))
                .thenWaitUntil(() -> helper.assertTrue(restored[0].getMainNode().isActive() && chest.getMainNode().isActive()
                        && restored[0].getMainNode().getGrid() == chest.getMainNode().getGrid(), "The loaded core rejoins its powered grid"))
                .thenExecute(() -> {
                    var core = restored[0];
                    var grid = core.getMainNode().getGrid();
                    var benefits = StarComputationNetwork.forGrid(grid);
                    long afterPayment = core.getInfoBalance();
                    helper.assertTrue(benefits.level() == 1 && benefits.overclocked() && savedBalance[0] - afterPayment == 2,
                            "The restored L1 overclock debits 2 bits on its first active tick");
                    helper.assertTrue(StarComputationNetwork.forGrid(grid).overclocked() && core.getInfoBalance() == afterPayment,
                            "Repeated queries in the same tick do not debit twice");
                    grid.getStorageService().getInventory().extract(signal, afterPayment, Actionable.MODULATE, new MachineSource(core));
                }).thenExecuteAfter(1, () -> {
                    var core = restored[0];
                    var benefits = StarComputationNetwork.forGrid(core.getMainNode().getGrid());
                    helper.assertTrue(benefits.level() == 1 && !benefits.overclocked() && !core.isOverclocked(),
                            "A real signal shortage switches off a resumed overclock and restores base benefits");
                }).thenSucceed();
    }
}
