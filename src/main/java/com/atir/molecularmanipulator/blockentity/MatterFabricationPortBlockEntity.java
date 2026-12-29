package com.atir.molecularmanipulator.blockentity;

import appeng.blockentity.AEBaseBlockEntity;
import appeng.api.config.Actionable;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEFluidKey;
import appeng.me.helpers.MachineSource;
import appeng.util.SettingsFrom;
import com.atir.molecularmanipulator.block.MatterFabricationPortBlock;
import com.atir.molecularmanipulator.block.MatterFabricationPortType;
import com.atir.molecularmanipulator.menu.BuildingMenu;
import com.atir.molecularmanipulator.registry.ModContent;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import com.atir.molecularmanipulator.util.TagIo;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.DelegatingResourceHandler;
import net.neoforged.neoforge.transfer.StacksResourceHandler;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import net.neoforged.neoforge.capabilities.Capabilities;

import java.util.List;

public final class MatterFabricationPortBlockEntity extends AEBaseBlockEntity {
    public static final int ITEM_SLOTS = 16;
    public static final int FLUID_TANKS = 4;
    public static final int FLUID_CAPACITY = Integer.MAX_VALUE;
    private static final String INVENTORY_TAG = "port_inventory";
    private static final String FLUIDS_TAG = "port_fluids";
    private static final String FLUID_TAG = "port_fluid";
    private static final String CONTROLLER_TAG = "fabrication_controller";
    private static final String AUTO_OUTPUT_TAG = "port_auto_output";
    private static final String OUTPUT_SIDES_TAG = "port_output_sides";

    // StacksResourceHandler.deserialize resizes the inventory to the saved list. Port menus use fixed indices.
    private static <S> NonNullList<S> readSlots(ValueInput input, int size, Codec<S> codec, S empty) {
        var result = NonNullList.withSize(size, empty);
        int index = 0;
        for (var stack : input.listOrEmpty(StacksResourceHandler.VALUE_IO_KEY, codec.orElse(empty))) {
            result.set(index++, stack);
            if (index == size) break;
        }
        return result;
    }

    private final ItemStacksResourceHandler inventory = new ItemStacksResourceHandler(ITEM_SLOTS) {
        @Override
        public void deserialize(ValueInput input) {
            setStacks(readSlots(input, ITEM_SLOTS, ItemStack.OPTIONAL_CODEC, ItemStack.EMPTY));
        }

        @Override
        protected void onContentsChanged(int slot, ItemStack previous) {
            contentsRevision++;
            saveChanges();
        }
    };
    private final FluidStacksResourceHandler internalFluids = new FluidStacksResourceHandler(FLUID_TANKS, FLUID_CAPACITY) {
        @Override
        public void deserialize(ValueInput input) {
            setStacks(readSlots(input, FLUID_TANKS, FluidStack.OPTIONAL_CODEC, FluidStack.EMPTY));
        }

        @Override
        protected void onContentsChanged(int index, FluidStack previous) {
            contentsRevision++;
            saveChanges();
        }

        @Override
        public int insert(FluidResource fluid, int amount, TransactionContext transaction) {
            return ResourceHandlerUtil.insertStacking(this, fluid, amount, transaction);
        }
    };
    private final ResourceHandler<ItemResource> externalItems = new ExternalHandler<>(inventory);
    private final ResourceHandler<FluidResource> externalFluids = new ExternalHandler<>(internalFluids);
    private BlockPos controllerPos;
    private boolean autoOutput;
    private int outputSides;
    private long nextOutputTick;
    private long contentsRevision;
    public long contentsRevision() { return contentsRevision; }

    public MatterFabricationPortBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.MATTER_FABRICATION_PORT_BE.get(), pos, state);
    }

    public MatterFabricationPortType getPortType() {
        return ((MatterFabricationPortBlock) getBlockState().getBlock()).getPortType();
    }

    public ResourceHandler<ItemResource> getExternalItemHandler() {
        return getPortType().isItem() ? externalItems : null;
    }

    public ResourceHandler<FluidResource> getExternalFluidHandler() {
        return getPortType().isFluid() ? externalFluids : null;
    }

    public ItemStacksResourceHandler getInventory() {
        return inventory;
    }

    public FluidStacksResourceHandler getInternalFluidHandler() {
        return internalFluids;
    }

    int fill(FluidStack stack, boolean simulate) {
        if (stack.isEmpty()) return 0;
        try (var tx = Transaction.openRoot()) {
            int filled = internalFluids.insert(FluidResource.of(stack), stack.getAmount(), tx);
            if (!simulate) tx.commit();
            return filled;
        }
    }

    void drain(FluidStack stack) {
        if (stack.isEmpty()) return;
        try (var tx = Transaction.openRoot()) {
            internalFluids.extract(FluidResource.of(stack), stack.getAmount(), tx);
            tx.commit();
        }
    }

    void extractItem(int index, int amount) {
        var resource = inventory.getResource(index);
        if (resource.isEmpty()) return;
        try (var tx = Transaction.openRoot()) {
            inventory.extract(index, resource, amount, tx);
            tx.commit();
        }
    }

    public void openMenu(Player player) {
        var locator = MenuLocators.forBlockEntity(this);
        var type = ModContent.MATTER_FABRICATION_PORT_MENU.get();
        if (BuildingMenu.isAlreadyOpen(player, type, this, locator)) return;
        MenuOpener.open(type, player, locator);
    }

    public void setControllerPos(BlockPos controllerPos) {
        if (controllerPos == null ? this.controllerPos == null : controllerPos.equals(this.controllerPos)) {
            return;
        }
        invalidateController();
        this.controllerPos = controllerPos == null ? null : controllerPos.immutable();
        invalidateController();
        saveChanges();
    }

    private void invalidateController() {
        if (level != null && !level.isClientSide() && controllerPos != null && level.hasChunkAt(controllerPos)
                && level.getBlockEntity(controllerPos) instanceof MatterFabricationBlockEntity controller) {
            controller.invalidateCatalysts();
        }
    }

    @Override public void onReady() { super.onReady(); invalidateController(); }
    @Override public void setRemoved() { invalidateController(); super.setRemoved(); }
    @Override public void onChunkUnloaded() { invalidateController(); super.onChunkUnloaded(); }

    public boolean isLinkedTo(BlockPos controller) {
        return controllerPos != null && controllerPos.equals(controller);
    }

    public MatterFabricationBlockEntity getController() {
        if (controllerPos == null || level == null || !level.hasChunkAt(controllerPos)) return null;
        if (!(level.getBlockEntity(controllerPos) instanceof MatterFabricationBlockEntity machine) || !machine.isStructureFormed()) return null;
        var facing = machine.getBlockState().getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING);
        // Packed interfaces can carry a previous controller coordinate; require a current physical service bay.
        int dx = worldPosition.getX() - controllerPos.getX(), dz = worldPosition.getZ() - controllerPos.getZ();
        var right = facing.getClockWise(); var back = facing.getOpposite();
        var part = new MatterFabricationStructure.Part(dx * right.getStepX() + dz * right.getStepZ(),
                worldPosition.getY() - controllerPos.getY() + MatterFabricationStructure.CONTROLLER_Y,
                dx * back.getStepX() + dz * back.getStepZ() + MatterFabricationStructure.CONTROLLER_Z,
                MatterFabricationStructure.PartType.CASING);
        return MatterFabricationStructure.isPatternAssemblyBay(part) ? machine : null;
    }

    public boolean isNetworkOnline() {
        var controller = getController();
        return controller != null && controller.getMainNode().isActive();
    }

    public boolean isAutoOutput() { return autoOutput; }
    public int getOutputSides() { return outputSides; }
    public void setAutoOutput(boolean enabled) {
        if (!getPortType().isOutput()) return;
        autoOutput = enabled; nextOutputTick = 0; saveChanges();
    }
    public void setOutputSides(int sides) {
        if (!getPortType().isOutput()) return;
        outputSides = sides & 63; nextOutputTick = 0; saveChanges();
    }

    public long totalAmount() {
        var handler = getPortType().isItem() ? inventory : internalFluids;
        long amount = 0;
        for (int index = 0; index < handler.size(); index++) amount += handler.getAmountAsLong(index);
        return amount;
    }

    public int occupiedSlots() {
        var handler = getPortType().isItem() ? inventory : internalFluids;
        int occupied = 0;
        for (int index = 0; index < handler.size(); index++) if (!handler.getResource(index).isEmpty()) occupied++;
        return occupied;
    }

    /** Only remove amounts accepted by AE storage. */
    public long returnInputsToNetwork() {
        if (level == null || level.isClientSide() || !getPortType().isInput() || !isNetworkOnline()) return 0;
        var controller = getController();
        var storage = controller.getMainNode().getGrid().getStorageService().getInventory();
        var source = new MachineSource(controller);
        long moved = 0;
        if (getPortType().isItem()) {
            for (int slot = 0; slot < ITEM_SLOTS; slot++) {
                var stack = ItemUtil.getStack(inventory, slot);
                if (stack.isEmpty()) continue;
                int accepted = (int) storage.insert(AEItemKey.of(stack), stack.getCount(), Actionable.MODULATE, source);
                if (accepted > 0) { extractItem(slot, accepted); moved += accepted; }
            }
        } else {
            for (int index = 0; index < FLUID_TANKS; index++) {
                var stack = FluidUtil.getStack(internalFluids, index);
                if (stack.isEmpty()) continue;
                int accepted = (int) storage.insert(AEFluidKey.of(stack), stack.getAmount(), Actionable.MODULATE, source);
                if (accepted > 0) {
                    try (var tx = Transaction.openRoot()) {
                        internalFluids.extract(index, FluidResource.of(stack), accepted, tx);
                        tx.commit();
                    }
                    moved += accepted;
                }
            }
        }
        return moved;
    }

    public void serverTick() {
        if (level == null || level.isClientSide() || !getPortType().isOutput() || !autoOutput || outputSides == 0) return;
        long now = level.getGameTime();
        if (now < nextOutputTick) return;
        nextOutputTick = now + 5;
        for (var side : Direction.values()) {
            if ((outputSides & 1 << side.get3DDataValue()) == 0) continue;
            var neighbor = worldPosition.relative(side);
            if (!level.hasChunkAt(neighbor)) continue;
            if (getPortType().isItem()) {
                var target = level.getCapability(Capabilities.Item.BLOCK, neighbor, side.getOpposite());
                if (target == null || target == externalItems || target == inventory) continue;
                ResourceHandlerUtil.moveStacking(inventory, target, resource -> true, Integer.MAX_VALUE, null);
            } else {
                var target = level.getCapability(Capabilities.Fluid.BLOCK, neighbor, side.getOpposite());
                if (target == null || target == externalFluids || target == internalFluids) continue;
                for (int i = 0; i < FLUID_TANKS; i++) {
                    if (ResourceHandlerUtil.moveStacking(internalFluids, target, resource -> true, Integer.MAX_VALUE, null) < Integer.MAX_VALUE) break;
                }
            }
        }
    }

    @Override
    public void exportSettings(SettingsFrom mode, DataComponentMap.Builder builder, Player player) {
        super.exportSettings(mode, builder, player);
        if (mode == SettingsFrom.DISMANTLE_ITEM) {
            var tag = new CompoundTag(); tag.putBoolean(AUTO_OUTPUT_TAG, autoOutput); tag.putInt(OUTPUT_SIDES_TAG, outputSides);
            builder.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
    }

    @Override
    public void importSettings(SettingsFrom mode, DataComponentMap input, Player player) {
        super.importSettings(mode, input, player);
        if (mode == SettingsFrom.DISMANTLE_ITEM && input.has(DataComponents.CUSTOM_DATA)) {
            var tag = input.get(DataComponents.CUSTOM_DATA).copyTag();
            if (tag.contains(AUTO_OUTPUT_TAG)) autoOutput = tag.getBooleanOr(AUTO_OUTPUT_TAG, false);
            if (tag.contains(OUTPUT_SIDES_TAG)) outputSides = tag.getIntOr(OUTPUT_SIDES_TAG, 0) & 63;
        }
    }

    @Override
    public void addAdditionalDrops(Level level, BlockPos pos, List<ItemStack> drops) {
        if (!hasRemovalRecovery()) return;
        drops.add(RetainedBlockContents.createDrop(this, MachineData.write(level.registryAccess(), this::saveContents)));
    }

    public boolean hasRemovalRecovery() {
        return !ResourceHandlerUtil.isEmpty(inventory) || !ResourceHandlerUtil.isEmpty(internalFluids);
    }

    @Override
    public void clearContent() {
        super.clearContent();
        for (int slot = 0; slot < ITEM_SLOTS; slot++) inventory.set(slot, ItemResource.EMPTY, 0);
        for (int i = 0; i < FLUID_TANKS; i++) internalFluids.set(i, FluidResource.EMPTY, 0);
    }

    private void saveContents(ValueOutput output) {
        inventory.serialize(output.child(INVENTORY_TAG));
        internalFluids.serialize(output.child(FLUIDS_TAG));
        output.putBoolean(AUTO_OUTPUT_TAG, autoOutput);
        output.putInt(OUTPUT_SIDES_TAG, outputSides);
    }

    @Override
    public void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        saveContents(output);
        if (controllerPos != null) output.putLong(CONTROLLER_TAG, controllerPos.asLong());
    }

    @Override
    public void loadTag(ValueInput input) {
        contentsRevision++;
        var data = RetainedBlockContents.unpack(MachineData.read(input));
        input = TagIo.input(input.lookup(), data);
        super.loadTag(input);
        var items = input.childOrEmpty(INVENTORY_TAG);
        if (items.keySet().contains(StacksResourceHandler.VALUE_IO_KEY)) {
            inventory.deserialize(items);
        } else {
            for (int i = 0; i < ITEM_SLOTS; i++) inventory.set(i, ItemResource.EMPTY, 0);
            for (var entry : items.childrenListOrEmpty("Items")) {
                int slot = entry.getIntOr("Slot", -1);
                if (slot < 0 || slot >= ITEM_SLOTS) continue;
                var stack = entry.read(ItemStack.MAP_CODEC).orElse(ItemStack.EMPTY);
                inventory.set(slot, ItemResource.of(stack), stack.getCount());
            }
        }
        if (data.get(FLUIDS_TAG) instanceof CompoundTag) {
            internalFluids.deserialize(input.childOrEmpty(FLUIDS_TAG));
        } else {
            // The original port stored one tank, then a list of up to four independent tanks.
            var fluids = data.getListOrEmpty(FLUIDS_TAG);
            for (int i = 0; i < FLUID_TANKS; i++) {
                var tank = fluids.isEmpty() && i == 0 ? data.getCompoundOrEmpty(FLUID_TAG) : fluids.getCompoundOrEmpty(i);
                var stack = TagIo.input(input.lookup(), tank).read("Fluid", FluidStack.CODEC).orElse(FluidStack.EMPTY);
                internalFluids.set(i, FluidResource.of(stack), stack.getAmount());
            }
        }
        controllerPos = input.getLong(CONTROLLER_TAG).map(BlockPos::of).orElse(null);
        autoOutput = input.getBooleanOr(AUTO_OUTPUT_TAG, false);
        outputSides = input.getIntOr(OUTPUT_SIDES_TAG, 0) & 63;
        nextOutputTick = 0;
    }

    private final class ExternalHandler<T extends Resource> extends DelegatingResourceHandler<T> {
        ExternalHandler(ResourceHandler<T> handler) { super(handler); }

        @Override public boolean isValid(int index, T resource) {
            return getPortType().isInput() && super.isValid(index, resource);
        }

        @Override public int insert(int index, T resource, int amount, TransactionContext tx) {
            return getPortType().isInput() ? super.insert(index, resource, amount, tx) : 0;
        }

        @Override public int insert(T resource, int amount, TransactionContext tx) {
            return getPortType().isInput() ? super.insert(resource, amount, tx) : 0;
        }

        @Override public int extract(int index, T resource, int amount, TransactionContext tx) {
            return getPortType().isOutput() ? super.extract(index, resource, amount, tx) : 0;
        }

        @Override public int extract(T resource, int amount, TransactionContext tx) {
            return getPortType().isOutput() ? super.extract(resource, amount, tx) : 0;
        }
    }
}
