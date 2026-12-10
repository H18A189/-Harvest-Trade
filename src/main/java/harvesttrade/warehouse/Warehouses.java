package harvesttrade.warehouse;
import harvesttrade.cooking.FoodProvenance;import harvesttrade.currency.TestWalletCurrency;import harvesttrade.economy.*;import harvesttrade.economy.food.*;import harvesttrade.settlements.VillageBuyerSpawner;import harvesttrade.trading.PlayerTradeTransaction;
import java.util.*;import net.minecraft.core.*;import net.minecraft.nbt.*;import net.minecraft.network.chat.*;import net.minecraft.resources.ResourceLocation;import net.minecraft.server.level.*;import net.minecraft.world.*;import net.minecraft.world.entity.player.Player;import net.minecraft.world.inventory.AbstractContainerMenu;import net.minecraft.world.item.*;import net.minecraft.world.level.block.entity.BlockEntity;import net.minecraft.world.phys.BlockHitResult;import net.minecraftforge.event.RegisterCommandsEvent;import net.minecraftforge.event.entity.player.PlayerInteractEvent;import net.minecraftforge.event.level.BlockEvent;import net.minecraftforge.event.server.ServerStoppingEvent;import net.minecraftforge.eventbus.api.*;import net.minecraftforge.fml.ModList;import net.minecraftforge.fml.common.Mod;import net.minecraftforge.registries.ForgeRegistries;
@Mod.EventBusSubscriber(modid="harvesttrade")
public final class Warehouses {
 public static final String INSTANCE="harvesttrade_warehouse_instance",PLACER="harvesttrade_warehouse_placer",MARKER="harvesttrade_warehouse";
 private static final Map<UUID,Pending> pending=new HashMap<>();
 private record Pending(UUID id,BlockEntity table,WarehouseData.Entry entry,List<ItemStack> before,String item,FoodMarket.Quality quality,int requested,int accepted,long payment,int cropStock,int cropBase,FoodMarket.Quote food,long expires){}
 public record View(UUID id,String item,FoodMarket.Quality quality,int requested,int accepted,long payment){}
 public static View view(ServerPlayer p){var q=pending.get(p.getUUID());return q==null?null:new View(q.id,q.item,q.quality,q.requested,q.accepted,q.payment);}
 public static boolean supported(){return ModList.get().getModContainerById("wares").map(m->m.getModInfo().getVersion().toString().equals("1.2.10")).orElse(false);}
 private static boolean table(BlockEntity be){return be instanceof WaresAccess;}
 private static ItemStack doc(BlockEntity be){return ((WaresAccess)be).htInventory().getStackInSlot(0);}
 private static UUID instance(BlockEntity be){return be.getPersistentData().hasUUID(INSTANCE)?be.getPersistentData().getUUID(INSTANCE):null;}
 public static boolean marked(ItemStack stack){return stack.getTag()!=null&&(stack.getTag().contains(MARKER)||stack.getTag().getString("id").startsWith("harvesttrade:"));}
 public static boolean managed(BlockEntity be){if(!table(be))return false;if(be.getPersistentData().contains(INSTANCE)&&be.getPersistentData().getBoolean(MARKER))return true;if(marked(doc(be)))return true;return be.getLevel() instanceof ServerLevel l&&Optional.ofNullable(WarehouseData.get(l).at(be.getBlockPos())).map(e->e.instance().equals(instance(be))).orElse(false);}
 private static WarehouseData.Entry valid(BlockEntity be){
  if(!supported()||!(be.getLevel() instanceof ServerLevel l)||be.isRemoved()||!l.hasChunkAt(be.getBlockPos())||l.getBlockEntity(be.getBlockPos())!=be)return null;
  var e=WarehouseData.get(l).at(be.getBlockPos());var stack=doc(be);if(e==null||!e.instance().equals(instance(be))||stack.getCount()!=1||!FoodProvenance.fingerprint(stack).equals(e.hash()))return null;
  if(!VillageBuyerSpawner.isMarketSite(l,e.desk())||!e.village().equals(VillageBuyerSpawner.villageAt(l,e.desk())))return null;return e;
 }
 private static boolean access(ServerPlayer p,BlockEntity be,WarehouseData.Entry e){return e!=null&&e.owner().equals(p.getUUID())&&!p.hasDisconnected()&&p.isAlive()&&!p.isSpectator()&&p.level()==be.getLevel()&&p.distanceToSqr(Vec3Center.x(be),Vec3Center.y(be),Vec3Center.z(be))<=64;}
 private static final class Vec3Center{static double x(BlockEntity b){return b.getBlockPos().getX()+.5;}static double y(BlockEntity b){return b.getBlockPos().getY()+.5;}static double z(BlockEntity b){return b.getBlockPos().getZ()+.5;}}
 private static void say(ServerPlayer p,String key,Object... values){p.sendSystemMessage(Component.translatable("warehouse.harvesttrade."+key,values));}
 @SubscribeEvent public static void stop(ServerStoppingEvent e){pending.clear();}
 @SubscribeEvent public static void commands(RegisterCommandsEvent e){e.getDispatcher().register(net.minecraft.commands.Commands.literal("htwarehouse").then(net.minecraft.commands.Commands.literal("confirm").then(net.minecraft.commands.Commands.argument("quote",com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c->{var p=c.getSource().getPlayerOrException();return confirm(p,com.mojang.brigadier.arguments.StringArgumentType.getString(c,"quote"))?1:0;}))));}
 @SubscribeEvent public static void placed(BlockEvent.EntityPlaceEvent e){if(e.getLevel() instanceof ServerLevel l&&e.getEntity() instanceof ServerPlayer p&&table(l.getBlockEntity(e.getPos()))){var be=l.getBlockEntity(e.getPos());be.getPersistentData().putUUID(PLACER,p.getUUID());be.getPersistentData().putUUID(INSTANCE,UUID.randomUUID());be.setChanged();}}
 @SubscribeEvent(priority=EventPriority.HIGHEST) public static void interact(PlayerInteractEvent.RightClickBlock e){
  if(e.getHand()!=InteractionHand.MAIN_HAND||!(e.getEntity() instanceof ServerPlayer p))return;var be=e.getLevel().getBlockEntity(e.getPos());if(!table(be))return;
  var entry=WarehouseData.get(p.serverLevel()).at(e.getPos());if(managed(be)&&entry!=null&&!entry.owner().equals(p.getUUID())){say(p,"owner");e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);return;}
  if(p.isShiftKeyDown()&&p.getMainHandItem().is(Items.PAPER)){bind(p,be);e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);}
  else if(managed(be)&&p.isShiftKeyDown()&&p.getMainHandItem().isEmpty()){request(p,be);e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);}
 }
 @SubscribeEvent(priority=EventPriority.HIGHEST) public static void broken(BlockEvent.BreakEvent e){var be=e.getLevel().getBlockEntity(e.getPos());if(!table(be)||!managed(be))return;if(e.getPlayer() instanceof ServerPlayer p){var entry=WarehouseData.get(p.serverLevel()).at(e.getPos());if(entry!=null&&!entry.owner().equals(p.getUUID())){e.setCanceled(true);say(p,"owner");return;}}pending.values().removeIf(q->q.table==be);}
 public static void bind(ServerPlayer p,BlockEntity be){
  if(!supported()||p.hasDisconnected()||!p.isAlive()||p.isSpectator()||p.distanceToSqr(Vec3Center.x(be),Vec3Center.y(be),Vec3Center.z(be))>64)return;
  var l=p.serverLevel();var old=WarehouseData.get(l).at(be.getBlockPos());if(old!=null&&old.instance().equals(instance(be))){say(p,old.owner().equals(p.getUUID())?"bound":"owner");return;}
  var placer=be.getPersistentData();UUID nativeOwner=((WaresAccess)be).htNativeOwner();if(placer.hasUUID(PLACER)&&!placer.getUUID(PLACER).equals(p.getUUID())||!placer.hasUUID(PLACER)&&nativeOwner!=null&&!nativeOwner.equals(net.minecraft.Util.NIL_UUID)&&!nativeOwner.equals(p.getUUID())){say(p,"owner");return;}
  if(!doc(be).isEmpty()||!p.getMainHandItem().is(Items.PAPER)){say(p,"empty_agreement");return;}var desk=VillageBuyerSpawner.marketNear(l,be.getBlockPos(),128);if(desk==null){say(p,"no_market");return;}
  UUID id=UUID.randomUUID(),token=UUID.randomUUID();var item=ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse("wares:delivery_agreement"));var contract=new ItemStack(item);var tag=contract.getOrCreateTag();tag.putString("id","harvesttrade:warehouse");tag.put("requestedItems",new ListTag());tag.put("paymentItems",new ListTag());tag.putInt("experience",0);tag.putLong("expireTimestamp",-1);tag.putUUID(MARKER,id);contract.setHoverName(Component.translatable("warehouse.harvesttrade.agreement"));
  var entry=new WarehouseData.Entry(p.getUUID(),VillageBuyerSpawner.villageAt(l,desk),desk.immutable(),token,id,FoodProvenance.fingerprint(contract));((WaresAccess)be).htInventory().setStackInSlot(0,contract);placer.putUUID(INSTANCE,token);placer.putBoolean(MARKER,true);WarehouseData.get(l).put(be.getBlockPos(),entry);p.getMainHandItem().shrink(1);be.setChanged();say(p,"bound");
 }
 private static List<ItemStack> snapshot(BlockEntity be){var inv=((WaresAccess)be).htInventory();var list=new ArrayList<ItemStack>();for(int i=0;i<inv.getSlots();i++)list.add(inv.getStackInSlot(i).copy());return list;}
 private static boolean same(BlockEntity be,List<ItemStack> before){var inv=((WaresAccess)be).htInventory();if(inv.getSlots()!=before.size())return false;for(int i=0;i<before.size();i++)if(!ItemStack.matches(before.get(i),inv.getStackInSlot(i)))return false;return true;}
 private static TradeOffer crop(String item){return Arrays.stream(TradeOffer.values()).filter(o->String.valueOf(ForgeRegistries.ITEMS.getKey(o.item())).equals(item)).findFirst().orElse(null);}
 public static void request(ServerPlayer p,BlockEntity be){
  pending.remove(p.getUUID());var entry=valid(be);if(!access(p,be,entry)){say(p,"owner_or_market");return;}
  var before=snapshot(be);ItemStack first=ItemStack.EMPTY;for(int i=2;i<8;i++)if(!before.get(i).isEmpty()){first=before.get(i);break;}if(first.isEmpty()){say(p,"empty");return;}
  String item=String.valueOf(ForgeRegistries.ITEMS.getKey(first.getItem()));var crop=crop(item);var product=FoodProvenance.product(first).orElse(null);var proof=FoodProvenance.get(p.serverLevel());var quality=proof.tradeQuality(first).orElse(null);if(crop==null&&(product==null||quality==null||!FoodMarkets.publicTradingEnabled())){say(p,"origin");return;}
  int requested=0;for(int i=2;i<8;i++){var stack=before.get(i);if(stack.is(first.getItem())&&(crop!=null||proof.tradeQuality(stack).orElse(null)==quality)){if(stack.getCount()>stack.getMaxStackSize()){say(p,"origin");return;}requested=Math.addExact(requested,stack.getCount());}}
  int accepted,stock=0,base=0;long pay;FoodMarket.Quote food=null;
  if(crop!=null){var market=VillageMarketData.get(p.serverLevel()).market(p.serverLevel(),entry.desk());if(market==null){say(p,"no_market");return;}stock=market.stock(crop);base=market.basePrice(crop);var q=MarketMath.quoteBatch(base,stock,requested,requested);accepted=q.amount();pay=Math.multiplyExact(q.payment(),10000);}
  else{food=FoodMarkets.get(p.serverLevel()).quote(p.serverLevel(),entry.desk(),product,quality,Math.min(requested,FoodMarket.CAPACITY));accepted=food.accepted();pay=food.paymentMicrocoins();}
  if(accepted<=0){say(p,"full");return;}
  var q=new Pending(UUID.randomUUID(),be,entry,before,item,quality,requested,accepted,pay,stock,base,food,p.serverLevel().getGameTime()+600);pending.put(p.getUUID(),q);
  var confirm=Component.translatable("warehouse.harvesttrade.confirm",accepted,money(pay)).withStyle(s->s.withColor(net.minecraft.ChatFormatting.GREEN).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/htwarehouse confirm "+q.id)).withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,Component.translatable("warehouse.harvesttrade.confirm_hint"))));
  p.sendSystemMessage(Component.translatable("warehouse.harvesttrade.quote",first.getHoverName(),quality==null?"—":quality.name(),requested,accepted,money(pay)).append(" ").append(confirm));
 }
 public static boolean confirm(ServerPlayer p,String id){
  var q=pending.remove(p.getUUID());if(q==null||!q.id.toString().equals(id)){say(p,"stale");return false;}
  var now=valid(q.table);if(!q.entry.equals(now)||!access(p,q.table,now)||p.serverLevel().getGameTime()>q.expires||!same(q.table,q.before)){say(p,"stale");return false;}
  var crop=crop(q.item);boolean sold;
  if(crop!=null){var data=VillageMarketData.get(p.serverLevel());var market=data.market(p.serverLevel(),q.entry.desk());if(market==null||market.stock(crop)!=q.cropStock||market.basePrice(crop)!=q.cropBase){say(p,"stale");return false;}var current=MarketMath.quoteBatch(market.basePrice(crop),market.stock(crop),q.requested,q.requested);if(current.amount()!=q.accepted||Math.multiplyExact(current.payment(),10000)!=q.payment){say(p,"stale");return false;}sold=exchange(p,q);if(sold)data.recordSale(market,crop,q.accepted);}
  else{if(!FoodMarkets.publicTradingEnabled()){say(p,"stale");return false;}sold=FoodMarkets.get(p.serverLevel()).commitDelivery(p.serverLevel(),q.entry.desk(),q.food,q.accepted,(product,quality,amount,payment)->product.id.equals(q.item)&&quality==q.quality&&amount==q.accepted&&payment==q.payment&&exchange(p,q))==FoodMarket.Result.SOLD;}
  say(p,sold?"sold":"stale",q.accepted,money(q.payment));return sold;
 }
 private static boolean exchange(ServerPlayer p,Pending q){
  if(!access(p,q.table,valid(q.table))||!same(q.table,q.before))return false;var inv=((WaresAccess)q.table).htInventory();var after=q.before.stream().map(ItemStack::copy).toList();int left=q.accepted;
  for(int i=2;i<8&&left>0;i++){var stack=after.get(i);if(String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem())).equals(q.item)&&(q.quality==null||FoodProvenance.get(p.serverLevel()).tradeQuality(stack).orElse(null)==q.quality)){int n=Math.min(left,stack.getCount());stack.shrink(n);left-=n;}}if(left!=0)return false;
  var playerBefore=PlayerTradeTransaction.snapshot(p);boolean result=PlayerTradeTransaction.commit(p,playerBefore,playerBefore,()->{if(!new TestWalletCurrency().tryCreditMicrocoins(p,q.payment))return false;for(int i=2;i<8;i++)inv.setStackInSlot(i,after.get(i).copy());q.table.setChanged();return true;});
  if(!result){for(int i=0;i<q.before.size();i++)inv.setStackInSlot(i,q.before.get(i).copy());q.table.setChanged();}return result;
 }
 public static boolean button(Player user,AbstractContainerMenu menu,int button){if(!(user instanceof ServerPlayer p))return false;try{Object value=menu.getClass().getField("blockEntity").get(menu);if(value instanceof BlockEntity be&&managed(be)){if(button==0&&p.containerMenu==menu&&menu.stillValid(p))request(p,be);return true;}}catch(ReflectiveOperationException failure){throw new IllegalStateException("Unsupported Wares menu",failure);}return false;}
 /** Prevent native item-currency bypass for the seven HT purchasing products. */
 public static boolean nativeRestricted(BlockEntity be){try{var agreement=be.getClass().getMethod("getAgreement").invoke(be);var requested=(List<?>)agreement.getClass().getMethod("getRequested").invoke(agreement);var ids=Set.of("minecraft:wheat","minecraft:carrot","minecraft:potato","farmersdelight:egg_sandwich","farmersdelight:mixed_salad","farmersdelight:chicken_sandwich","farmersdelight:beef_stew");for(var req:requested)for(Object value:(List<?>)req.getClass().getMethod("getStacks").invoke(req))if(value instanceof ItemStack stack&&ids.contains(String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem()))))return true;return false;}catch(ReflectiveOperationException failure){throw new IllegalStateException("Unsupported Wares requested item API",failure);}}

 private static String money(long n){return java.math.BigDecimal.valueOf(n,4).stripTrailingZeros().toPlainString();}
 private Warehouses(){}
}
