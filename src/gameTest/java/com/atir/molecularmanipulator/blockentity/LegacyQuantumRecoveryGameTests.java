package com.atir.molecularmanipulator.blockentity;

import com.atir.molecularmanipulator.util.TagIo;
import appeng.api.ids.AEComponents;
import appeng.core.definitions.AEItems;
import appeng.util.inv.AppEngInternalInventory;
import com.atir.molecularmanipulator.registry.ModContent;
import java.util.ArrayList;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

public final class LegacyQuantumRecoveryGameTests {

    public static void pendingRefundSurvivesResavesAndCancelledDrop(GameTestHelper helper) {
        var site = new ServerRegressionFixture(helper);
        var hub = site.hub(site.origin, false);
        var omni = site.place(site.origin.east(6), ModContent.OMNI_COMPUTATION_CONTROLLER.get().defaultBlockState(),
                OmniComputationCoreBlockEntity.class);
        verify(helper, hub, "singularity_quantum_inventory", hub::serverTick);
        verify(helper, omni, "omni_quantum_inventory", omni::serverTick);
        helper.succeed();
    }

    private static void verify(GameTestHelper helper, BlockEntity machine, String legacy, Runnable tick) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        var expected = AEItems.QUANTUM_ENTANGLED_SINGULARITY.stack();
        expected.set(AEComponents.ENTANGLED_SINGULARITY_ID, 91361004L);
        var slot = new AppEngInternalInventory(1);
        slot.setItemDirect(0, expected.copy());
        var data = machine.saveWithFullMetadata(registries);
        data.merge(MachineData.write(registries, out -> slot.writeToNBT(out, legacy)));
        machine.loadWithComponents(TagIo.input(registries, data));
        var saved = machine.saveWithFullMetadata(registries);
        helper.assertTrue(!saved.contains(legacy), "Retired slot must not be recreated");
        machine.loadWithComponents(TagIo.input(registries, saved));
        var bounds = new AABB(machine.getBlockPos()).inflate(2);
        var attempts = new ArrayList<ItemEntity>();
        Consumer<EntityJoinLevelEvent> observe = event -> {
            if (event.getLevel() == level && event.getEntity() instanceof ItemEntity drop
                    && bounds.contains(drop.position())) {
                attempts.add(drop);
                if (attempts.size() == 1) event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, observe);
        try {
            tick.run();
            helper.assertTrue(attempts.size() == 1 && !attempts.getFirst().isAddedToLevel()
                    && ItemStack.matches(attempts.getFirst().getItem(), expected), legacy + " first refund cancelled");
            machine.loadWithComponents(TagIo.input(registries, machine.saveWithFullMetadata(registries)));
            tick.run();
            helper.assertTrue(attempts.size() == 2 && attempts.getLast().isAddedToLevel()
                    && ItemStack.matches(attempts.getLast().getItem(), expected), legacy + " exact refund on retry");
            machine.loadWithComponents(TagIo.input(registries, machine.saveWithFullMetadata(registries)));
            tick.run();
            helper.assertTrue(attempts.size() == 2, legacy + " no duplicate refund after reload");
        } finally {
            NeoForge.EVENT_BUS.unregister(observe);
            attempts.forEach(ItemEntity::discard);
        }
    }
}
