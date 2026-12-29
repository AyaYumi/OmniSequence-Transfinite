package com.atir.molecularmanipulator.client;

import net.minecraft.client.input.KeyEvent;
import appeng.api.crafting.*;
import appeng.api.stacks.GenericStack;
import appeng.client.gui.style.ScreenStyle;
import appeng.menu.SlotSemantics;
import com.atir.molecularmanipulator.blockentity.MolecularAutoCrafter;
import com.atir.molecularmanipulator.menu.MolecularAutoCrafterConfigMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import java.util.Locale;
import java.util.stream.IntStream;

public final class MolecularAutoCrafterConfigScreen extends ResponsiveContainerScreen<MolecularAutoCrafterConfigMenu> {
    private static final int PAGE_SIZE=5;
    private OsqUi ui;
    private final AutoCrafterAmountDraft limitDraft=new AutoCrafterAmountDraft();
    private final AutoCrafterAmountDraft[] drafts=IntStream.range(0,MolecularAutoCrafter.MAX_INPUTS).mapToObj(i->new AutoCrafterAmountDraft()).toArray(AutoCrafterAmountDraft[]::new);
    private EditBox limit;
    private final EditBox[] fields=new EditBox[MolecularAutoCrafter.MAX_INPUTS];
    private Button limitApply,save;
    private final Button[] apply=new Button[MolecularAutoCrafter.MAX_INPUTS];
    private int page;
    private int displayedCount;
    private boolean ready, edited;
    private ItemStack decoded=ItemStack.EMPTY;
    private IPatternDetails pattern;
    public MolecularAutoCrafterConfigScreen(MolecularAutoCrafterConfigMenu menu,Inventory inventory,Component title,ScreenStyle style){super(menu,inventory,title,style);}
    @Override protected void init(){
        ui=new OsqUi("seq_autocrafter_config");imageWidth=ui.layout.width;imageHeight=ui.layout.height;super.init();sync();
        menu.getSlots(SlotSemantics.ENCODED_PATTERN).forEach(slot->{slot.x=-1000;slot.y=-1000;});
        limit=addScreenWidget(amountField("limit",limitDraft));
        limitApply=addScreenWidget(ui.button("limit_set",leftPos,topPos,()->tr("apply"),this::applyLimit));
        var target=addScreenWidget(ui.button("src_target",leftPos,topPos,()->OsqUi.tr("gui.molecularmanipulator.seq.s006"),()->setMode(true)));
        var network=addScreenWidget(ui.button("src_me",leftPos,topPos,()->OsqUi.tr("gui.molecularmanipulator.seq.s007"),()->setMode(false)));
        target.setTooltip(Tooltip.create(tr("limit_source_destination_hint")));
        network.setTooltip(Tooltip.create(tr("limit_source_network_hint")));
        ui.state(target,()->menu.outputLimitMode==MolecularAutoCrafter.OutputLimitMode.DESTINATION?"active":"normal");
        ui.state(network,()->menu.outputLimitMode==MolecularAutoCrafter.OutputLimitMode.NETWORK?"active":"normal");
        for(int i=0;i<fields.length;i++){final int input=i;
            fields[i]=addScreenWidget(amountField("rsv"+(i%PAGE_SIZE),drafts[i]));
            apply[i]=addScreenWidget(ui.button("ok"+(i%PAGE_SIZE),leftPos,topPos,()->tr("apply"),()->applyReserve(input)));
        }
        addScreenWidget(ui.button("back",leftPos,topPos,()->Component.translatable("gui.back"),menu::requestBack));
        save=addScreenWidget(ui.button("save",leftPos,topPos,()->tr("save_all"),this::applyAll));
        addScreenWidget(ui.button("prev",leftPos,topPos,()->tr("previous_page"),()->changePage(-1)));
        addScreenWidget(ui.button("next",leftPos,topPos,()->tr("next_page"),()->changePage(1)));
        ui.text("gui.molecularmanipulator.page",()->OsqUi.tr("gui.molecularmanipulator.page",page+1,pageCount()));
        for(var e:ui.layout.draw)if("text".equals(e.type)&&((e.baseline>=124&&e.baseline<218)||(e.x>=39&&e.x<158&&e.baseline<55)))ui.at(e.x,e.baseline,Component::empty);
        ui.omit("gui.molecularmanipulator.auto_craft_amount_range");
        ui.text("gui.molecularmanipulator.auto_craft_unsaved",()->tr(!valid()?"invalid_amount":dirty()?"unsaved":"saved"));
        ui.number(110,22,()->"#"+(menu.selectedSlot+1));
        refresh();
    }
    private EditBox amountField(String id,AutoCrafterAmountDraft draft){
        var field=ui.field(id,leftPos,topPos,font,tr("amount_range"));field.setMaxLength(19);
        field.setFilter(AutoCrafterAmountDraft::accepts);field.setValue(draft.text());
        field.setResponder(value->{draft.edit(value);edited=true;});field.setTooltip(Tooltip.create(tr("amount_range")));return field;
    }
    private void setMode(boolean target){if(target!=(menu.outputLimitMode==MolecularAutoCrafter.OutputLimitMode.DESTINATION))menu.requestOutputLimitModeToggle();}
    private boolean sync(){
        boolean changed=limitDraft.sync(menu.outputLimit);
        for(int i=0;i<drafts.length;i++)changed|=drafts[i].sync(menu.getReserve(i));
        return changed;
    }
    private int count(){return Math.clamp(menu.inputCount,0,fields.length);}
    private int pageCount(){return Math.max(1,Math.ceilDiv(count(),PAGE_SIZE));}
    private void changePage(int amount){page=Math.clamp(page+amount,0,pageCount()-1);setFocused(null);refresh();}
    private boolean valid(){if(limitDraft.value().isEmpty())return false;for(int i=0;i<count();i++)if(drafts[i].value().isEmpty())return false;return true;}
    private boolean dirty(){if(limitDraft.isDirty())return true;for(int i=0;i<count();i++)if(drafts[i].isDirty())return true;return false;}
    private void applyLimit(){if(details()!=null)limitDraft.value().ifPresent(menu::requestLimit);}
    private void applyReserve(int i){if(details()!=null&&i<count())drafts[i].value().ifPresent(value->menu.requestReserve(i,value));}
    private void applyAll(){if(!valid()||details()==null)return;if(limitDraft.isDirty())applyLimit();for(int i=0;i<count();i++)if(drafts[i].isDirty())applyReserve(i);}
    private void refresh(){if(limit==null)return;page=Math.min(page,pageCount()-1);ready=details()!=null;
        displayedCount=count();
        limit.active=ready;limitApply.active=ready&&limitDraft.value().isPresent()&&limitDraft.isDirty();
        if(!limit.getValue().equals(limitDraft.text()))limit.setValue(limitDraft.text());limit.setTextColor(limitDraft.value().isPresent()?ui.palette.ink:ui.palette.warn);
        for(int i=0;i<fields.length;i++){boolean visible=i<count()&&i/PAGE_SIZE==page;fields[i].visible=apply[i].visible=visible;fields[i].active=ready&&visible;
            apply[i].active=ready&&visible&&drafts[i].value().isPresent()&&drafts[i].isDirty();
            if(!fields[i].getValue().equals(drafts[i].text()))fields[i].setValue(drafts[i].text());fields[i].setTextColor(drafts[i].value().isPresent()?ui.palette.ink:ui.palette.warn);}
        save.active=ready&&valid()&&dirty();
        edited=false;
    }
    @Override protected void updateBeforeRender(){
        super.updateBeforeRender();
        if(sync()||edited||displayedCount!=count()||ready!=(details()!=null))refresh();
    }
    @Override public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if(wirelessPanelOpen())return super.keyPressed(event);if(key==257||key==335){if(limit.isFocused()){applyLimit();return true;}for(int i=0;i<count();i++)if(fields[i].visible&&fields[i].isFocused()){applyReserve(i);return true;}}return super.keyPressed(event);}
    private IPatternDetails details(){if(minecraft==null||minecraft.level==null)return null;var stack=menu.getSelectedPattern();if(!ItemStack.matches(decoded,stack)){
        decoded=stack.copy();try{pattern=stack.isEmpty()?null:PatternDetailsHelper.decodePattern(stack,minecraft.level);}catch(RuntimeException | LinkageError error){pattern=null;}}
        return pattern;
    }
    @Override public void drawBG(GuiGraphicsExtractor g,int x,int y,int mx,int my,float pt){if(ui!=null)ui.background(g,font,x,y);}
    @Override public void drawFG(GuiGraphicsExtractor g,int ox,int oy,int mx,int my){if(ui==null)return;ui.foreground(g,font);var d=details();if(d==null)return;
        AEStackIcon.draw(g,d.getPrimaryOutput(),17,39);ui.centeredText(g,d.getPrimaryOutput().what().getDisplayName(),39,47,112,ui.palette.ink);
        ui.centeredText(g,tr("state."+menu.state.name().toLowerCase(Locale.ROOT)),46,61,106,ui.palette.ink);
        for(int i=page*PAGE_SIZE;i<Math.min(count(),(page+1)*PAGE_SIZE);i++){if(i>=d.getInputs().length)break;var options=d.getInputs()[i].getPossibleInputs();if(options.length==0)continue;
            GenericStack s=options[0];var row=ui.layout.findControl("rsv"+(i%PAGE_SIZE));
            AEStackIcon.draw(g,s,17,Math.round(row.y)+1);ui.centeredText(g,s.what().getDisplayName(),39,row.y+row.h/2,112,ui.palette.ink);}
    }
    private static Component tr(String key){return OsqUi.tr("gui.molecularmanipulator.auto_craft_"+key);}
}
