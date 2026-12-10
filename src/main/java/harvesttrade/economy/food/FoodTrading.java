package harvesttrade.economy.food;

import com.google.gson.*;
import harvesttrade.cooking.FoodProvenance;
import harvesttrade.mentor.Mentor;
import harvesttrade.trading.PlayerTradeTransaction;
import java.nio.file.*;
import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.*;

/** Server-owned, single-use quotations. No item NBT or client price enters valuation. */
public final class FoodTrading {
    public record Config(int schema, boolean enabled) { }
    private static Config config = new Config(1, false);
    public static boolean enabled() { return config.enabled(); }
    public static void load() {
        try {
            var file=FMLPaths.CONFIGDIR.get().resolve("harvesttrade-food-trading.json");
            var gson=new GsonBuilder().setPrettyPrinting().create();
            if(!Files.exists(file)) Files.writeString(file,gson.toJson(new Config(1,false)));
            config=gson.fromJson(Files.readString(file),Config.class);
            if(config==null || config.schema()!=1) throw new IllegalArgumentException("Unsupported food trading config");
        } catch(Exception failure) { throw new IllegalStateException("Fix harvesttrade-food-trading.json",failure); }
    }
    public record Request(int container,long token,int sequence,int row,int requested) {
        static void write(Request p,FriendlyByteBuf b){b.writeInt(p.container);b.writeLong(p.token);b.writeInt(p.sequence);b.writeInt(p.row);b.writeInt(p.requested);}
        static Request read(FriendlyByteBuf b){return new Request(b.readInt(),b.readLong(),b.readInt(),b.readInt(),b.readInt());}
    }
    public record Confirm(int container,long token,int sequence,long quote,int amount,long payment) {
        static void write(Confirm p,FriendlyByteBuf b){b.writeInt(p.container);b.writeLong(p.token);b.writeInt(p.sequence);b.writeLong(p.quote);b.writeInt(p.amount);b.writeLong(p.payment);}
        static Confirm read(FriendlyByteBuf b){return new Confirm(b.readInt(),b.readLong(),b.readInt(),b.readLong(),b.readInt(),b.readLong());}
    }
    public record Row(int product,int quality,int available,int untrusted,int stock,long unitPrice) { }
    public record State(int container,long token,List<Row> rows,long budget,int total,long revision,String status,
                        long quote,int row,int requested,int accepted,long payment) {
        static void write(State p,FriendlyByteBuf b){b.writeInt(p.container);b.writeLong(p.token);b.writeUtf(new Gson().toJson(p),30000);}
        static State read(FriendlyByteBuf b){int id=b.readInt();long token=b.readLong();State s=new Gson().fromJson(b.readUtf(30000),State.class);if(s.container!=id||s.token!=token||s.rows.size()>20)throw new IllegalArgumentException("Bad food state");return s;}
    }
    public static final class Update extends Event { public final State state; Update(State s){state=s;} }
    public static void register(){
        Mentor.CHANNEL.registerMessage(10,Request.class,Request::write,Request::read,(p,c)->{var ctx=c.get();ctx.enqueueWork(()->{var user=ctx.getSender();if(user!=null&&user.containerMenu instanceof Mentor.Menu m&&m.food!=null&&m.authorize(user,p.container,p.token,p.sequence))m.food.request(p.row,p.requested);});ctx.setPacketHandled(true);},Optional.of(NetworkDirection.PLAY_TO_SERVER));
        Mentor.CHANNEL.registerMessage(11,Confirm.class,Confirm::write,Confirm::read,(p,c)->{var ctx=c.get();ctx.enqueueWork(()->{var user=ctx.getSender();if(user!=null&&user.containerMenu instanceof Mentor.Menu m&&m.food!=null&&m.authorize(user,p.container,p.token,p.sequence))m.food.confirm(p);});ctx.setPacketHandled(true);},Optional.of(NetworkDirection.PLAY_TO_SERVER));
        Mentor.CHANNEL.registerMessage(12,State.class,State::write,State::read,(p,c)->{var ctx=c.get();ctx.enqueueWork(()->MinecraftForge.EVENT_BUS.post(new Update(p)));ctx.setPacketHandled(true);},Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    private record Pending(long id,FoodMarket.Quote quote,int row,int requested,List<ItemStack> inventory,long expires) { }
    public static final class Session {
        private final Mentor.Menu menu;
        private final ServerPlayer player;
        private Pending pending;
        private String status="ready";
        private long lastRequest=Long.MIN_VALUE, lastSent=Long.MIN_VALUE;
        public Session(Mentor.Menu menu,ServerPlayer player){this.menu=menu;this.player=player;}
        public void close(){pending=null;}
        private boolean inventoryMatches(List<ItemStack> before){var now=player.getInventory().items;for(int i=0;i<36;i++)if(!ItemStack.matches(before.get(i),now.get(i)))return false;return true;}
        private boolean access(){return enabled() && menu.foodAccess(player,menu.foodDesk());}
        public void request(int row,int requested){
            pending=null;
            if(!access()){status=enabled()?"no_market":"disabled";refresh(true);return;}
            long now=player.serverLevel().getGameTime();
            if(now==lastRequest){status="rate";refresh(true);return;}lastRequest=now;
            if(row<0||row>=20||requested<1||requested>256){status="invalid";refresh(true);return;}
            var product=FoodMarket.Product.values()[row/5];var quality=FoodMarket.Quality.values()[row%5];
            int available=available(product,quality);
            if(available==0){status="unverified";refresh(true);return;}
            var quote=FoodMarkets.get(player.serverLevel()).quote(player.serverLevel(),menu.foodDesk(),product,quality,Math.min(requested,available));
            if(quote.accepted()==0){var state=FoodMarkets.get(player.serverLevel()).snapshot(player.serverLevel(),menu.foodDesk());status=state.stock().values().stream().mapToInt(Integer::intValue).sum()>=256?"capacity":"budget";refresh(true);return;}
            long id;do{id=player.getRandom().nextLong();}while(id==0);
            pending=new Pending(id,quote,row,requested,PlayerTradeTransaction.snapshot(player),now+600);
            status=quote.accepted()<requested?"partial":"quoted";refresh(true);
        }
        private int available(FoodMarket.Product product,FoodMarket.Quality quality){int n=0;var proof=FoodProvenance.get(player.serverLevel());for(var stack:player.getInventory().items)if(FoodProvenance.product(stack).orElse(null)==product&&proof.tradeQuality(stack).orElse(null)==quality)n+=stack.getCount();return n;}
        public void confirm(Confirm packet){
            var p=pending;pending=null; // consume before every outcome, including malformed confirmations
            if(p==null||packet.quote!=p.id){status="stale";refresh(true);return;}
            if(!access()){status="no_market";refresh(true);return;}
            if(packet.amount!=p.quote.accepted()||packet.payment!=p.quote.paymentMicrocoins()){status="invalid";refresh(true);return;}
            if(player.serverLevel().getGameTime()>p.expires||!inventoryMatches(p.inventory)){status="inventory";refresh(true);return;}
            var result=FoodMarkets.get(player.serverLevel()).commitVerified(player.serverLevel(),menu.foodDesk(),p.quote,packet.amount,player);
            status=switch(result){case SOLD->"sold";case STALE_QUOTE->"stale";case CONFIRM_QUANTITY->"invalid";case NO_DEMAND_OR_BUDGET->"budget";case ACCOUNT_REJECTED->"account";};
            refresh(true);menu.broadcastChanges();
        }
        public void refresh(boolean force){
            long now=player.serverLevel().getGameTime();if(!force&&lastSent!=Long.MIN_VALUE&&now-lastSent<20)return;lastSent=now;
            var rows=new ArrayList<Row>();long budget=0,revision=-1;int total=0;
            if(access()){
                var state=FoodMarkets.get(player.serverLevel()).snapshot(player.serverLevel(),menu.foodDesk());budget=state.budget();revision=state.revision();total=state.stock().values().stream().mapToInt(Integer::intValue).sum();
                if(pending!=null&&(pending.quote.revision()!=revision||now>pending.expires||!inventoryMatches(pending.inventory))){pending=null;status="stale";}
                var proof=FoodProvenance.get(player.serverLevel());
                for(var product:FoodMarket.Product.values()){
                    int untrusted=0;for(var stack:player.getInventory().items)if(FoodProvenance.product(stack).orElse(null)==product&&proof.tradeQuality(stack).isEmpty())untrusted+=stack.getCount();
                    for(var quality:FoodMarket.Quality.values())rows.add(new Row(product.ordinal(),quality.ordinal(),available(product,quality),untrusted,state.stock().getOrDefault(product,0),FoodMarket.price(product,quality,state.stock().getOrDefault(product,0))));
                }
            }else{pending=null;status=enabled()?"no_market":"disabled";}
            var p=pending;
            Mentor.CHANNEL.send(PacketDistributor.PLAYER.with(()->player),new State(menu.containerId,menu.token,List.copyOf(rows),budget,total,revision,status,p==null?0:p.id,p==null?-1:p.row,p==null?0:p.requested,p==null?0:p.quote.accepted(),p==null?0:p.quote.paymentMicrocoins()));
        }
    }
    private FoodTrading() { }
}
