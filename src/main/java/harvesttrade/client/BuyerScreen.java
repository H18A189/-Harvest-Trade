package harvesttrade.client;

import harvesttrade.economy.TradeOffer;
import harvesttrade.trading.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class BuyerScreen extends AbstractContainerScreen<BuyerMenu>{
    public TradeOffer selected=TradeOffer.WHEAT;
    private UiButton sell;private int half;
    public BuyerScreen(BuyerMenu menu,Inventory inventory,Component title){super(menu,inventory,title);imageWidth=384;imageHeight=238;}
    @Override protected void init(){imageWidth=Math.min(384,width-8);imageHeight=Math.min(238,height-4);half=imageWidth/2;super.init();
        for(var offer:TradeOffer.values()){var row=addRenderableWidget(new UiButton(leftPos+18,topPos+50+offer.id()*45,half-36,39,Component.empty(),b->{selected=offer;rebuildWidgets();}));row.paperEntry=true;row.chosen=offer==selected;}
        sell=addRenderableWidget(new UiButton(leftPos+half+18,topPos+imageHeight-46,half-36,25,Component.translatable("gui.harvesttrade.sell"),b->BuyerProtocol.CHANNEL.sendToServer(new BuyerProtocol.Sell(menu.containerId,menu.token,menu.nextSequence++,selected.id(),Screen.hasShiftDown()))));
    }
    @Override protected void containerTick(){super.containerTick();boolean stack=Screen.hasShiftDown();sell.active=menu.previewCount(selected,stack)>0;sell.setMessage(Component.translatable(stack?"gui.harvesttrade.sell_stack":"gui.harvesttrade.sell"));}
    @Override public void render(GuiGraphics g,int x,int y,float partial){renderBackground(g);super.render(g,x,y,partial);renderTooltip(g,x,y);if(x>=leftPos+half+18 && x<leftPos+imageWidth-18 && y>=topPos+imageHeight-47 && y<topPos+imageHeight-20)g.renderTooltip(font,Component.translatable("gui.harvesttrade.sell_controls"),x,y);}
    @Override protected void renderBg(GuiGraphics g,float p,int mx,int my){UiArt.book(g,leftPos,topPos,imageWidth,imageHeight);}
    @Override protected void renderLabels(GuiGraphics g,int mx,int my){
        UiArt.text(g,title,20,17,half-40,UiArt.INK);UiArt.text(g,Component.translatable("mentor.harvesttrade.balance",menu.balanceText()),half+16,17,half-32,UiArt.GOLD);
        for(var offer:TradeOffer.values()){int y=50+offer.id()*45;g.renderItem(offer.item().getDefaultInstance(),24,y+9);UiArt.text(g,offer.item().getDefaultInstance().getHoverName(),45,y+7,half-68,UiArt.INK);UiArt.text(g,Component.translatable("gui.harvesttrade.unit_price",menu.price(offer)),45,y+21,half-68,UiArt.MUTED);}
        var icon=selected.item().getDefaultInstance();UiArt.text(g,icon.getHoverName(),half+18,43,half-36,UiArt.INK);g.pose().pushPose();g.pose().translate(half+half/2-16,59,0);g.pose().scale(2,2,1);g.renderItem(icon,0,0);g.pose().popPose();
        UiArt.text(g,Component.translatable("gui.harvesttrade.market_stock",menu.marketStock(selected)),half+18,103,half-36,UiArt.MUTED);UiArt.text(g,Component.translatable("gui.harvesttrade.your_stock",menu.count(selected)),half+18,116,half-36,UiArt.MUTED);
        String key=switch(menu.demand(selected)){case 0->"high";case 1->"normal";case 2->"low";default->"none";};UiArt.text(g,Component.translatable("screen.harvesttrade.buyer.demand."+key),half+18,132,half-65,UiArt.GREEN);UiArt.icon(g,"demand_"+key,half+half-49,131,25,7);
        boolean stack=Screen.hasShiftDown();UiArt.text(g,Component.translatable("gui.harvesttrade.sale_quote",menu.previewCount(selected,stack),menu.previewPayment(selected,stack)),half+18,151,half-36,UiArt.GOLD);
        var help=font.split(Component.translatable("gui.harvesttrade.sell_controls"),half-40);for(int i=0;i<Math.min(2,help.size());i++)g.drawString(font,help.get(i),20,imageHeight-48+i*9,UiArt.MUTED,false);
        String message=switch(menu.lastResult()){case SOLD->"screen.harvesttrade.buyer.sold";case NO_ITEM->"screen.harvesttrade.buyer.no_item";case NO_DEMAND->"screen.harvesttrade.buyer.no_demand";case PAYMENT_FAILED->"screen.harvesttrade.buyer.payment_failed";default->"screen.harvesttrade.buyer.dynamic_prices";};UiArt.text(g,Component.translatable(message),20,imageHeight-23,half-40,UiArt.MUTED);
    }
}
