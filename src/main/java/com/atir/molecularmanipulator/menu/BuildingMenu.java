package com.atir.molecularmanipulator.menu;

import net.minecraft.network.codec.ByteBufCodecs;
import appeng.menu.guisync.ClientActionKey;
import appeng.menu.AEBaseMenu;
import appeng.menu.MenuOpener;
import appeng.menu.guisync.GuiSync;
import appeng.menu.locator.MenuHostLocator;
import appeng.menu.locator.MenuLocators;
import com.atir.molecularmanipulator.terminal.BuildingTerminalLocator;
import java.util.Objects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Shared terminal navigation for the mod's existing building menus. Local block interaction is unchanged. */
public abstract class BuildingMenu extends AEBaseMenu {
    private static final ClientActionKey<Void> RETURN = new ClientActionKey<>("building_terminal_return");
    @GuiSync(30000) public boolean terminalAccess;
    @GuiSync(30001) public boolean wirelessAvailable;
    @GuiSync(30002) public SequenceWirelessMenuState wirelessState = SequenceWirelessMenuState.EMPTY;
    private final SequenceWirelessMenu wireless = new SequenceWirelessMenu(this);

    public static boolean isAlreadyOpen(Player player, MenuType<?> type, BlockEntity host, MenuHostLocator locator) {
        return player instanceof ServerPlayer server && server.containerMenu instanceof BuildingMenu open
                && open.getType() == type && open.isValidMenu() && open.getBlockEntity() == host
                && Objects.equals(open.getLocator(), locator) && open.stillValid(server);
    }

    protected BuildingMenu(MenuType<?> type, int id, Inventory inventory, Object host) {
        super(type, id, inventory, host);
        registerClientAction(SequenceWirelessMenu.OPEN, ByteBufCodecs.BOOL, wireless::open);
        registerClientAction(SequenceWirelessMenu.PAGE, ByteBufCodecs.VAR_INT, wireless::page);
        registerClientAction(SequenceWirelessMenu.CONNECT, ByteBufCodecs.STRING_UTF8, wireless::connect);
        registerClientAction(SequenceWirelessMenu.DISCONNECT, wireless::disconnect);
        registerClientAction(RETURN, () -> {
            if (isServerSide() && getPlayer().containerMenu == this && getLocator() instanceof BuildingTerminalLocator locator
                    && locator.isValid(getPlayer())) {
                MenuOpener.open(BuildingTerminalMenu.TYPE, getPlayer(), MenuLocators.forInventorySlot(locator.terminalSlot()));
            }
        });
    }

    public void requestTerminal() { if (isClientSide()) sendClientAction(RETURN); }
    public void requestWirelessOpen(boolean open) { if (isClientSide()) sendClientAction(SequenceWirelessMenu.OPEN, open); }
    public void requestWirelessPage(int page) { if (isClientSide()) sendClientAction(SequenceWirelessMenu.PAGE, page); }
    public void requestWirelessConnect(String id) { if (isClientSide()) sendClientAction(SequenceWirelessMenu.CONNECT, id); }
    public void requestWirelessDisconnect() { if (isClientSide()) sendClientAction(SequenceWirelessMenu.DISCONNECT); }

    /** Keep terminal context across detail pages instead of reverting to a local, chunk-dependent locator. */
    protected final MenuHostLocator buildingLocator() {
        return getLocator() instanceof BuildingTerminalLocator ? getLocator() : MenuLocators.forBlockEntity(getBlockEntity());
    }

    @Override public boolean stillValid(Player player) {
        if (isServerSide() && getLocator() instanceof BuildingTerminalLocator locator && !locator.isValid(player)) return false;
        return super.stillValid(player);
    }

    @Override public void broadcastChanges() {
        if (isServerSide()) {
            terminalAccess = getLocator() instanceof BuildingTerminalLocator;
            if (getLocator() instanceof BuildingTerminalLocator locator && !locator.isValid(getPlayer())) {
                // Stop before AE2's identity check can load a now-unloaded target chunk.
                setValidMenu(false);
                return;
            }
            wireless.broadcast();
        }
        super.broadcastChanges();
    }
}
