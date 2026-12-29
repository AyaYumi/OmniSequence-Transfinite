package com.atir.molecularmanipulator.client;

import appeng.client.gui.style.ScreenStyle;
import com.atir.molecularmanipulator.blockentity.MolecularCenterBlockEntity.QuantumLinkState;
import com.atir.molecularmanipulator.menu.OmniComputationMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import java.util.Locale;

/** Supplied light/dark layout, live AE2 data and server-authoritative actions. */
public final class OmniComputationScreen extends ResponsiveContainerScreen<OmniComputationMenu> {
    private OsqUi ui;
    private Button dismantle;
    private long dismantleArmedAt;
    public OmniComputationScreen(OmniComputationMenu menu, Inventory inventory, Component title, ScreenStyle style) {
        super(menu, inventory, title, style);
    }
    @Override protected void init() {
        ui=new OsqUi("omni_core");
        imageWidth=ui.layout.width; imageHeight=ui.layout.height+24;
        super.init(); ui.inventory(menu);
        // Preserve authored layout; fit the extra control below it rather than over its headings.
        addScreenWidget(new MachineEffectButton(ui, ui.buttonBox(imageWidth - 128, ui.layout.height + 3, 120, 18), leftPos, topPos,
                () -> menu.dynamicEffectOverride, menu::requestDynamicEffectLevel));
        addScreenWidget(ui.button("refresh",leftPos,topPos,() -> tr("refresh"),menu::requestRefresh));
        dismantle=addScreenWidget(ui.button("dismantle",leftPos,topPos,
                () -> dismantleArmedAt>0 ? OsqUi.tr("gui.molecularmanipulator.fabrication.dismantle_confirm") : tr("dismantle"), () -> {
            long now=net.minecraft.util.Util.getMillis();
            if(dismantleArmedAt==0){dismantleArmedAt=now;return;}
            if(now-dismantleArmedAt>=250){menu.requestDismantle();dismantleArmedAt=0;}
        }));
        ui.state(dismantle,()->dismantleArmedAt>0?"confirm":"danger");
        ui.text("gui.molecularmanipulator.omni.formed",()->tr(menu.formed?"formed":"incomplete"));
        ui.text("gui.molecularmanipulator.omni.online",()->tr(menu.networkOnline?"online":"offline"));
        ui.text("gui.molecularmanipulator.omni.calculating",()->menu.activeMaterialCalculations>0
                ?tr("calculating",menu.activeMaterialCalculations):tr("calculation_idle"));
        ui.text("gui.molecularmanipulator.omni.calculation_stats",()->tr("calculation_stats",menu.completedMaterialCalculations,menu.lastMaterialCalculationMillis));
        ui.text("gui.molecularmanipulator.quantum_state.connected",()->OsqUi.tr("gui.molecularmanipulator.quantum_state."+menu.quantumLinkState.name().toLowerCase(Locale.ROOT)));
        ui.text("gui.molecularmanipulator.fab.s025", () -> OsqUi.tr("gui.molecularmanipulator.remote_target"));
        ui.at(302.39f,238.5f,()->menu.wirelessBound
                ? OsqUi.tr("gui.molecularmanipulator.wireless_hub.short")
                : Component.literal("-"));
        ui.at(253,96,()->capacity(menu.storageBytes, true));
        ui.at(314,96,()->capacity(menu.cpuParallel, false));
        ui.width(253,96,56);
        ui.width(314,96,56);
        ui.number(252,147,()->menu.activeJobs);ui.number(314,147,()->menu.cpuLanes);
        ui.number(17,57,()->"65×35×65 · "+menu.missingParts);
        ui.number(16.5f,97,()->menu.correctParts);
        ui.number(28.48f,97,()->"");ui.number(60.05f,97,()->"/ "+menu.totalParts);ui.number(70.06f,97,()->"");
        ui.width(16.5f,97,41);
        ui.width(60.05f,97,30);
        ui.width(283,224.89f,109);
        ui.sprite(17,43,()->ui.sprite("dot_"+(menu.formed?"ok":"warn")));
        ui.sprite(296.83f,56,()->ui.sprite("dot_"+(menu.networkOnline?"ok":"mute")));
        ui.sprite(276,222.89f,()->ui.sprite("dot_"+(!menu.wirelessBound
                ?"mute":quantumConnected()?"ok":"warn")));
        ui.color("gui.molecularmanipulator.quantum_state.connected",()->!menu.wirelessBound
                ?ui.palette.ink3:quantumConnected()?ui.palette.ok:ui.palette.warn);
        refresh();
    }
    static Component capacity(long value, boolean storage) {
        if (value == Long.MAX_VALUE) return Component.translatable("gui.molecularmanipulator.omni.infinite");
        if (!storage) return Component.literal(DisplayNumbers.compact(value));
        if (value >= 1L << 30) return Component.literal((value >> 30) + " GiB");
        if (value >= 1L << 20) return Component.literal((value >> 20) + " MiB");
        return Component.literal(value + " B");
    }
    private boolean quantumConnected() {
        return menu.quantumLinkState == QuantumLinkState.CONNECTED;
    }
    private Component tr(String key,Object...args){return OsqUi.tr("gui.molecularmanipulator.omni."+key,args);}
    private void refresh(){
        if(dismantle!=null)dismantle.active=!menu.dismantling&&menu.dismantlableBlocks>0;
        if(dismantleArmedAt>0&&net.minecraft.util.Util.getMillis()-dismantleArmedAt>3000)dismantleArmedAt=0;
    }
    @Override protected void updateBeforeRender(){super.updateBeforeRender();refresh();}
    @Override public void drawBG(GuiGraphicsExtractor g,int x,int y,int mx,int my,float pt){if(ui!=null)ui.background(g,font,x,y);}
    @Override public void drawFG(GuiGraphicsExtractor g,int x,int y,int mx,int my){if(ui!=null)ui.foreground(g,font);}
}
