package com.atir.molecularmanipulator.blockentity;

import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import com.atir.molecularmanipulator.util.TagIo;
import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGridConnection;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.util.inv.AppEngInternalInventory;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.menu.ISubMenu;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuHostLocator;
import com.atir.molecularmanipulator.menu.BuildingMenu;
import com.atir.molecularmanipulator.registry.ModContent;
import com.atir.molecularmanipulator.integration.MatterFabricationPatternUpload;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;

public final class MatterFabricationPatternAssemblyBlockEntity extends PatternProviderBlockEntity
        implements appeng.util.inv.InternalInventoryHost {
    public static final int PATTERN_SLOTS = 36;
    public static final int CATALYST_SLOTS = 36;
    private static final String CATALYST_TAG = "fabrication_catalysts";
    private static final String CONTROLLER_TAG = "fabrication_controller";
    private BlockPos controllerPos;
    private IGridConnection controllerConnection;
    private final MatterPatternBuffer buffer = new MatterPatternBuffer(this);
    private final AppEngInternalInventory catalystInventory = new AppEngInternalInventory(this, CATALYST_SLOTS);

    public MatterFabricationPatternAssemblyBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.MATTER_FABRICATION_PATTERN_ASSEMBLY_BE.get(), pos, state);
        getMainNode().setFlags();
    }

    @Override
    protected MatterFabricationPatternLogic createLogic() {
        return new MatterFabricationPatternLogic(this);
    }

    @Override
    public MatterFabricationPatternLogic getLogic() {
        return (MatterFabricationPatternLogic) super.getLogic();
    }

    @Override
    protected Item getItemFromBlockEntity() {
        return ModContent.MATTER_FABRICATION_PATTERN_ASSEMBLY_ITEM.get();
    }

    @Override
    public AEItemKey getTerminalIcon() {
        return AEItemKey.of(ModContent.MATTER_FABRICATION_PATTERN_ASSEMBLY_ITEM.get());
    }

    @Override
    public void openMenu(Player player, MenuHostLocator locator) {
        var type = ModContent.MATTER_FABRICATION_PATTERN_ASSEMBLY_MENU.get();
        if (BuildingMenu.isAlreadyOpen(player, type, this, locator)) return;
        MenuOpener.open(type, player, locator);
    }

    @Override
    public void returnToMainMenu(Player player, ISubMenu subMenu) {
        MenuOpener.returnTo(ModContent.MATTER_FABRICATION_PATTERN_ASSEMBLY_MENU.get(), player, subMenu.getLocator());
    }

    public void rename(String requestedName) {
        String safeName = requestedName == null ? "" : requestedName
                .replaceAll("[\\p{Cntrl}]", "").strip();
        if (safeName.length() > 64) {
            safeName = safeName.substring(0, 64);
        }
        if (safeName.isBlank()) {
            safeName = ModContent.MATTER_FABRICATION_PATTERN_ASSEMBLY_ITEM.get()
                    .getDefaultInstance().getHoverName().getString();
        }
        setName(safeName);
        saveChanges();
        getLogic().updatePatterns();
    }

    public boolean hasRemovalRecovery() {
        return !catalystInventory.isEmpty() || buffer.hasContents() || RetainedBlockContents.hasPatternContents(this);
    }

    @Override
    public void addAdditionalDrops(Level level, BlockPos pos, List<ItemStack> drops) {
        if (!hasRemovalRecovery()) return;
        var contents = new CompoundTag();
        contents.merge(MachineData.write(level.registryAccess(), getLogic()::writeToNBT));
        buffer.save(contents, level.registryAccess());
        contents.merge(MachineData.write(level.registryAccess(), dataOut -> catalystInventory.writeToNBT(dataOut, CATALYST_TAG)));
        drops.add(RetainedBlockContents.createDrop(this, contents));
    }

    public MatterPatternBuffer getBuffer() { return buffer; }
    public AppEngInternalInventory getCatalystInventory() { return catalystInventory; }

    @Override
    public void onChangeInventory(AppEngInternalInventory inventory, int slot) {
        if (inventory == catalystInventory) {
            invalidateControllerCatalysts();
            saveChanges();
        }
    }

    @Override
    public void saveChangedInventory(AppEngInternalInventory inventory) { saveChanges(); }

    private void invalidateControllerCatalysts() {
        if (level != null && !level.isClientSide() && controllerPos != null && level.hasChunkAt(controllerPos)
                && level.getBlockEntity(controllerPos) instanceof MatterFabricationBlockEntity controller) {
            controller.invalidateCatalysts();
        }
    }
    void patternsChanged() { if (buffer != null) buffer.patternsChanged(); }
    public void serverTick() {
        if (com.atir.molecularmanipulator.building.BuildingTransfer.restoring(this)) return;
        getLogic().refreshAvailablePatterns(false);
        buffer.serverTick();
    }

    @Override
    public void clearContent() {
        super.clearContent();
        buffer.clear();
        catalystInventory.clear();
        invalidateControllerCatalysts();
        saveChanges();
    }

    public void setControllerPos(BlockPos controllerPos) {
        if (controllerPos == null ? this.controllerPos == null : controllerPos.equals(this.controllerPos)) {
            ensureControllerConnection();
            return;
        }
        destroyControllerConnection();
        invalidateControllerCatalysts();
        this.controllerPos = controllerPos == null ? null : controllerPos.immutable();
        invalidateControllerCatalysts();
        saveChanges();
        getLogic().updatePatterns();
        ensureControllerConnection();
    }

    public boolean isOperational() {
        var controller = getController();
        return controller != null && controller.getMainNode().isActive() && getMainNode().isActive()
                && !com.atir.molecularmanipulator.building.BuildingTransfer.restoring(this);
    }

    public boolean acceptPattern(IPatternDetails details, KeyCounter[] inputs) {
        return acceptPattern(details, inputs, 1);
    }

    /** Accepts either one ordinary craft or a validated smart-doubled delivery. */
    public boolean acceptPattern(IPatternDetails details, KeyCounter[] inputs, long crafts) {
        var supplied = new java.util.LinkedHashMap<appeng.api.stacks.AEKey, Long>();
        try {
            for (var counter : inputs) for (var entry : counter) {
                if (entry.getLongValue() <= 0) return false;
                supplied.merge(entry.getKey(), entry.getLongValue(), Math::addExact);
            }
            if (!buffer.enqueue(details, supplied, crafts)) return false;
        } catch (ArithmeticException error) { return false; }
        for (var counter : inputs) counter.clear();
        return true;
    }

    public MatterFabricationBlockEntity getController() {
        if (isRemoved() || controllerPos == null || level == null) {
            return null;
        }
        if (!level.hasChunkAt(controllerPos)) return null;
        var blockEntity = level.getBlockEntity(controllerPos);
        if (blockEntity instanceof MatterFabricationBlockEntity controller
                && !controller.isRemoved() && controller.isStructureFormed()) {
            return controller;
        }
        return null;
    }

    @Override
    public void onReady() {
        if (com.atir.molecularmanipulator.building.BuildingTransfer.restoring(this)) return;
        super.onReady();
        invalidateControllerCatalysts();
        MatterFabricationPatternUpload.register(this);
        ensureControllerConnection();
    }

    @Override
    public void setRemoved() {
        invalidateControllerCatalysts();
        MatterFabricationPatternUpload.unregister(this);
        destroyControllerConnection();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        invalidateControllerCatalysts();
        MatterFabricationPatternUpload.unregister(this);
        destroyControllerConnection();
        super.onChunkUnloaded();
    }

    private void ensureControllerConnection() {
        if (level == null || level.isClientSide() || controllerPos == null) {
            return;
        }
        if (!level.hasChunkAt(controllerPos)) {
            destroyControllerConnection();
            return;
        }
        var controllerEntity = level.getBlockEntity(controllerPos);
        if (!(controllerEntity instanceof MatterFabricationBlockEntity controller) || !controller.isStructureFormed()) {
            destroyControllerConnection();
            return;
        }
        var ownNode = getMainNode().getNode();
        var controllerNode = controller.getMainNode().getNode();
        if (ownNode == null || controllerNode == null) {
            destroyControllerConnection();
            return;
        }
        if (controllerConnection != null) {
            if (ownNode.getConnections().contains(controllerConnection)
                    && controllerNode.getConnections().contains(controllerConnection)) {
                return;
            }
            destroyControllerConnection();
        }
        for (var connection : ownNode.getConnections()) {
            if (connection.getOtherSide(ownNode) == controllerNode) {
                controllerConnection = connection;
                return;
            }
        }
        controllerConnection = GridHelper.createConnection(ownNode, controllerNode);
    }

    private void destroyControllerConnection() {
        if (controllerConnection != null) {
            var currentNode = getMainNode().getNode();
            if (currentNode != null && currentNode.getConnections().contains(controllerConnection)) {
                controllerConnection.destroy();
            }
            controllerConnection = null;
        }
    }

    @Override
    public void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        var registries = level == null ? net.minecraft.core.RegistryAccess.EMPTY : level.registryAccess();
        var tag = new CompoundTag();
        buffer.save(tag, registries);
        tag.merge(MachineData.write(registries, dataOut -> catalystInventory.writeToNBT(dataOut, CATALYST_TAG)));
        if (controllerPos != null) {
            tag.putLong(CONTROLLER_TAG, controllerPos.asLong());
        }
        output.store(tag);
    }

    @Override
    public void loadTag(ValueInput input) {
        var registries = input.lookup();
        var tag = MachineData.read(input);
        tag = RetainedBlockContents.unpack(tag);
        super.loadTag(TagIo.input(registries, tag));
        buffer.load(tag, registries);
        catalystInventory.readFromNBT(TagIo.input(registries, tag), CATALYST_TAG);
        controllerPos = tag.contains(CONTROLLER_TAG) ? BlockPos.of(tag.getLongOr(CONTROLLER_TAG, 0L)) : null;
        invalidateControllerCatalysts();
    }
}
