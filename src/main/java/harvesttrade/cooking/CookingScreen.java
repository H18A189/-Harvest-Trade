package harvesttrade.cooking;

import harvesttrade.client.*;
import harvesttrade.economy.food.FoodMarket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

public final class CookingScreen extends AbstractContainerScreen<Cooking.Menu>{
    private UiButton normal,careful,hit,plus,minus,maximum;
    public CookingScreen(Cooking.Menu menu,Inventory inventory,Component title){super(menu,inventory,title);imageWidth=320;imageHeight=238;}
    private void action(int kind){Cooking.CHANNEL.sendToServer(new Cooking.Action(menu.containerId,menu.token,menu.nextSequence++,kind));}
    private UiButton button(String key,int x,int y,int w,int h,int kind){return addRenderableWidget(new UiButton(leftPos+x,topPos+y,w,h,Component.translatable(key),b->action(kind)));}
    @Override protected void init(){super.init();normal=button("cooking.harvesttrade.normal",122,106,84,24,6);careful=button("cooking.harvesttrade.careful",210,106,98,24,2);hit=button("cooking.harvesttrade.hit",218,119,90,18,3);minus=button("gui.harvesttrade.minus",204,84,22,18,4);plus=button("gui.harvesttrade.plus",230,84,22,18,1);maximum=button("gui.harvesttrade.maximum",256,84,52,18,5);}
    @Override protected void containerTick(){super.containerTick();boolean running=menu.state()==1,ready=menu.state()==0 && menu.choice()!=null && menu.available()>=menu.portions();normal.visible=careful.visible=!running;normal.active=careful.active=ready;hit.visible=hit.active=running;minus.active=plus.active=maximum.active=ready;}
    @Override public boolean keyPressed(int key,int scan,int modifiers){if(key==32 && menu.state()==1){action(3);return true;}return super.keyPressed(key,scan,modifiers);}
    @Override public void render(GuiGraphics g,int x,int y,float partial){renderBackground(g);super.render(g,x,y,partial);renderTooltip(g,x,y);
        if(x>=leftPos+10 && x<leftPos+75 && y>=topPos+146 && y<topPos+217){var rank=Component.translatable("cooking.harvesttrade.rank."+menu.chefLevel());var text=menu.nextThreshold()>0?Component.translatable("cooking.harvesttrade.progress_tooltip",rank,CookingRules.formatXp(menu.chefXp()),CookingRules.formatXp(menu.nextThreshold()),menu.maxPortions()):Component.translatable("cooking.harvesttrade.master_tooltip",rank,CookingRules.formatXp(menu.chefXp()),menu.maxPortions());g.renderTooltip(font,text,x,y);}
        if(menu.qualityIndex()>=0 && x>=leftPos+251 && x<leftPos+311 && y>=topPos+147 && y<topPos+201)g.renderTooltip(font,CookingTooltips.qualityText(FoodMarket.Quality.values()[menu.qualityIndex()]),x,y);
    }
    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my){
        UiArt.wood(g,leftPos,topPos,320,238);UiArt.panel(g,"page",leftPos+16,topPos+33,93,73);UiArt.panel(g,"page",leftPos+120,topPos+33,188,70);for(var slot:menu.slots)UiArt.slot(g,leftPos+slot.x,topPos+slot.y);
        if(menu.choice()!=null){g.renderItem(menu.choice().result(),leftPos+145,topPos+62);g.renderItemDecorations(font,menu.choice().result().copyWithCount(menu.portions()),leftPos+145,topPos+62);}
        if(menu.state()==1){int x=leftPos+122,y=topPos+106,w=186;g.fill(x,y,x+w,y+9,0xffa29a87);int yellow=w*menu.config.yellowWidth()/1000,green=w*menu.config.greenWidth()/1000,center=w*menu.target()/1000;g.fill(x+center-yellow/2,y,x+center+(yellow+1)/2,y+9,0xffbca054);g.fill(x+center-green/2,y,x+center+(green+1)/2,y+9,0xff799650);int pointer=CookingMath.pointer(Math.max(0,minecraft.level.getGameTime()-menu.startTick()),menu.config.cycleTicks());g.fill(x+pointer*w/1000,y-2,x+pointer*w/1000+2,y+11,0xff543a24);for(int i=0;i<4;i++)g.fill(leftPos+122+i*22,topPos+122,leftPos+140+i*22,topPos+130,i<menu.hits()?0xff718b43:0xffb8a582);}
        g.fill(leftPos+12,topPos+188,leftPos+70,topPos+192,0xffb09a71);g.fill(leftPos+12,topPos+188,leftPos+12+58*menu.chefProgress()/1000,topPos+192,0xff6c8542);
    }
    @Override protected void renderLabels(GuiGraphics g,int mx,int my){
        UiArt.text(g,title,13,13,220,UiArt.INK);UiArt.text(g,Component.translatable("gui.harvesttrade.manual_grid"),20,110,91,UiArt.MUTED);UiArt.text(g,menu.choice()==null?Component.translatable("gui.harvesttrade.no_match"):menu.choice().result().getHoverName(),129,37,172,UiArt.INK);UiArt.text(g,Component.translatable("gui.harvesttrade.batch",menu.portions(),menu.available()),129,49,175,UiArt.MUTED);
        Component status=menu.state()==1?Component.translatable("cooking.harvesttrade.running"):menu.state()==2?Component.translatable("cooking.harvesttrade.done"):Component.translatable(menu.message()==4?"gui.harvesttrade.ambiguous":"gui.harvesttrade.layout_hint");UiArt.text(g,status,13,135,294,UiArt.MUTED);
        g.drawWordWrap(font,Component.translatable("cooking.harvesttrade.rank."+menu.chefLevel()),12,148,60,UiArt.INK);UiArt.text(g,Component.literal("XP "+CookingRules.formatXp(menu.chefXp())),12,176,60,UiArt.GOLD);UiArt.text(g,Component.translatable("cooking.harvesttrade.max",menu.maxPortions()),12,198,60,UiArt.MUTED);UiArt.text(g,Component.translatable("cooking.harvesttrade.quality_label"),251,148,58,UiArt.MUTED);
        if(menu.qualityIndex()>=0)g.drawString(font,Component.literal(FoodMarket.Quality.values()[menu.qualityIndex()].name()).withStyle(CookingTooltips.color(FoodMarket.Quality.values()[menu.qualityIndex()])),251,162,UiArt.INK,false);UiArt.text(g,Component.translatable("cooking.harvesttrade.award",CookingRules.formatXp(menu.earnedXp())),251,180,58,UiArt.GOLD);UiArt.text(g,menu.accuracy()<0?Component.translatable("cooking.harvesttrade.normal"):Component.translatable("cooking.harvesttrade.accuracy",menu.accuracy(),menu.hits(),4),12,222,291,UiArt.INK);
    }
    @Mod.EventBusSubscriber(modid="harvesttrade",bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT) public static class Setup{@SubscribeEvent public static void setup(FMLClientSetupEvent e){e.enqueueWork(()->net.minecraft.client.gui.screens.MenuScreens.register(Cooking.MENU.get(),CookingScreen::new));}}
}
