package harvesttrade.mentor;

import harvesttrade.client.*;
import harvesttrade.cooking.*;
import java.math.BigDecimal;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.registries.ForgeRegistries;

public final class MentorScreen extends AbstractContainerScreen<Mentor.Menu>{
    public int tab;private final int[] offsets={0,0},selected={0,0};private int visibleRows,half;private UiButton buy,read;
    public MentorScreen(Mentor.Menu menu,Inventory inventory,Component title){super(menu,inventory,title);imageWidth=384;imageHeight=238;}
    private List<Integer> indices(){List<Integer> rows=new ArrayList<>();for(int i=0;i<menu.rows.size();i++)if(menu.rows.get(i).tab().equals(tab==0?"recipes":"supplies"))rows.add(i);return rows;}
    public int selectedRow(){var rows=indices();return rows.isEmpty()?-1:rows.get(Math.min(selected[tab],rows.size()-1));}
    public static String money(long micro){return BigDecimal.valueOf(micro,4).stripTrailingZeros().toPlainString();}
    private Component name(Mentor.Offer offer){return net.minecraft.client.resources.language.I18n.exists(offer.title())?Component.translatable(offer.title()):icon(offer).getHoverName();}
    private ItemStack icon(Mentor.Offer offer){var item=ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(offer.icon()));return new ItemStack(item==null?Items.BOOK:item);}
    @Override protected void init(){
        imageWidth=Math.min(384,width-8);imageHeight=Math.min(238,height-4);half=imageWidth/2;visibleRows=Math.max(2,(imageHeight-92)/32);super.init();var rows=indices();offsets[tab]=Math.min(offsets[tab],Math.max(0,rows.size()-visibleRows));selected[tab]=Math.min(selected[tab],Math.max(0,rows.size()-1));
        for(int i=0;i<2;i++){final int target=i;var bookmark=addRenderableWidget(new UiButton(leftPos+18+i*(half-36)/2,topPos+33,(half-38)/2,20,Component.translatable(i==0?"mentor.harvesttrade.recipes":"mentor.harvesttrade.supplies"),b->{tab=target;rebuildWidgets();}));bookmark.bookmark=true;bookmark.chosen=tab==i;}
        for(int line=0;line<visibleRows && offsets[tab]+line<rows.size();line++){int at=offsets[tab]+line;var row=addRenderableWidget(new UiButton(leftPos+18,topPos+60+line*32,half-39,29,Component.empty(),b->{selected[tab]=at;rebuildWidgets();}));row.paperEntry=true;row.chosen=selected[tab]==at;}
        buy=addRenderableWidget(new UiButton(leftPos+half+18,topPos+imageHeight-67,half-36,22,Component.translatable("gui.harvesttrade.buy"),b->{int index=selectedRow();if(index>=0)Mentor.CHANNEL.sendToServer(new Mentor.Buy(menu.containerId,menu.token,menu.nextSequence++,index));}));
        read=addRenderableWidget(new UiButton(leftPos+half+18,topPos+imageHeight-41,half-36,22,Component.translatable("gui.harvesttrade.read"),b->{int index=selectedRow();if(index>=0)Cooking.CHANNEL.sendToServer(new RecipeBooks.ReadKnown(menu.containerId,menu.token,index));}));
    }
    @Override protected void containerTick(){super.containerTick();int index=selectedRow();buy.active=index>=0 && menu.rowStatus(index)>0 && menu.rows.get(index).microcoins()>0;read.visible=tab==0;read.active=index>=0 && menu.rowStatus(index)==2;}
    private void scroll(int delta){offsets[tab]=Math.max(0,Math.min(Math.max(0,indices().size()-visibleRows),offsets[tab]+delta));rebuildWidgets();}
    @Override public boolean mouseScrolled(double x,double y,double delta){if(x>=leftPos+12 && x<leftPos+half && y>=topPos+58 && y<topPos+imageHeight-30){scroll(delta>0?-1:1);return true;}return super.mouseScrolled(x,y,delta);}
    @Override public boolean mouseClicked(double x,double y,int button){if(button==0 && x>=leftPos+half-17 && x<leftPos+half-6 && y>=topPos+60 && y<topPos+imageHeight-34){int max=Math.max(0,indices().size()-visibleRows);offsets[tab]=Math.max(0,Math.min(max,(int)((y-topPos-60)/(imageHeight-94)*max)));rebuildWidgets();return true;}return super.mouseClicked(x,y,button);}
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){if(button==0 && x>=leftPos+half-21 && x<leftPos+half)return mouseClicked(x,y,button);return super.mouseDragged(x,y,button,dx,dy);}
    @Override public void render(GuiGraphics g,int x,int y,float partial){renderBackground(g);super.render(g,x,y,partial);renderTooltip(g,x,y);}
    @Override protected void renderBg(GuiGraphics g,float p,int mx,int my){UiArt.book(g,leftPos,topPos,imageWidth,imageHeight);UiArt.scroll(g,leftPos+half-15,topPos+60,imageHeight-94,offsets[tab],indices().size(),visibleRows);}
    @Override protected void renderLabels(GuiGraphics g,int mx,int my){
        UiArt.text(g,title,20,15,half-40,UiArt.INK);UiArt.text(g,Component.translatable("mentor.harvesttrade.balance",menu.balance()),half+16,15,half-32,UiArt.GOLD);var rows=indices();
        for(int line=0;line<visibleRows && offsets[tab]+line<rows.size();line++){int index=rows.get(offsets[tab]+line);var offer=menu.rows.get(index);int y=60+line*32;g.renderItem(icon(offer),23,y+6);UiArt.text(g,name(offer),43,y+5,half-102,UiArt.INK);var cost=money(offer.microcoins());g.drawString(font,cost,half-27-font.width(cost),y+5,UiArt.GOLD,false);var status=tab==1?Component.translatable("mentor.harvesttrade.quantity",offer.quantity()):Component.translatable(menu.rowStatus(index)==2?"mentor.harvesttrade.known":menu.rowStatus(index)==0?"mentor.harvesttrade.unavailable":"mentor.harvesttrade.unread");UiArt.text(g,status,43,y+18,half-65,UiArt.MUTED);}
        int index=selectedRow();if(index<0)return;var offer=menu.rows.get(index);var titleLines=font.split(name(offer),half-36);for(int i=0;i<Math.min(2,titleLines.size());i++)g.drawString(font,titleLines.get(i),half+18,35+i*9,UiArt.INK,false);g.pose().pushPose();g.pose().translate(half+half/2-16,58,0);g.pose().scale(2,2,1);g.renderItem(icon(offer),0,0);g.pose().popPose();
        var description=tab==0 && offer.recipes().size()==1?Component.translatable("book.harvesttrade.flavor."+ResourceLocation.tryParse(offer.recipes().get(0)).getPath()):Component.translatable(offer.description());var lines=font.split(description,half-36);for(int i=0;i<Math.min(4,lines.size());i++)g.drawString(font,lines.get(i),half+18,99+i*9,UiArt.INK,false);UiArt.text(g,Component.translatable("gui.harvesttrade.price",money(offer.microcoins())),half+18,139,half-36,UiArt.GOLD);if(tab==1)UiArt.text(g,Component.translatable("mentor.harvesttrade.quantity",offer.quantity()),half+18,153,half-36,UiArt.MUTED);
        String message=switch(menu.status()){case 1->"mentor.harvesttrade.goods_bought";case 2->"mentor.harvesttrade.poor";case 3->"mentor.harvesttrade.full";case 4->"mentor.harvesttrade.invalid";default->"gui.harvesttrade.mentor_hint";};UiArt.text(g,Component.translatable(message),19,imageHeight-21,half-40,UiArt.MUTED);
    }
    @Mod.EventBusSubscriber(modid="harvesttrade",bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)public static class Setup{@SubscribeEvent public static void setup(FMLClientSetupEvent event){event.enqueueWork(()->net.minecraft.client.gui.screens.MenuScreens.register(Mentor.MENU.get(),MentorScreen::new));}}
}
