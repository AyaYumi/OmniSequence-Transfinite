package com.atir.molecularmanipulator.blockentity;

import com.atir.molecularmanipulator.registry.ModContent;
import com.atir.molecularmanipulator.util.TagIo;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

final class MatterFabricationPortGameTests {
    private MatterFabricationPortGameTests() {}

    static void retainsLegacyContents(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var fluid = new MatterFabricationPortBlockEntity(BlockPos.ZERO,
                ModContent.MATTER_FABRICATION_FLUID_INPUT.get().defaultBlockState());
        var tank = MachineData.write(registries, out -> out.store("Fluid", FluidStack.CODEC, new FluidStack(Fluids.WATER, 750)));
        var legacy = new CompoundTag();
        legacy.put("port_fluid", tank);
        fluid.loadTag(TagIo.input(registries, legacy));
        helper.assertTrue(fluid.totalAmount() == 750, "Single-tank data should restore the original fluid");
        var tanks = new ListTag();
        tanks.add(new CompoundTag());
        tanks.add(tank);
        legacy.put("port_fluids", tanks);
        fluid.loadTag(TagIo.input(registries, legacy));
        var handler = fluid.getExternalFluidHandler();
        var water = FluidResource.of(Fluids.WATER);
        helper.assertTrue(handler.getResource(0).isEmpty() && handler.getResource(1).equals(water),
                "The tank list must preserve empty positions and supersede the single tank");
        try (var tx = Transaction.openRoot()) {
            helper.assertTrue(handler.insert(water, 250, tx) == 250, "Fluid input should accept water");
            helper.assertTrue(handler.extract(water, 1, tx) == 0, "Input ports are not extractable");
        }
        helper.assertTrue(handler.getAmountAsLong(1) == 750, "Closing an uncommitted transfer must roll back");
        var saved = MachineData.write(registries, fluid::saveAdditional);
        fluid.clearContent();
        fluid.loadTag(TagIo.input(registries, saved));
        helper.assertTrue(handler.getAmountAsLong(1) == 750, "Modern saves must preserve legacy tank contents");
        var stacks = saved.getCompoundOrEmpty("port_fluids").getListOrEmpty("stacks");
        stacks.add(stacks.getCompoundOrEmpty(1).copy());
        fluid.loadTag(TagIo.input(registries, saved));
        helper.assertTrue(handler.size() == MatterFabricationPortBlockEntity.FLUID_TANKS && fluid.totalAmount() == 750,
                "Unexpected excess tanks cannot extend the port");

        var item = new MatterFabricationPortBlockEntity(BlockPos.ZERO,
                ModContent.MATTER_FABRICATION_ITEM_OUTPUT.get().defaultBlockState());
        var entry = MachineData.saveStack(registries, new ItemStack(Items.IRON_INGOT, 13));
        entry.putInt("Slot", 2);
        var inventory = new CompoundTag();
        var items = new ListTag();
        items.add(entry);
        inventory.put("Items", items);
        var itemTag = new CompoundTag();
        itemTag.put("port_inventory", inventory);
        item.loadTag(TagIo.input(registries, itemTag));
        var output = item.getExternalItemHandler();
        helper.assertTrue(output.getAmountAsLong(2) == 13, "Legacy inventory must preserve its slot number");
        var modern = MachineData.write(registries, item::saveAdditional);
        modern.getCompoundOrEmpty("port_inventory").getListOrEmpty("stacks").removeLast();
        item.clearContent();
        item.loadTag(TagIo.input(registries, modern));
        helper.assertTrue(output.size() == MatterFabricationPortBlockEntity.ITEM_SLOTS, "Truncated lists cannot shrink the port");
        try (var tx = Transaction.openRoot()) {
            var iron = ItemResource.of(Items.IRON_INGOT);
            helper.assertTrue(output.insert(iron, 1, tx) == 0, "Output ports are not insertable");
            helper.assertTrue(output.extract(iron, 3, tx) == 3, "Expected iron output");
            tx.commit();
        }
        helper.assertTrue(output.getAmountAsLong(2) == 10, "A committed extraction changes the original slot once");
        helper.succeed();
    }
}
