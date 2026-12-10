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
    public int tab=1;private final int[] offsets={0,0},selected={0,0};private int visibleRows,half;private UiButton buy;private int foodQuantity=64,lastFoodRows=-1;
    public MentorScreen(Mentor.Menu menu,Inventory inventory,Component title){super(menu,inventory,title);imageWidth=384;imageHeight=238;}
    private List<Integer> indices(){List<Integer> rows=new ArrayList<>();if(tab==0&&menu.culinarian){if(menu.foodState!=null)for(int i=0;i<menu.foodState.rows().size();i++)rows.add(i);return rows;}for(int i=0;i<menu.rows.size();i++)if(menu.rows.get(i).tab().equals(tab==0?"recipes":"supplies"))rows.add(i);return rows;}
    public int selectedRow(){var rows=indices();return rows.isEmpty()?-1:rows.get(Math.min(selected[tab],rows.size()-1));}
    public static String money(long micro){return BigDecimal.valueOf(micro,4).stripTrailingZeros().toPlainString();}
    private Component name(Mentor.Offer offer){return net.minecraft.client.resources.language.I18n.exists(offer.title())?Component.translatable(offer.title()):icon(offer).getHoverName();}
    private ItemStack icon(Mentor.Offer offer){var item=ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(offer.icon()));return new ItemStack(item==null?Items.BOOK:item);}
    @Override protected void init(){
        imageWidth=Math.min(384,width-8);imageHeight=Math.min(238,height-4);half=imageWidth/2;visibleRows=Math.max(2,(imageHeight-92)/32);super.init();var rows=indices();offsets[tab]=Math.min(offsets[tab],Math.max(0,rows.size()-visibleRows));selected[tab]=Math.min(selected[tab],Math.max(0,rows.size()-1));
        var bookmark=addRenderableWidget(new UiButton(leftPos+18,topPos+33,menu.culinarian?(half-40)/2:half-38,20,Component.translatable("mentor.harvesttrade.supplies"),b->{tab=1;rebuildWidgets();}));bookmark.bookmark=true;bookmark.chosen=tab==1;
        if(menu.culinarian){var foodTab=addRenderableWidget(new UiButton(leftPos+half/2,topPos+33,half/2-20,20,Component.translatable("foodtrade.harvesttrade.tab"),b->{tab=0;rebuildWidgets();}));foodTab.bookmark=true;foodTab.chosen=tab==0;}
        for(int line=0;line<visibleRows && offsets[tab]+line<rows.size();line++){int at=offsets[tab]+line;var row=addRenderableWidget(new UiButton(leftPos+18,topPos+60+line*32,half-39,29,Component.empty(),b->{selected[tab]=at;rebuildWidgets();}));row.paperEntry=true;row.chosen=selected[tab]==at;}
        buy=addRenderableWidget(new UiButton(leftPos+half+18,topPos+imageHeight-67,half-36,22,Component.translatable("gui.harvesttrade.buy"),b->{int index=selectedRow();if(tab==0&&menu.culinarian){if(index>=0){var q=menu.foodState;if(quoted(index))Mentor.CHANNEL.sendToServer(new harvesttrade.economy.food.FoodTrading.Confirm(menu.containerId,menu.token,menu.nextSequence++,q.quote(),q.accepted(),q.payment()));else Mentor.CHANNEL.sendToServer(new harvesttrade.economy.food.FoodTrading.Request(menu.containerId,menu.token,menu.nextSequence++,index,foodQuantity));}}else if(index>=0)Mentor.CHANNEL.sendToServer(new Mentor.Buy(menu.containerId,menu.token,menu.nextSequence++,index));}));
        if(tab==0&&menu.culinarian){int i=0;for(int amount:new int[]{1,16,64,256}){var button=addRenderableWidget(new UiButton(leftPos+half+18+i++*(half-36)/4,topPos+150,(half-40)/4,17,Component.literal(String.valueOf(amount)),b->{foodQuantity=amount;}));}}
    }
    @Override protected void containerTick(){super.containerTick();if(tab==0&&menu.culinarian){int count=indices().size();if(count!=lastFoodRows){lastFoodRows=count;rebuildWidgets();}int index=selectedRow();buy.active=index>=0&&menu.foodState!=null&&menu.foodState.rows().get(index).available()>0;buy.setMessage(Component.translatable(quoted(index)?"foodtrade.harvesttrade.confirm":"foodtrade.harvesttrade.quote"));return;}int index=selectedRow();buy.active=index>=0 && menu.rowStatus(index)>0 && menu.rows.get(index).microcoins()>0;}
    private void scroll(int delta){offsets[tab]=Math.max(0,Math.min(Math.max(0,indices().size()-visibleRows),offsets[tab]+delta));rebuildWidgets();}
    @Override public boolean mouseScrolled(double x,double y,double delta){if(x>=leftPos+12 && x<leftPos+half && y>=topPos+58 && y<topPos+imageHeight-30){scroll(delta>0?-1:1);return true;}return super.mouseScrolled(x,y,delta);}
    @Override public boolean mouseClicked(double x,double y,int button){if(button==0 && x>=leftPos+half-17 && x<leftPos+half-6 && y>=topPos+60 && y<topPos+imageHeight-34){int max=Math.max(0,indices().size()-visibleRows);offsets[tab]=Math.max(0,Math.min(max,(int)((y-topPos-60)/(imageHeight-94)*max)));rebuildWidgets();return true;}return super.mouseClicked(x,y,button);}
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){if(button==0 && x>=leftPos+half-21 && x<leftPos+half)return mouseClicked(x,y,button);return super.mouseDragged(x,y,button,dx,dy);}
    @Override public void render(GuiGraphics g,int x,int y,float partial){renderBackground(g);super.render(g,x,y,partial);renderTooltip(g,x,y);}
    @Override protected void renderBg(GuiGraphics g,float p,int mx,int my){UiArt.book(g,leftPos,topPos,imageWidth,imageHeight);UiArt.scroll(g,leftPos+half-15,topPos+60,imageHeight-94,offsets[tab],indices().size(),visibleRows);}
    @Override protected void renderLabels(GuiGraphics g,int mx,int my){
        UiArt.text(g,title,20,15,half-40,UiArt.INK);if(tab==0&&menu.culinarian){renderFood(g);return;}UiArt.text(g,Component.translatable("mentor.harvesttrade.balance",menu.balance()),half+16,15,half-32,UiArt.GOLD);var rows=indices();
        for(int line=0;line<visibleRows && offsets[tab]+line<rows.size();line++){int index=rows.get(offsets[tab]+line);var offer=menu.rows.get(index);int y=60+line*32;g.renderItem(icon(offer),23,y+6);UiArt.text(g,name(offer),43,y+5,half-102,UiArt.INK);var cost=money(offer.microcoins());g.drawString(font,cost,half-27-font.width(cost),y+5,UiArt.GOLD,false);var status=tab==1?Component.translatable("mentor.harvesttrade.quantity",offer.quantity()):Component.translatable(menu.rowStatus(index)==2?"mentor.harvesttrade.known":menu.rowStatus(index)==0?"mentor.harvesttrade.unavailable":"mentor.harvesttrade.unread");UiArt.text(g,status,43,y+18,half-65,UiArt.MUTED);}
        int index=selectedRow();if(index<0)return;var offer=menu.rows.get(index);var titleLines=font.split(name(offer),half-36);for(int i=0;i<Math.min(2,titleLines.size());i++)g.drawString(font,titleLines.get(i),half+18,35+i*9,UiArt.INK,false);g.pose().pushPose();g.pose().translate(half+half/2-16,58,0);g.pose().scale(2,2,1);g.renderItem(icon(offer),0,0);g.pose().popPose();
        var description=tab==0 && offer.recipes().size()==1?Component.translatable("book.harvesttrade.flavor."+ResourceLocation.tryParse(offer.recipes().get(0)).getPath()):Component.translatable(offer.description());var lines=font.split(description,half-36);for(int i=0;i<Math.min(4,lines.size());i++)g.drawString(font,lines.get(i),half+18,99+i*9,UiArt.INK,false);UiArt.text(g,Component.translatable("gui.harvesttrade.price",money(offer.microcoins())),half+18,139,half-36,UiArt.GOLD);if(tab==1)UiArt.text(g,Component.translatable("mentor.harvesttrade.quantity",offer.quantity()),half+18,153,half-36,UiArt.MUTED);
        String message=switch(menu.status()){case 1->"mentor.harvesttrade.goods_bought";case 2->"mentor.harvesttrade.poor";case 3->"mentor.harvesttrade.full";case 4->"mentor.harvesttrade.invalid";default->"gui.harvesttrade.mentor_hint";};UiArt.text(g,Component.translatable(message),19,imageHeight-21,half-40,UiArt.MUTED);
    }
    private boolean quoted(int row){var q=menu.foodState;return q!=null&&q.quote()!=0&&q.row()==row&&q.requested()==foodQuantity;}
    private ItemStack foodIcon(int row){var state=menu.foodState;if(state==null||row<0||row>=state.rows().size())return ItemStack.EMPTY;var product=harvesttrade.economy.food.FoodMarket.Product.values()[state.rows().get(row).product()];var item=ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(product.id));return new ItemStack(item==null?Items.BARRIER:item);}
    private void renderFood(GuiGraphics g){
        UiArt.text(g,Component.translatable("mentor.harvesttrade.balance",menu.balance()),half+16,15,half-32,UiArt.GOLD);
        var state=menu.foodState;if(state==null){UiArt.text(g,Component.translatable("foodtrade.harvesttrade.wait"),20,65,imageWidth-40,UiArt.MUTED);return;}
        var rows=indices();for(int line=0;line<visibleRows&&offsets[0]+line<rows.size();line++){int index=rows.get(offsets[0]+line);var row=state.rows().get(index);int y=60+line*32;g.renderItem(foodIcon(index),23,y+6);UiArt.text(g,foodIcon(index).getHoverName(),43,y+4,half-69,UiArt.INK);String quality=harvesttrade.economy.food.FoodMarket.Quality.values()[row.quality()].name();UiArt.text(g,Component.literal(quality+" · "+row.available()),43,y+17,half-65,UiArt.MUTED);}
        UiArt.text(g,Component.translatable("foodtrade.harvesttrade.warehouse",state.total(),money(state.budget())),19,imageHeight-36,half-40,UiArt.MUTED);
        int index=selectedRow();if(index>=0){var row=state.rows().get(index);var icon=foodIcon(index);var lines=font.split(icon.getHoverName(),half-36);for(int i=0;i<Math.min(2,lines.size());i++)g.drawString(font,lines.get(i),half+18,35+i*9,UiArt.INK,false);g.pose().pushPose();g.pose().translate(half+half/2-16,56,0);g.pose().scale(2,2,1);g.renderItem(icon,0,0);g.pose().popPose();
            String quality=harvesttrade.economy.food.FoodMarket.Quality.values()[row.quality()].name();
            UiArt.text(g,Component.translatable("foodtrade.harvesttrade.quality",quality),half+18,91,half-36,UiArt.INK);
            UiArt.text(g,Component.translatable("foodtrade.harvesttrade.available",row.available(),foodQuantity),half+18,103,half-36,UiArt.MUTED);
            UiArt.text(g,Component.translatable("foodtrade.harvesttrade.price",money(row.unitPrice())),half+18,115,half-36,UiArt.GOLD);
            UiArt.text(g,Component.translatable("foodtrade.harvesttrade.accepted",quoted(index)?state.accepted():0),half+18,127,half-36,UiArt.INK);
            UiArt.text(g,Component.translatable("foodtrade.harvesttrade.payment",quoted(index)?money(state.payment()):"—"),half+18,139,half-36,UiArt.GOLD);
        }
        String status=state.status();if(index>=0&&state.rows().get(index).available()==0&&status.equals("ready"))status=state.rows().get(index).untrusted()>0?"unverified":"empty";var message=Component.translatable("foodtrade.harvesttrade.status."+status);var lines=font.split(message,half-36);for(int i=0;i<Math.min(3,lines.size());i++)g.drawString(font,lines.get(i),half+18,imageHeight-39+i*9,UiArt.MUTED,false);
    }
    @Mod.EventBusSubscriber(modid="harvesttrade",value=Dist.CLIENT)public static class Updates{@SubscribeEvent public static void update(harvesttrade.economy.food.FoodTrading.Update event){var p=net.minecraft.client.Minecraft.getInstance().player;var s=event.state;if(p!=null&&p.containerMenu instanceof Mentor.Menu m&&m.containerId==s.container()&&m.token==s.token())m.foodState=s;}}
    @Mod.EventBusSubscriber(modid="harvesttrade",bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)public static class Setup{@SubscribeEvent public static void setup(FMLClientSetupEvent event){event.enqueueWork(()->net.minecraft.client.gui.screens.MenuScreens.register(Mentor.MENU.get(),MentorScreen::new));}}
}
