package harvesttrade.encyclopedia;
import static harvesttrade.encyclopedia.EncyclopediaData.*;
import com.google.gson.Gson;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.*;
@Mod.EventBusSubscriber(modid="harvesttrade")
public final class Encyclopedias {
 public static final List<String> REGIONS=List.of("overworld","ocean","nether","end");
 public static final String GIVEN="harvesttrade_encyclopedias_given";
 public static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,"harvesttrade");
 public static final Map<String,RegistryObject<Item>> BOOKS=new LinkedHashMap<>();
 static{for(String region:REGIONS)BOOKS.put(region,ITEMS.register(region+"_encyclopedia",()->new Encyclopedia(region)));}
 public static final DeferredRegister<MenuType<?>> MENUS=DeferredRegister.create(ForgeRegistries.MENU_TYPES,"harvesttrade");
 public static final RegistryObject<MenuType<Menu>> MENU=MENUS.register("encyclopedia",()->IForgeMenuType.create(Menu::new));
 public static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(new ResourceLocation("harvesttrade","encyclopedia"),()->"1","1"::equals,"1"::equals);
 public static final Gson GSON=new Gson();
 public record Request(int container,long token,int number){static void write(Request p,FriendlyByteBuf b){b.writeInt(p.container);b.writeLong(p.token);b.writeInt(p.number);}static Request read(FriendlyByteBuf b){return new Request(b.readInt(),b.readLong(),b.readInt());}}
 public record Data(int container,long token,boolean contents,String json){static void write(Data p,FriendlyByteBuf b){b.writeInt(p.container);b.writeLong(p.token);b.writeBoolean(p.contents);b.writeUtf(p.json,524288);}static Data read(FriendlyByteBuf b){return new Data(b.readInt(),b.readLong(),b.readBoolean(),b.readUtf(524288));}}
 public static final class Received extends Event {public final Data data;Received(Data data){this.data=data;}}
 public static void register(IEventBus bus){ITEMS.register(bus);MENUS.register(bus);bus.addListener(Encyclopedias::creative);
  CHANNEL.registerMessage(0,Request.class,Request::write,Request::read,(packet,c)->{var ctx=c.get();ctx.enqueueWork(()->{var p=ctx.getSender();if(p!=null && p.containerMenu instanceof Menu m && m.containerId==packet.container && m.token==packet.token && m.stillValid(p))m.request(p,packet.number);});ctx.setPacketHandled(true);},Optional.of(NetworkDirection.PLAY_TO_SERVER));
  CHANNEL.registerMessage(1,Data.class,Data::write,Data::read,(packet,c)->{var ctx=c.get();ctx.enqueueWork(()->MinecraftForge.EVENT_BUS.post(new Received(packet)));ctx.setPacketHandled(true);},Optional.of(NetworkDirection.PLAY_TO_CLIENT));
 }
 static void creative(BuildCreativeModeTabContentsEvent e){if(e.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES)BOOKS.values().forEach(b->e.accept(b.get()));}
 public static void open(ServerPlayer p,String region){if(!REGIONS.contains(region))return;long token=p.getRandom().nextLong();NetworkHooks.openScreen(p,new SimpleMenuProvider((id,inv,user)->new Menu(id,inv,region,token),Component.translatable("item.harvesttrade."+region+"_encyclopedia")),b->{b.writeUtf(region,16);b.writeLong(token);});((Menu)p.containerMenu).request(p,0);}
 public static final class Encyclopedia extends Item {public final String region;Encyclopedia(String region){super(new Properties().stacksTo(1));this.region=region;}@Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand){if(p instanceof ServerPlayer sp && !(sp instanceof net.minecraftforge.common.util.FakePlayer))open(sp,region);return InteractionResultHolder.sidedSuccess(p.getItemInHand(hand),level.isClientSide);}}
 public static final class Menu extends AbstractContainerMenu {
  public final String region;public final long token;private final Player owner;private long requestedAt=Long.MIN_VALUE/2;
  public Contents contents;public Page page;
  Menu(int id,Inventory inv,FriendlyByteBuf b){this(id,inv,b.readUtf(16),b.readLong());}
  Menu(int id,Inventory inv,String region,long token){super(MENU.get(),id);if(!REGIONS.contains(region))throw new IllegalArgumentException("Invalid region");this.owner=inv.player;this.region=region;this.token=token;}
  @Override public boolean stillValid(Player p){return p==owner && p.isAlive() && (p.level().isClientSide || (p.getInventory().items.stream().anyMatch(s->s.is(BOOKS.get(region).get())) || p.getOffhandItem().is(BOOKS.get(region).get())));}
  @Override public ItemStack quickMoveStack(Player p,int slot){return ItemStack.EMPTY;}
  public void request(ServerPlayer p,int number){if(number<0 || number>EncyclopediaCatalog.ids(p,region).size())return;long now=p.serverLevel().getGameTime();if(now-requestedAt<2)return;requestedAt=now;Object view=number==0?EncyclopediaCatalog.contents(p,region):EncyclopediaCatalog.page(p,region,number);if(view!=null)CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new Data(containerId,token,number==0,GSON.toJson(view)));}
 }
 /** One player-save record contains inventory and delivery mask, including partial delivery. */
 public static void deliver(ServerPlayer p){if(p instanceof net.minecraftforge.common.util.FakePlayer || !p.isAlive() || p.isSpectator() || p.hasDisconnected())return;var d=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);int mask=d.getInt(GIVEN)&15;if(mask==15)return;
  for(int i=0;i<4;i++)if((mask&(1<<i))==0){var before=harvesttrade.trading.PlayerTradeTransaction.snapshot(p);var after=harvesttrade.trading.PlayerTradeTransaction.insert(p,before,new ItemStack(BOOKS.get(REGIONS.get(i)).get()),1);if(after==null)break;if(!harvesttrade.trading.PlayerTradeTransaction.commit(p,before,after,()->true))break;mask|=1<<i;d=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);d.putInt(GIVEN,mask);p.getPersistentData().put(Player.PERSISTED_NBT_TAG,d);}
 }
 @SubscribeEvent public static void reload(net.minecraftforge.event.OnDatapackSyncEvent e){if(e.getPlayer()==null)EncyclopediaCatalog.invalidate();}
 @SubscribeEvent public static void stopped(net.minecraftforge.event.server.ServerStoppedEvent e){EncyclopediaCatalog.invalidate();}
 @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e){if(e.getEntity() instanceof ServerPlayer p)deliver(p);}
 @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){if(e.phase==TickEvent.Phase.END && e.player instanceof ServerPlayer p && p.tickCount%40==0)deliver(p);}
 @SubscribeEvent public static void clone(PlayerEvent.Clone e){var old=e.getOriginal().getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);if(old.contains(GIVEN)){var d=e.getEntity().getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);d.putInt(GIVEN,old.getInt(GIVEN));e.getEntity().getPersistentData().put(Player.PERSISTED_NBT_TAG,d);}}
 private Encyclopedias(){}
}
