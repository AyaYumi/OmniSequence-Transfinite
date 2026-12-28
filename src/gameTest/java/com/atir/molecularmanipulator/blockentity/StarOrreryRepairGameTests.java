package com.atir.molecularmanipulator.blockentity;

import appeng.api.config.Actionable;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.me.helpers.PlayerSource;
import com.atir.molecularmanipulator.building.BuildingType;
import com.atir.molecularmanipulator.menu.StarComputationEngineMenu;
import com.atir.molecularmanipulator.registry.ModContent;
import com.atir.molecularmanipulator.registry.WirelessContent;
import com.atir.molecularmanipulator.starcomputation.StarComputationInteraction;
import com.atir.molecularmanipulator.starcomputation.StarComputationNetwork;
import com.atir.molecularmanipulator.starcomputation.StarOrreryFoundation;
import java.util.ArrayList;
import java.util.function.Consumer;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("molecularmanipulator")
@PrefixGameTestTemplate(false)
public final class StarOrreryRepairGameTests {
    private static StarComputationEngineCoreBlockEntity build(ServerRegressionFixture site, BuildingType type) {
        for (var entry : type.template()) site.place(site.origin.offset(entry.offset()), entry.state());
        var core = (StarComputationEngineCoreBlockEntity) site.level.getBlockEntity(site.origin);
        core.refreshStructureNow();
        return core;
    }

    @GameTest(template = ServerRegressionFixture.TEMPLATE, timeoutTicks = 400, batch = "orrery_repair")
    public static void incompleteShellOpensAndUsesWirelessStorageOnlyForRepairs(GameTestHelper helper) {
        var site = new ServerRegressionFixture(helper);
        var core = build(site, BuildingType.STAR_ORRERY_L3);
        var player = site.player("repair-wireless", site.origin);
        var hub = site.place(site.origin.east(64), WirelessContent.HUB.get().defaultBlockState(), SequenceWirelessHubBlockEntity.class);
        hub.setOwner(player);
        site.place(hub.getBlockPos().east(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        var drive = site.place(hub.getBlockPos().west(), AEBlocks.DRIVE.block().defaultBlockState(), DriveBlockEntity.class);
        drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
        var base = StarOrreryFoundation.position(site.origin, Direction.NORTH, StarOrreryFoundation.members().getFirst());
        var key = AEItemKey.of(site.level.getBlockState(base).getBlock().asItem());
        var source = new PlayerSource(player);
        var menu = new StarComputationEngineMenu[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(core.getLitRings() == 3 && hub.isOnline()
                && drive.getMainNode().isActive(), "The physical hub, power and drive come online"))
                .thenExecute(() -> {
                    site.place(base, Blocks.AIR.defaultBlockState());
                    site.place(site.origin.above(), Blocks.AIR.defaultBlockState());
                    site.place(site.origin.east(), Blocks.AIR.defaultBlockState());
                    core.refreshStructureNow();
                    var casing = site.origin.below();
                    helper.assertTrue(!core.isFormed() && StarComputationInteraction.gridHost(site.level, casing)
                            .getGridNode(Direction.DOWN) == null, "Loose casing is not a grid host");
                    StarComputationInteraction.open(site.level, casing, player);
                    helper.assertTrue(player.containerMenu instanceof StarComputationEngineMenu, "Loose shell opens the core");
                    menu[0] = (StarComputationEngineMenu) player.containerMenu;
                    menu[0].receiveClientAction("entropy_reclaim", "");
                    helper.assertTrue(menu[0].actionResult == StarComputationEngineMenu.ActionResult.STRUCTURE_INCOMPLETE
                            && !menu[0].reclaimArmed, "Incomplete core cannot arm reclaim");
                    var storage = drive.getMainNode().getGrid().getStorageService().getInventory();
                    helper.assertTrue(storage.insert(key, 2, Actionable.MODULATE, source) == 2, "Seed a finite disk");
                    menu[0].receiveClientAction("wireless_open", "true");
                    menu[0].receiveClientAction("wireless_connect", "\"" + hub.getHubId() + "\"");
                    helper.assertTrue(core.getWirelessLink().isBound(), "Menu binds the team hub while damaged");
                }).thenWaitUntil(() -> helper.assertTrue(core.getMainNode().isActive()
                        && core.getMainNode().getGrid() == drive.getMainNode().getGrid(), "Wireless repair grid connects"))
                .thenExecute(() -> {
                    var grid = core.getMainNode().getGrid();
                    helper.assertTrue(StarComputationNetwork.best(grid) == null && StarComputationNetwork.unlockMask(grid) == 0
                            && StarComputationNetwork.researchIds(grid).isEmpty(), "No benefits while incomplete");
                    player.getInventory().setItem(0, new ItemStack(ModContent.STAR_COMPUTATION_ENGINE_CASING.get()));
                    player.getInventory().setItem(1, new ItemStack(ModContent.STAR_COMPUTATION_OBSERVATION_PORT.get()));
                    menu[0].receiveClientAction("entropy_refresh", "");
                    var scope = menu[0].repairSummary.scope(3);
                    helper.assertTrue(scope.body() == 2 && scope.base() == 1 && scope.available() == 3,
                            "The summary includes the permitted ME shortfall");
                    menu[0].receiveClientAction("orrery_repair", "3");
                    helper.assertTrue(core.isFormed() && core.getLitRings() == 3 && player.getInventory().isEmpty()
                            && grid.getStorageService().getInventory().extract(key, 2, Actionable.SIMULATE, source) == 1,
                            "Exactly one plinth and both backpack blocks restore the original engine");
                }).thenSucceed();
    }

    @GameTest(template = ServerRegressionFixture.TEMPLATE, timeoutTicks = 300, batch = "orrery_repair")
    public static void alignmentAndFullCreativeInventoryRollback(GameTestHelper helper) {
        var site = new ServerRegressionFixture(helper);
        var core = build(site, BuildingType.STAR_ORRERY_L3);
        var player = site.player("repair-align", site.origin);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(core.getLitRings() == 3, "Original orientation verified"))
                .thenExecute(() -> {
                    var pos = site.origin.above();
                    site.place(pos, Blocks.AIR.defaultBlockState());
                    core.refreshStructureNow();
                    site.place(site.origin, core.getBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));
                    site.place(StarOrreryRings.slot(site.origin, Direction.NORTH, 3, 0),
                            ModContent.QUANTUM_STAR_POSITION_ANCHOR.get().defaultBlockState());
                    helper.assertTrue(!core.alignFacing(player), "L1-L3 and an equatorial L4 anchor cannot distinguish north from south");
                    for (int i = 1; i < 9; i++) {
                        site.place(StarOrreryRings.slot(site.origin, Direction.NORTH, 3, i),
                                ModContent.QUANTUM_STAR_POSITION_ANCHOR.get().defaultBlockState());
                    }
                    helper.assertTrue(core.alignFacing(player) && core.getBlockState().getValue(HorizontalDirectionalBlock.FACING)
                            == Direction.NORTH && !core.alignFacing(player), "Only a unique better facing may be applied");
                    player.setGameMode(GameType.CREATIVE);
                    var item = ModContent.STAR_COMPUTATION_ENGINE_CASING.get().asItem();
                    player.getInventory().setItem(0, new ItemStack(item));
                    Consumer<BlockEvent.EntityPlaceEvent> deny = event -> {
                        if (event.getEntity() != player || !pos.equals(event.getPos())) return;
                        for (int i = 0; i < player.getInventory().items.size(); i++) {
                            player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
                        }
                        event.setCanceled(true);
                    };
                    var drops = new ArrayList<ItemEntity>();
                    Consumer<EntityJoinLevelEvent> observe = event -> {
                        if (event.getLevel() == site.level && event.getEntity() instanceof ItemEntity drop
                                && drop.distanceToSqr(player) < 25) drops.add(drop);
                    };
                    NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, observe);
                    NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, deny);
                    try {
                        var result = core.repairStructure(0, false, player);
                        helper.assertTrue("permission".equals(result.failure()) && site.level.isEmptyBlock(pos), "Canceled creative write is undone");
                    } finally {
                        NeoForge.EVENT_BUS.unregister(deny);
                        NeoForge.EVENT_BUS.unregister(observe);
                    }
                    helper.assertTrue(drops.size() == 1 && drops.getFirst().getItem().is(item)
                            && drops.getFirst().getItem().getCount() == 1 && drops.getFirst().isAddedToLevel(),
                            "A full creative inventory drops the exact refund: " + drops.stream().map(ItemEntity::getItem).toList());
                    drops.getFirst().discard();
                }).thenSucceed();
    }

    @GameTest(template = ServerRegressionFixture.TEMPLATE, batch = "orrery_repair")
    public static void alignmentRecoversRotatedCoreEvenWithLitInnerRings(GameTestHelper helper) {
        var site = new ServerRegressionFixture(helper);
        var core = build(site, BuildingType.STAR_ORRERY_L3);
        var player = site.player("align-lit", site.origin);
        for (int i = 0; i < StarOrreryRings.slotCount(3); i++) {
            site.place(StarOrreryRings.slot(site.origin, Direction.NORTH, 3, i),
                    ModContent.QUANTUM_STAR_POSITION_ANCHOR.get().defaultBlockState());
        }
        core.refreshStructureNow();
        helper.assertTrue(core.getLitRings() == 4, "A complete fourth ring distinguishes opposite facings");
        for (var facing : new Direction[]{Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            StarComputationEngineCoreBlockEntity.resetShell(site.level, site.origin);
            site.place(site.origin, core.getBlockState().setValue(HorizontalDirectionalBlock.FACING, facing));
            core.refreshStructureNow();
            helper.assertTrue(core.getLitRings() == (facing == Direction.SOUTH ? 3 : 1), "Symmetric rings light at " + facing);
            helper.assertTrue(StarOrreryRepair.suggest(core).facing() == Direction.NORTH && core.alignFacing(player),
                    "The original facing must be offered even with lit rings at " + facing);
            helper.assertTrue(core.getLitRings() == 4 && !core.alignFacing(player), "Alignment immediately restores all rings");
        }
        helper.succeed();
    }

    @GameTest(template = ServerRegressionFixture.TEMPLATE, timeoutTicks = 300, batch = "orrery_repair")
    public static void certifiedRingsAndAtomicBatches(GameTestHelper helper) {
        var site = new ServerRegressionFixture(helper);
        var core = build(site, BuildingType.STAR_ORRERY_L3);
        for (int ring = 3; ring < 9; ring++) for (int slot = 0; slot < StarOrreryRings.slotCount(ring); slot++) {
            site.place(StarOrreryRings.slot(site.origin, Direction.NORTH, ring, slot),
                    StarComputationEngineCoreBlockEntity.starOrreryAnchorFor(ring).defaultBlockState());
        }
        var player = site.player("repair-rings", site.origin);
        var inventory = player.getInventory();
        var inner = StarOrreryRings.slot(site.origin, Direction.NORTH, 1, 3);
        var middle = StarOrreryRings.slot(site.origin, Direction.NORTH, 3, 4);
        var outer = StarOrreryRings.slot(site.origin, Direction.NORTH, 6, 5);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(core.getLitRings() == 9, "All physical rings exist"))
                .thenExecute(() -> {
                    helper.assertTrue(core.repairStructure(9, false, player).failure() != null, "Physical L9 cannot bypass L3 certification");
                    for (int level = 4; level <= 9; level++) {
                        helper.assertTrue(core.startUpgrade(level, player), "Certify each level using its actual rule");
                        if (level == 6) {
                            site.place(middle, Blocks.AIR.defaultBlockState());
                            inventory.setItem(0, new ItemStack(ModContent.QUANTUM_STAR_POSITION_ANCHOR.get()));
                            helper.assertTrue(core.repairStructure(6, false, player).placed() == 1 && core.getCertifiedLevel() == 6,
                                    "Repair L6 without certifying existing outer rings");
                        }
                    }
                    site.place(inner, Blocks.AIR.defaultBlockState());
                    site.place(middle, Blocks.AIR.defaultBlockState());
                    site.place(outer, Blocks.STONE.defaultBlockState());
                    inventory.setItem(0, new ItemStack(ModContent.REFERENCE_STAR_POSITION_ANCHOR.get()));
                    inventory.setItem(1, new ItemStack(ModContent.QUANTUM_STAR_POSITION_ANCHOR.get()));
                    var blocked = core.repairStructure(9, true, player);
                    helper.assertTrue("space".equals(blocked.failure()) && outer.equals(blocked.position())
                            && site.level.getBlockState(outer).is(Blocks.STONE), "Obstructions block even a partial batch");
                    var projection = StarOrreryRepair.projection(core, player, 9);
                    helper.assertTrue(projection.size() == 3 && projection.stream().filter(p -> p.conflict()).count() == 1
                            && projection.stream().anyMatch(p -> p.conflict() && outer.equals(p.position())),
                            "The delta contains two vacancies and one marked obstruction, no correct positions");
                    site.place(outer, Blocks.AIR.defaultBlockState());
                    Consumer<BlockEvent.EntityPlaceEvent> cancel = event -> {
                        if (event.getEntity() == player && middle.equals(event.getPos())) event.setCanceled(true);
                    };
                    NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, cancel);
                    try {
                        var result = core.repairStructure(9, true, player);
                        helper.assertTrue("permission".equals(result.failure()) && middle.equals(result.position())
                                && site.level.isEmptyBlock(inner) && site.level.isEmptyBlock(middle)
                                && inventory.getItem(0).getCount() == 1 && inventory.getItem(1).getCount() == 1,
                                "Second placement cancellation rolls back both blocks and both materials");
                    } finally { NeoForge.EVENT_BUS.unregister(cancel); }
                    helper.assertTrue(core.repairStructure(9, true, player).placed() == 2 && core.getLitRings() == 6,
                            "Partial retry restores the inner prefix");
                    inventory.setItem(0, new ItemStack(ModContent.TERMINAL_STAR_POSITION_ANCHOR.get(), 2));
                    helper.assertTrue(core.repairStructure(9, false, player).placed() == 1 && core.getLitRings() == 9
                            && core.getCertifiedLevel() == 9 && core.getUpgradeEnergy() == 0 && inventory.getItem(0).getCount() == 1,
                            "Only the outstanding L7 socket is charged when restoring L9");
                }).thenSucceed();
    }
}
