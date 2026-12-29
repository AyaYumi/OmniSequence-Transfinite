package com.atir.molecularmanipulator.client;

import net.minecraft.client.input.KeyEvent;
import appeng.client.api.AEKeyRendering;
import appeng.api.stacks.AEFluidKey;
import appeng.client.gui.style.ScreenStyle;
import appeng.menu.SlotSemantics;
import com.atir.molecularmanipulator.menu.MatterFabricationPatternAssemblyMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import java.util.List;

/** Supplied layout with rename drafts, server-backed tab changes and cache paging. */
public final class MatterFabricationPatternAssemblyScreen extends ResponsiveContainerScreen<MatterFabricationPatternAssemblyMenu> {
    private OsqUi ui;
    private EditBox nameField;
    private int displayedView=-1;
    private boolean initializedName;
    private Button previous,next,refund;
    public MatterFabricationPatternAssemblyScreen(MatterFabricationPatternAssemblyMenu menu,Inventory inventory,Component title,ScreenStyle style){super(menu,inventory,title,style);}
    @Override protected void init(){
        String draft=nameField==null?null:nameField.getValue();displayedView=menu.view;
        ui=new OsqUi(menu.view==3?"fab_assembly_catalyst":menu.view==1||menu.view==2?"fab_assembly_input":"fab_assembly_patterns");
        imageWidth=ui.layout.width;imageHeight=ui.layout.height;super.init();
        ui.inventory(menu);ui.slots(menu.getSlots(SlotSemantics.ENCODED_PATTERN),"pat");
        ui.slots(menu.getSlots(SlotSemantics.MACHINE_INPUT),menu.view==3?"cat":"pat");ui.slots(menu.getSlots(SlotSemantics.ENCODED_PATTERN),"pat");
        nameField=addScreenWidget(ui.field("name",leftPos,topPos,font,text("name_hint")));
        if(draft!=null)nameField.setValue(draft);
        else if(!menu.assemblyName.isBlank()){nameField.setValue(menu.assemblyName);initializedName=true;}
        addScreenWidget(ui.button("save",leftPos,topPos,()->text("rename"),this::saveName));
        String[] keys={"patterns","input_tab","output_tab","catalysts"};
        for(int i=0;i<4;i++){final int selected=i;
            addScreenWidget(ui.tab("tab"+i,leftPos,topPos,()->buffer(keys[selected]),
                    ()->menu.view==selected,()->menu.requestView(selected)));
        }
        if(menu.view==1||menu.view==2){
            previous=addScreenWidget(ui.button("prev",leftPos,topPos,()->Component.translatable("gui.molecularmanipulator.previous_page"),()->menu.requestPage(menu.bufferState.page()-1)));
            next=addScreenWidget(ui.button("next",leftPos,topPos,()->Component.translatable("gui.molecularmanipulator.next_page"),()->menu.requestPage(menu.bufferState.page()+1)));
            ui.text("gui.molecularmanipulator.page",()->OsqUi.tr("gui.molecularmanipulator.page",menu.bufferState.page()+1,menu.bufferState.pages()));
            for(var e:ui.layout.draw)if("text".equals(e.type)&&e.baseline>=98&&e.baseline<180)ui.at(e.x,e.baseline,Component::empty);
            ui.hide(e -> "slot".equals(e.kind) && "buf".equals(e.id));
            // The source's per-row extract controls have no corresponding server operation.
            // Do not fabricate one or attach a bulk refund to a single-item button.
            ui.visible=e->!("ctl".equals(e.kind)&&e.id!=null&&e.id.startsWith("take"))
                    &&!(e.sprite!=null&&e.sprite.contains("/icons/")&&e.x>=160&&e.y>=95&&e.y<178)
                    && !("tip".equals(e.kind));
        }
        if(menu.view!=3){
            refund=addScreenWidget(ui.button("return",leftPos,topPos,()->buffer("refund"),menu::requestRefund));
            refund.setTooltip(Tooltip.create(buffer("refund_hint")));
        }
        else {var unused=ui.layout.findControl("return");ui.hide(e->ui.layout.owns(unused,e));}
        ui.omit("gui.molecularmanipulator.fab.s001");
        ui.text("gui.molecularmanipulator.fabrication.buffer.network_online",()->buffer(menu.networkOnline?"network_online":"network_offline"));
        ui.number(160.42f,22,()->menu.occupied+" / 36");ui.at(170.19f,22,Component::empty);
        ui.text("gui.molecularmanipulator.fabrication.buffer.catalyst_types",
                ()->OsqUi.tr("gui.molecularmanipulator.fabrication.buffer.catalyst_types",menu.sharedCatalystTypes));
        ui.text("gui.molecularmanipulator.fab.s010",()->buffer(menu.view==2?"output_tab":"input_tab"));
        menu.updatePatternSlots();
        refreshControls();
    }
    private void refreshControls(){
        if(previous!=null){previous.active=menu.bufferState.page()>0;next.active=menu.bufferState.page()+1<menu.bufferState.pages();}
        if(refund!=null)refund.active=menu.canRefund;
    }
    @Override protected void updateBeforeRender(){
        super.updateBeforeRender();
        refreshControls();
    }
    private void syncView(){
        if(displayedView==menu.view)return;
        previous=next=refund=null;
        rebuildWidgets();
    }
    private void saveName(){menu.requestRename(nameField.getValue());nameField.setFocused(false);}
    @Override public void containerTick(){super.containerTick();syncView();
        if(!initializedName&&!menu.assemblyName.isBlank()&&!nameField.isFocused()){nameField.setValue(menu.assemblyName);initializedName=true;}refreshControls();}
    @Override public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if(wirelessPanelOpen())return super.keyPressed(event);if(nameField.isFocused()&&(key==257||key==335)){saveName();return true;}return super.keyPressed(event);}
    @Override public void drawBG(GuiGraphicsExtractor g,int x,int y,int mx,int my,float pt){if(ui==null)return;
        centerMetadata("assembly_catalyst_count", "assembly_catalyst_count_icon",
                OsqUi.tr("gui.molecularmanipulator.fabrication.buffer.catalyst_types",menu.sharedCatalystTypes));
        ui.background(g,font,x,y);
    }
    @Override public void drawFG(GuiGraphicsExtractor g,int ox,int oy,int mx,int my){if(ui==null)return;ui.foreground(g,font);
        if(menu.view!=1&&menu.view!=2)return;
        var state=menu.bufferState;
        if(state.unavailable()||state.contents().isEmpty()){
            ui.centeredText(g,buffer(state.unavailable()?"unavailable":"empty"),14,158,162,ui.palette.ink3);
            return;
        }
        for(int i=0;i<Math.min(com.atir.molecularmanipulator.menu.MatterPatternBufferMenuState.PAGE_SIZE,state.contents().size());i++){
            var stack=state.contents().get(i);float y=112+i*22;
            ui.slotBackground(g,14,y);
            AEKeyRendering.drawInGui(minecraft,g,15,Math.round(y)+1,stack.what());
            ui.centeredText(g,stack.what().getDisplayName(),37,y+9,139,ui.palette.ink);
            ui.centeredText(g,Component.literal(OsqUi.compact(stack.amount())+(stack.what() instanceof AEFluidKey?" mB":"")),37,y+19,139,ui.palette.ink);
        }
    }
    /** Center each live icon/label group inside the left metadata column, not its example string. */
    private void centerMetadata(String textId, String iconId, Component value) {
        var label=ui.layout.find(textId);var icon=ui.layout.find(iconId);
        if(label==null||icon==null)return;
        var panel=ui.layout.find("meta");
        float columnWidth=panel.w;
        var ink=com.atir.molecularmanipulator.client.gui.theme.OsqIconInk.center(icon.sprite);
        float iconWidth=icon.w*ink.width();
        float textWidth=Math.min(columnWidth-16-iconWidth-3,com.atir.molecularmanipulator.client.gui.theme.OsqFonts.widthF(
                font,value.getString(),com.atir.molecularmanipulator.client.gui.theme.OsqFonts.id(label.fontId),label.size));
        float groupWidth=iconWidth+3+textWidth;
        float left=panel.x+(columnWidth-groupWidth)/2;
        icon.drawX=left+iconWidth/2-ink.x()*icon.w;
        icon.drawY=label.centerY-ink.y()*icon.h;
        label.drawX=left+iconWidth+3;
        label.w=textWidth;
    }
    @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){
        if(wirelessPanelOpen())return super.mouseScrolled(mx,my,sx,sy);
        double x=logicalMouseX(mx)-leftPos,y=logicalMouseY(my)-topPos;
        if((menu.view==1||menu.view==2)&&x>=8&&x<182&&y>=112&&y<202&&sy!=0){menu.requestPage(menu.bufferState.page()+(sy<0?1:-1));return true;}
        return super.mouseScrolled(mx,my,sx,sy);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx,int my,float pt){
        // Switch layouts before responsive rendering snapshots the current widgets.
        syncView();
        super.extractRenderState(g,mx,my,pt);
        if(wirelessPanelOpen())return;
        double x=logicalMouseX(mx)-leftPos,y=logicalMouseY(my)-topPos;
        if((menu.view==1||menu.view==2)&&!menu.bufferState.unavailable()&&x>=14&&x<176&&y>=112&&y<202){int row=(int)((y-112)/22);
            if(row<menu.bufferState.contents().size()){var s=menu.bufferState.contents().get(row);g.setComponentTooltipForNextFrame(font,List.of(s.what().getDisplayName(),Component.literal(DisplayNumbers.exact(s.amount()))),mx,my);}}
    }
    private static Component buffer(String key){return OsqUi.tr("gui.molecularmanipulator.fabrication.buffer."+key);}
    private static Component text(String key){return OsqUi.tr("gui.molecularmanipulator.fabrication.pattern."+key);}
}
