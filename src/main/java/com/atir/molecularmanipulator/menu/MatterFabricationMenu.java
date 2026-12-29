package com.atir.molecularmanipulator.menu;

import net.minecraft.network.codec.ByteBufCodecs;
import appeng.menu.guisync.ClientActionKey;
import appeng.menu.SlotSemantics;
import appeng.menu.guisync.GuiSync;
import appeng.menu.implementations.MenuTypeBuilder;
import com.atir.molecularmanipulator.MolecularManipulator;
import com.atir.molecularmanipulator.blockentity.MachineEffectSettings;
import com.atir.molecularmanipulator.blockentity.MatterFabricationBlockEntity;
import com.atir.molecularmanipulator.blockentity.MolecularCenterBlockEntity;
import com.atir.molecularmanipulator.research.MatterResearchApi;
import com.atir.molecularmanipulator.research.MatterResearchMenuState;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;

/** Status and structure-management terminal; all material I/O lives in service ports. */
public final class MatterFabricationMenu extends BuildingMenu {
    private static final ClientActionKey<Void> ACTION_REFRESH = new ClientActionKey<>("refresh_structure");
    private static final ClientActionKey<Void> ACTION_DISMANTLE = new ClientActionKey<>("dismantle_structure");
    private static final ClientActionKey<String> ACTION_RESEARCH = new ClientActionKey<>("toggle_research");
    private static final ClientActionKey<String> ACTION_RESEARCH_ORDER = new ClientActionKey<>("order_research_materials");
    private static final ClientActionKey<String> ACTION_RESEARCH_ORDER_MAX = new ClientActionKey<>("order_research_max");
    private static final ClientActionKey<String> ACTION_RESEARCH_STOP = new ClientActionKey<>("stop_research_preparation");
    private static final ClientActionKey<Boolean> ACTION_RESEARCH_PAGE = new ClientActionKey<>("research_page");
    private static final ClientActionKey<String> ACTION_RESEARCH_SELECT = new ClientActionKey<>("select_research");

    public static final MenuType<MatterFabricationMenu> TYPE = MenuTypeBuilder
            .create(MatterFabricationMenu::new, MatterFabricationBlockEntity.class)
            .buildUnregistered(MolecularManipulator.id("matter_fabrication"));

    @GuiSync(10)
    public boolean formed;
    @GuiSync(11)
    public boolean networkOnline;
    @GuiSync(12)
    public int progress;
    @GuiSync(13)
    public int processingTime;
    @GuiSync(14)
    public double aePerTick;
    @GuiSync(15)
    public MatterFabricationBlockEntity.ProcessingState state =
            MatterFabricationBlockEntity.ProcessingState.STRUCTURE_INCOMPLETE;
    @GuiSync(16)
    public int totalParts;
    @GuiSync(17)
    public int correctParts;
    @GuiSync(18)
    public int missingParts;
    @GuiSync(19)
    public int conflictParts;
    @GuiSync(21)
    public int operationProgress;
    @GuiSync(22)
    public boolean dismantling;
    @GuiSync(23)
    public int operationTotal;
    @GuiSync(27)
    public MolecularCenterBlockEntity.QuantumLinkState quantumLinkState =
            MolecularCenterBlockEntity.QuantumLinkState.EMPTY;
    @GuiSync(28)
    public MatterResearchMenuState researchState = new MatterResearchMenuState("{\"completed\":[],\"tasks\":{}}");
    @GuiSync(29)
    public int dynamicEffectOverride = MachineEffectSettings.INHERIT;
    @GuiSync(30)
    public boolean wirelessBound;

    private long lastResearchSync = Long.MIN_VALUE;
    private Identifier selectedResearch;
    private boolean researchVisible;

    private final MatterFabricationBlockEntity machine;

    private MatterFabricationMenu(int id, Inventory playerInventory, MatterFabricationBlockEntity machine) {
        super(TYPE, id, playerInventory, machine);
        this.machine = machine;
        createPlayerInventorySlots(playerInventory);
        var inventorySlots = getSlots(SlotSemantics.PLAYER_INVENTORY);
        for (int index = 0; index < inventorySlots.size(); index++) {
            inventorySlots.get(index).x = 85 + index % 9 * 18;
            inventorySlots.get(index).y = 282 + index / 9 * 18;
        }
        var hotbarSlots = getSlots(SlotSemantics.PLAYER_HOTBAR);
        for (int index = 0; index < hotbarSlots.size(); index++) {
            hotbarSlots.get(index).x = 85 + index * 18;
            hotbarSlots.get(index).y = 340;
        }
        registerClientAction(ACTION_REFRESH, this::refreshStructure);
        registerClientAction(ACTION_DISMANTLE, this::dismantleStructure);
        registerClientAction(ACTION_RESEARCH, ByteBufCodecs.STRING_UTF8, this::toggleResearch);
        registerClientAction(ACTION_RESEARCH_ORDER, ByteBufCodecs.STRING_UTF8, this::orderResearchMaterials);
        registerClientAction(ACTION_RESEARCH_ORDER_MAX, ByteBufCodecs.STRING_UTF8, researchId->orderResearchMaterials(researchId,true));
        registerClientAction(ACTION_RESEARCH_STOP, ByteBufCodecs.STRING_UTF8, this::stopResearchPreparation);
        registerClientAction(ACTION_RESEARCH_PAGE, ByteBufCodecs.BOOL, this::showResearchPage);
        registerClientAction(ACTION_RESEARCH_SELECT, ByteBufCodecs.STRING_UTF8, this::selectResearch);
        registerClientAction(MachineEffectMenuAccess.ACTION, ByteBufCodecs.VAR_INT, value -> MachineEffectMenuAccess.apply(this, machine, value));
        dynamicEffectOverride = machine.getMachineEffects().getOverride();
    }

    public MatterFabricationBlockEntity getMachine() {
        return machine;
    }

    public void showResearchPage(boolean visible) {
        researchVisible = visible;
        lastResearchSync = Long.MIN_VALUE;
        if (isClientSide()) sendClientAction(ACTION_RESEARCH_PAGE, visible);
    }

    public void selectResearch(String id) {
        var parsed = Identifier.tryParse(id);
        if (java.util.Objects.equals(selectedResearch, parsed)) return;
        selectedResearch = parsed;
        lastResearchSync = Long.MIN_VALUE;
        if (isClientSide()) sendClientAction(ACTION_RESEARCH_SELECT, id);
    }

    private void syncResearch() {
        researchState = new MatterResearchMenuState(machine.getResearch().clientState(machine,
                researchVisible ? selectedResearch : null));
    }

    public void toggleResearch(String researchId) {
        if (isClientSide()) {
            sendClientAction(ACTION_RESEARCH, researchId);
        } else if (getPlayer().mayBuild()) {
            var id = Identifier.tryParse(researchId);
            if (id == null) return;
            if (machine.getResearch().hasTask(id)) {
                MatterResearchApi.setPaused(machine, researchId, !machine.getResearch().isPaused(id));
            } else MatterResearchApi.start(machine, researchId);
            syncResearch();
        }
    }

    public void orderResearchMaterials(String researchId) { orderResearchMaterials(researchId,false); }
    public void orderResearchMaterials(String researchId,boolean toMaximum) {
        if(isClientSide()) {sendClientAction(toMaximum?ACTION_RESEARCH_ORDER_MAX:ACTION_RESEARCH_ORDER,researchId);}
        else if(getPlayer().mayBuild()) {
            var id=Identifier.tryParse(researchId);
            if(id!=null){MatterResearchApi.orderMissing(machine,id,toMaximum);syncResearch();}
        }
    }
    public void stopResearchPreparation(String researchId) {
        if(isClientSide())sendClientAction(ACTION_RESEARCH_STOP,researchId);
        else if(getPlayer().mayBuild()) {
            var id=Identifier.tryParse(researchId);if(id!=null) {MatterResearchApi.stopPreparation(machine,id);syncResearch();}
        }
    }
    public void requestResearchOrder(String id) {requestResearchOrder(id,false);}
    public void requestResearchOrder(String id,boolean toMaximum) {
        if(isClientSide())sendClientAction(toMaximum?ACTION_RESEARCH_ORDER_MAX:ACTION_RESEARCH_ORDER,id);
    }

    public void requestDynamicEffectLevel(int value) {
        if (isClientSide() && MachineEffectSettings.isValidOverride(value)) {
            sendClientAction(MachineEffectMenuAccess.ACTION, value);
        }
    }

    public void requestRefresh() {
        if (isClientSide()) {
            sendClientAction(ACTION_REFRESH);
        }
    }

    public void requestDismantle() {
        if (isClientSide()) {
            sendClientAction(ACTION_DISMANTLE);
        }
    }

    private void refreshStructure() {
        if (!isClientSide()) {
            machine.refreshStructure();
        }
    }

    private void dismantleStructure() {
        if (!isClientSide() && getPlayer() instanceof ServerPlayer player) {
            machine.startDismantle(player);
        }
    }

    @Override
    public void broadcastChanges() {
        if (isServerSide()) {
            var inspection = machine.getInspection();
            formed = machine.isStructureFormed();
            networkOnline = machine.isNetworkOnline();
            progress = machine.getProgress();
            processingTime = machine.getCurrentProcessingTime();
            aePerTick = machine.getCurrentAePerTick();
            state = machine.getProcessingState();
            totalParts = inspection.total();
            correctParts = inspection.correct();
            missingParts = inspection.missing();
            conflictParts = inspection.conflicts();
            dismantling = machine.isDismantling();
            operationProgress = machine.getOperationProgress();
            operationTotal = machine.getOperationTotal();
            quantumLinkState = machine.getQuantumLinkState();
            wirelessBound = machine.getWirelessLink().isBound();
            dynamicEffectOverride = machine.getMachineEffects().getOverride();
            long now = machine.getLevel().getGameTime();
            if (lastResearchSync == Long.MIN_VALUE || now - lastResearchSync >= 5) {
                syncResearch();
                lastResearchSync = now;
            }
        }
        super.broadcastChanges();
    }
}
