package harvesttrade.trading;

import harvesttrade.economy.*;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkHooks;

public final class BuyerMenu extends AbstractContainerMenu {
    public final long token;
    public int nextSequence;
    private int expected;
    private final Player owner;
    private final Predicate<Player> tradeAccess;
    private final BlockPos desk;
    private final ContainerData data=new SimpleContainerData(51);
    public BuyerMenu(int id,Inventory inventory){this(id,inventory,BlockPos.ZERO,player->false,0);}
    public BuyerMenu(int id,Inventory inventory,FriendlyByteBuf buf){this(id,inventory,BlockPos.ZERO,player->false,buf.readLong());}
    BuyerMenu(int id,Inventory inventory,BlockPos desk,Predicate<Player> access,long token){super(TradingRegistry.BUYER_MENU.get(),id);owner=inventory.player;this.desk=desk.immutable();this.tradeAccess=access;this.token=token;addDataSlots(data);refresh();}
    public static void open(ServerPlayer player,BlockPos desk,Predicate<Player> access,Component title){long token=player.getRandom().nextLong();NetworkHooks.openScreen(player,new SimpleMenuProvider((id,inventory,p)->new BuyerMenu(id,inventory,desk,access,token),title),buf->buf.writeLong(token));}
    @Override public boolean stillValid(Player player){return player==owner && (player.level().isClientSide || player.isAlive() && !player.isSpectator() && tradeAccess.test(player));}
    @Override public ItemStack quickMoveStack(Player player,int index){return ItemStack.EMPTY;}
    @Override public boolean clickMenuButton(Player player,int id){return false;}
    public void sell(ServerPlayer player,BuyerProtocol.Sell packet){
        if(!player.server.isSameThread())throw new IllegalStateException("Sales require server thread");
        if(player.containerMenu!=this || packet.container()!=containerId || packet.token()!=token || packet.sequence()!=expected || expected==Integer.MAX_VALUE || !stillValid(player))return;
        var offer=TradeOffer.byId(packet.offer());if(offer==null)return;expected++;
        int requested=packet.stack()?offer.item().getDefaultInstance().getMaxStackSize():1;
        var sold=TradeService.sell(player,desk,offer,requested);data.set(4,(switch(sold.result()){case SOLD->SaleStatus.SOLD;case NO_ITEM->SaleStatus.NO_ITEM;case NO_DEMAND->SaleStatus.NO_DEMAND;case PAYMENT_FAILED->SaleStatus.PAYMENT_FAILED;}).ordinal());
        if(sold.result()==TradeService.Result.SOLD)player.inventoryMenu.broadcastChanges();broadcastChanges();
    }
    @Override public void broadcastChanges(){refresh();super.broadcastChanges();}
    public long balance(){return read(0,4);}
    public String balanceText(){return balance()+String.format(java.util.Locale.ROOT,".%04d",data.get(20)&65535);}
    public int price(TradeOffer offer){return (int)read(5+offer.id()*2,2);}
    public int count(TradeOffer offer){return data.get(11+offer.id());}
    public boolean hasStock(TradeOffer offer){return count(offer)>0;}
    public int demand(TradeOffer offer){return data.get(14+offer.id());}
    public int marketStock(TradeOffer offer){return data.get(17+offer.id());}
    private int previewOffset(TradeOffer offer,boolean stack){return 21+(offer.id()*2+(stack?1:0))*5;}
    public int previewCount(TradeOffer offer,boolean stack){return data.get(previewOffset(offer,stack));}
    public long previewPayment(TradeOffer offer,boolean stack){return read(previewOffset(offer,stack)+1,4);}
    public SaleStatus lastResult(){return SaleStatus.values()[data.get(4)];}
    private void refresh(){
        if(!(owner instanceof ServerPlayer player))return;write(0,4,TradeService.balance(player));data.set(20,player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getInt("harvesttrade_wallet_remainder"));
        var market=TradeService.market(player,desk);
        for(var offer:TradeOffer.values()){
            int count=TradeService.countStock(player,offer);write(5+offer.id()*2,2,market==null?0:market.price(offer));data.set(11+offer.id(),count);data.set(14+offer.id(),market==null?3:market.demand(offer));data.set(17+offer.id(),market==null?0:market.stock(offer));
            for(boolean stack:new boolean[]{false,true}){var quote=market==null?new MarketMath.Batch(0,0):MarketMath.quoteBatch(market.basePrice(offer),market.stock(offer),stack?offer.item().getDefaultInstance().getMaxStackSize():1,count);int at=previewOffset(offer,stack);data.set(at,quote.amount());write(at+1,4,quote.payment());}
        }
    }
    private void write(int offset,int count,long value){for(int i=0;i<count;i++)data.set(offset+i,(short)(value>>>(i*16)));}
    private long read(int offset,int count){long value=0;for(int i=0;i<count;i++)value|=(data.get(offset+i)&65535L)<<(i*16);return value;}
    public enum SaleStatus {NONE,SOLD,NO_ITEM,NO_DEMAND,PAYMENT_FAILED}
}
