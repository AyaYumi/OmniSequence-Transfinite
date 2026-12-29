package com.atir.molecularmanipulator.menu;

import net.minecraft.network.codec.ByteBufCodecs;
import appeng.menu.guisync.ClientActionKey;
import appeng.menu.SlotSemantics;
import appeng.menu.guisync.GuiSync;
import appeng.menu.implementations.MenuTypeBuilder;
import com.atir.molecularmanipulator.MolecularManipulator;
import com.atir.molecularmanipulator.blockentity.MachineEffectSettings;
import com.atir.molecularmanipulator.blockentity.MolecularCenterBlockEntity;
import com.atir.molecularmanipulator.blockentity.OmniComputationCoreBlockEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;

public final class OmniComputationMenu extends BuildingMenu {
    private static final ClientActionKey<Void> ACTION_DISMANTLE = new ClientActionKey<>("omni_dismantle");
    private static final ClientActionKey<Void> ACTION_REFRESH = new ClientActionKey<>("omni_refresh");

    public static final MenuType<OmniComputationMenu> TYPE = MenuTypeBuilder
            .create(OmniComputationMenu::new, OmniComputationCoreBlockEntity.class)
            .buildUnregistered(MolecularManipulator.id("omni_computation"));

    @GuiSync(0)
    public boolean formed;
    @GuiSync(1)
    public boolean networkOnline;
    @GuiSync(2)
    public int totalParts;
    @GuiSync(3)
    public int correctParts;
    @GuiSync(4)
    public int missingParts;
    @GuiSync(5)
    public int conflictParts;
    @GuiSync(6)
    public int activeJobs;
    @GuiSync(7)
    public int cpuLanes;
    @GuiSync(11)
    public int activeMaterialCalculations;
    @GuiSync(12)
    public int completedMaterialCalculations;
    @GuiSync(14)
    public int lastMaterialCalculationMillis;
    @GuiSync(16)
    public MolecularCenterBlockEntity.QuantumLinkState quantumLinkState =
            MolecularCenterBlockEntity.QuantumLinkState.EMPTY;
    @GuiSync(17)
    public boolean dismantling;
    @GuiSync(20)
    public int dismantlableBlocks;
    @GuiSync(21)
    public long storageBytes = 1024L * 1024;
    @GuiSync(22)
    public long cpuParallel = 16;
    @GuiSync(23)
    public int dynamicEffectOverride = MachineEffectSettings.INHERIT;
    @GuiSync(24)
    public boolean wirelessBound;

    private final OmniComputationCoreBlockEntity core;

    private OmniComputationMenu(int id, Inventory playerInventory, OmniComputationCoreBlockEntity core) {
        super(TYPE, id, playerInventory, core);
        this.core = core;
        createPlayerInventorySlots(playerInventory);
        positionPlayerInventory();
        registerClientAction(ACTION_DISMANTLE, this::dismantle);
        registerClientAction(ACTION_REFRESH, this::refresh);
        registerClientAction(MachineEffectMenuAccess.ACTION, ByteBufCodecs.VAR_INT, value -> {
            if (!core.isSingleBlock()) MachineEffectMenuAccess.apply(this, core, value);
        });
        dynamicEffectOverride = core.getMachineEffects().getOverride();
    }

    public OmniComputationCoreBlockEntity getCore() {
        return core;
    }

    public void requestDynamicEffectLevel(int value) {
        if (isClientSide() && MachineEffectSettings.isValidOverride(value)) {
            sendClientAction(MachineEffectMenuAccess.ACTION, value);
        }
    }

    public void requestDismantle() {
        if (isClientSide()) {
            sendClientAction(ACTION_DISMANTLE);
        }
    }

    public void requestRefresh() {
        if (isClientSide()) {
            sendClientAction(ACTION_REFRESH);
        }
    }

    private void dismantle() {
        if (!isClientSide() && getPlayer() instanceof ServerPlayer player) {
            core.startDismantle(player);
        }
    }

    private void refresh() {
        if (!isClientSide()) {
            core.refreshStructureNow();
        }
    }

    @Override
    public void broadcastChanges() {
        if (isServerSide()) {
            var inspection = core.getInspection();
            formed = core.isStructureFormed();
            networkOnline = core.isNetworkOnline();
            totalParts = inspection.total();
            correctParts = inspection.correct();
            missingParts = inspection.missing();
            conflictParts = inspection.conflicts();
            activeJobs = core.getActiveJobCount();
            cpuLanes = core.getCpuLaneCount();
            storageBytes = core.getStorageBytes();
            cpuParallel = core.getParallelismLimit();
            dismantling = core.isDismantling();
            activeMaterialCalculations = core.getActiveMaterialCalculations();
            completedMaterialCalculations = core.getCompletedMaterialCalculations();
            lastMaterialCalculationMillis = core.getLastMaterialCalculationMillis();
            quantumLinkState = core.getQuantumLinkState();
            wirelessBound = core.getWirelessLink().isBound();
            dismantlableBlocks = core.getDismantlableBlocks();
            dynamicEffectOverride = core.getMachineEffects().getOverride();
        }
        super.broadcastChanges();
    }

    private void positionPlayerInventory() {
        var inventorySlots = getSlots(SlotSemantics.PLAYER_INVENTORY);
        for (int index = 0; index < inventorySlots.size(); index++) {
            var slot = inventorySlots.get(index);
            slot.x = 85 + index % 9 * 18;
            slot.y = 282 + index / 9 * 18;
        }
        var hotbarSlots = getSlots(SlotSemantics.PLAYER_HOTBAR);
        for (int index = 0; index < hotbarSlots.size(); index++) {
            var slot = hotbarSlots.get(index);
            slot.x = 85 + index * 18;
            slot.y = 340;
        }
    }
}
