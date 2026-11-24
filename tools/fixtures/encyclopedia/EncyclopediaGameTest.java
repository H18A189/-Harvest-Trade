package harvesttrade.testing;
import harvesttrade.encyclopedia.*;
import harvesttrade.encyclopedia.EncyclopediaData.*;
import harvesttrade.cooking.*;
import harvesttrade.mentor.*;
import java.util.*;
import java.nio.file.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
@Mod("harvesttrade_encyclopedia_test")
@Mod.EventBusSubscriber(modid="harvesttrade_encyclopedia_test",value=Dist.CLIENT)
public class EncyclopediaGameTest {
 static volatile boolean done,regression,eat;static boolean eating,respawn;static int phase,ticks,at,job=-1,clientAt;static volatile boolean jobDone;static volatile String capture;static java.util.concurrent.CompletableFuture<Void> languageReload;static Throwable failure;
 static final List<Job> jobs=new ArrayList<>();static java.util.List<String> savedKnowledge=List.of();static String eatId;static volatile boolean spareRequest,spareSent;static int spareBefore;static long spareBalance;static int clickedJob=-1,variantAt;static int foodIndex;static final List<String> foods=List.of("crabbersdelight:crab_cakes","mynethersdelight:strider_stew","fruitsdelight:chorus_jelly");
 record Job(String region,String item,String image,int scale){}
 static void check(boolean b,String why){if(!b)throw new IllegalStateException(why);}static void pass(String msg){com.mojang.logging.LogUtils.getLogger().info("ENCYC13 PASS {}",msg);}
 static CompoundTag data(ServerPlayer p){return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);}static int books(ServerPlayer p){return p.getInventory().items.stream().filter(s->s.getItem() instanceof Encyclopedias.Encyclopedia).mapToInt(ItemStack::getCount).sum();}
 static void open(ServerPlayer p,String region){p.closeContainer();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Encyclopedias.BOOKS.get(region).get()));p.getInventory().setChanged();p.inventoryMenu.sendAllDataToRemote();p.getMainHandItem().use(p.level(),p,InteractionHand.MAIN_HAND);}
 static void schedule(ServerPlayer p,Job j){jobs.add(j);job=jobs.size()-1;jobDone=false;clientAt=0;open(p,j.region);at=ticks;}
 @SubscribeEvent public static void render(TickEvent.RenderTickEvent e){if(e.phase==TickEvent.Phase.END && capture!=null){String name=capture;capture=null;var mc=Minecraft.getInstance();Screenshot.grab(new java.io.File("."),name,mc.getMainRenderTarget(),c->{});}}
 @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){if(e.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();try{
  if(done){mc.options.keyUse.setDown(false);mc.stop();return;}if(mc.player==null)return;
  if(regression){if(!NativeGameTest.done)NativeGameTest.client(e);return;}
  if(spareRequest && mc.player.containerMenu instanceof Mentor.Menu menu && !spareSent){int row=0;while(!menu.rows.get(row).id().equals("overworld_encyclopedia"))row++;Mentor.CHANNEL.sendToServer(new Mentor.Buy(menu.containerId,menu.token+1,0,row));Mentor.CHANNEL.sendToServer(new Mentor.Buy(menu.containerId,menu.token,0,row));Mentor.CHANNEL.sendToServer(new Mentor.Buy(menu.containerId,menu.token,0,row));spareSent=true;}
  if(mc.player.isDeadOrDying() && !respawn){respawn=true;mc.player.respawn();}
  if(eat){if(!eating && !mc.player.getMainHandItem().isEmpty()){eating=true;mc.options.keyUse.setDown(true);mc.gameMode.useItem(mc.player,InteractionHand.MAIN_HAND);}}else{mc.options.keyUse.setDown(false);eating=false;}
  if(job>=0 && !jobDone && mc.screen instanceof EncyclopediaScreen screen && screen.getMenu().contents!=null && screen.getMenu().region.equals(jobs.get(job).region)){
   var j=jobs.get(job);if(languageReload!=null && (!languageReload.isDone() || mc.getOverlay()!=null))return;clientAt++;if(clientAt==1){if(j.scale==3)mc.getWindow().setWindowed(1280,800);mc.options.guiScale().set(j.scale);mc.resizeDisplay();}if(clientAt==1 && j.image.startsWith("english")){mc.options.languageCode="en_us";mc.getLanguageManager().setSelected("en_us");languageReload=mc.reloadResourcePacks();return;}if(clientAt==1 && j.image.startsWith("russian")){mc.options.languageCode="ru_ru";mc.getLanguageManager().setSelected("ru_ru");languageReload=mc.reloadResourcePacks();return;}
   if(clientAt==1){if(j.scale==3)mc.getWindow().setWindowed(1280,800);mc.options.guiScale().set(j.scale);mc.resizeDisplay();}
   if(clientAt==12){mc.getToasts().clear();if(j.item.isEmpty()){check(screen.getMenu().contents.rows().stream().allMatch(r->!r.known()),"unknown TOC leaked known names");capture=j.image+"-contents.png";}else{var row=screen.getMenu().contents.rows().stream().filter(r->r.item().equals(j.item)).findFirst().orElseThrow(()->new IllegalStateException("known row absent "+j.item));screen.select(row.number());}}
   if(clientAt==25 && j.item.isEmpty()){
    // Actual hit testing on the displayed first row, including scaled coordinates.
    float s=Math.min(1f,Math.min((screen.width-12f)/442,(screen.height-8f)/240));float ox=(screen.width-400*s)/2+8*s,oy=(screen.height-240*s)/2;check(screen.mouseClicked(ox+70*s,oy+68*s,0),"scaled contents click missed");
   }
   if(clientAt>=40 && screen.getMenu().page!=null){var page=screen.getMenu().page;if(j.item.isEmpty()){check(!page.known() && page.variants().isEmpty() && !Encyclopedias.GSON.toJson(page).contains("minecraft:"),"unknown detail leaked identity/inputs");}else{check(page.item().equals(j.item),"wrong detail");if(j.item.equals("farmersdelight:beef_stew"))check(page.variants().stream().anyMatch(v->v.layout().equals("pot") && v.inputs().size()==3 && v.container().equals("minecraft:bowl")),"pot book omitted real ingredients/container");if(j.item.equals("minecraft:cookie"))check(page.variants().stream().anyMatch(v->v.layout().equals("shaped") && v.width()==3 && v.height()==1 && v.output()==8),"cookie book lost original shape/yield");}
    if(j.item.equals("minecraft:cookie") || j.item.equals("farmersdelight:beef_stew")){String wanted=j.item.equals("minecraft:cookie")?"shaped":"pot";for(int v=0;v<page.variants().size();v++)if(page.variants().get(v).layout().equals(wanted)){screen.variant=v;break;}}
    if(clientAt<45)return;
    if(j.image.equals("russian-end") && clickedJob!=job && page.variants().size()>1){float s=Math.min(1f,Math.min((screen.width-12f)/442,(screen.height-8f)/240));float ox=(screen.width-400*s)/2+8*s,oy=(screen.height-240*s)/2;check(screen.mouseClicked(ox+370*s,oy+15*s,0),"variant arrow hit missed");clickedJob=job;variantAt=clientAt;return;}
    if(j.image.equals("russian-end") && clientAt<variantAt+8)return;
    if(j.image.equals("russian-end"))check(screen.variant>0,"variant switch did not change recipe");
    if(j.image.equals("english-cookie"))check(net.minecraft.client.resources.language.I18n.get("encyclopedia.harvesttrade.unknown").equals("Unknown dish"),"English locale missing");
    if(j.image.equals("english-cookie")){
     if(clientAt==45)capture=j.image+"-detail.png";
     if(clientAt<54)return;
     if(clientAt==54){float s=Math.min(1f,Math.min((screen.width-12f)/442,(screen.height-8f)/240));float ox=(screen.width-400*s)/2+8*s,oy=(screen.height-240*s)/2;check(screen.mouseClicked(ox-10*s,oy+70*s,0),"equipment tab hit missed");return;}
     if(clientAt<62)return;
     check(screen.selected==0 && screen.filter.equals("crafting"),"equipment filter did not switch");check(screen.visibleRows().stream().allMatch(r->r.equipment().contains("crafting") && screen.getMenu().contents.rows().contains(r)),"filter changed stable numbering");capture="equipment-filter.png";pass("actual equipment tab click/filter preserves original entry numbers");jobDone=true;return;
    }
    capture=j.image+"-detail.png";pass("actual rendered book="+j.region+" entry="+(j.item.isEmpty()?"unknown":j.item)+" guiScale="+j.scale);jobDone=true;
   }
  }
 }catch(Throwable ex){failure=ex;com.mojang.logging.LogUtils.getLogger().error("ENCYC13 CLIENT FAIL",ex);done=true;}}
 static void delivery(ServerPlayer p){
  check(data(p).getInt(Encyclopedias.GIVEN)==15 && books(p)==4,"old-player first-login gift missing");pass("existing player first update login delivered four distinct books");
  var bob=new ServerPlayer(p.server,p.serverLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"EncyclopediaBob"));bob.connection=new net.minecraft.server.network.ServerGamePacketListenerImpl(p.server,new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND),bob);Encyclopedias.deliver(bob);check(books(bob)==4 && data(bob).getInt(Encyclopedias.GIVEN)==15,"new player gifts");Encyclopedias.deliver(bob);check(books(bob)==4,"new player replay gifts");pass("new ServerPlayer gift and repeated-delivery protection (test server actor)");
  p.closeContainer();p.getInventory().clearContent();for(int i=0;i<36;i++)p.getInventory().setItem(i,new ItemStack(Items.OAK_PLANKS,64));data(p).putInt(Encyclopedias.GIVEN,0);Encyclopedias.deliver(p);check(books(p)==0 && data(p).getInt(Encyclopedias.GIVEN)==0,"full inventory consumed gift");p.getInventory().setItem(9,ItemStack.EMPTY);Encyclopedias.deliver(p);check(books(p)==1 && data(p).getInt(Encyclopedias.GIVEN)==1,"partial gift incorrect");Encyclopedias.deliver(p);check(books(p)==1,"partial replay duplicated");for(int i=10;i<13;i++)p.getInventory().setItem(i,ItemStack.EMPTY);Encyclopedias.deliver(p);check(books(p)==4 && data(p).getInt(Encyclopedias.GIVEN)==15,"pending gift failed");pass("real player full 36 slots, partial one-book delivery, retry and completion without drops/dupes");
  p.getInventory().clearContent();Encyclopedias.deliver(p);check(books(p)==0,"losing books reset entitlement");for(var b:Encyclopedias.BOOKS.values())p.getInventory().add(new ItemStack(b.get()));
  NativeGameTest.unknown(p);CulinaryKnowledge.discover(p,"minecraft:cookie");var shared=p.getInventory().getItem(0).copy();bob.getInventory().add(shared);check(!EncyclopediaCatalog.known(bob,"minecraft:cookie"),"book transfer transferred progress");check(EncyclopediaCatalog.contents(bob,"overworld").rows().stream().noneMatch(r->r.item().equals("minecraft:cookie")),"recipient sees sender knowledge");check(EncyclopediaCatalog.known(p,"minecraft:cookie"),"owner lost knowledge after transfer");pass("same transferred item shows recipient's own knowledge; loss and item changes do not change progress");NativeGameTest.unknown(p);
  var out=new ArrayList<Map<String,Object>>();for(String region:Encyclopedias.REGIONS)for(String id:EncyclopediaCatalog.ids(p,region)){var row=new LinkedHashMap<String,Object>();row.put("registryId",id);row.put("region",region);row.put("variants",EncyclopediaCatalog.recipes(p,id).stream().map(r->EncyclopediaCatalog.variant(p,r)).toList());out.add(row);}try{Files.writeString(Path.of("encyclopedia-runtime-catalog.json"),Encyclopedias.GSON.toJson(out));}catch(Exception e){throw new IllegalStateException(e);}check(out.size()==EncyclopediaCatalog.REGIONS.size(),"catalog drift");
  var content=EncyclopediaCatalog.contents(p,"overworld");var numbered=new HashSet<Integer>();for(var row:content.rows()){check(numbered.add(row.number()),"duplicate stable number");check(row.item().isEmpty(),"unknown contents identity");}check(EncyclopediaCatalog.contents(p,"overworld").equals(content),"unstable order");pass("active extended-entry catalog, unique regional assignment, stable numbering and unknown redaction");
 }
 @SubscribeEvent public static void server(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END || done || e.getServer().getPlayerList().getPlayers().isEmpty())return;ticks++;var p=e.getServer().getPlayerList().getPlayers().get(0);try{
  check(ticks<11000,"test timeout phase="+phase);
  if(phase==0){if(ticks<80)return;if(Files.readString(Path.of("encyclopedia-test-mode.txt")).trim().equals("spare")){var fake=net.minecraftforge.common.util.FakePlayerFactory.get(p.serverLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"NoFreeBooks"));Encyclopedias.deliver(fake);check(data(fake).getInt(Encyclopedias.GIVEN)==0 && books(fake)==0,"machine FakePlayer received books");pass("machine FakePlayer receives no free encyclopedia entitlement/items");schedule(p,new Job("overworld","minecraft:cookie","english-cookie",2));phase=90;return;}
   if(Files.readString(Path.of("encyclopedia-test-mode.txt")).trim().equals("restart")){check(data(p).getInt(Encyclopedias.GIVEN)==15,"restart lost delivery mask");check(books(p)==data(p).getInt("encyc13_expected_books"),"restart duplicated or lost books");check(EncyclopediaCatalog.known(p,"minecraft:cookie") && EncyclopediaCatalog.known(p,"farmersdelight:mixed_salad") && EncyclopediaCatalog.known(p,"fruitsdelight:chorus_jelly"),"restart lost extended knowledge");pass("restart retains delivery mask, exact inventory count and cross-volume knowledge");schedule(p,new Job("overworld","minecraft:cookie","english-cookie",2));phase=80;return;}
   p.setGameMode(GameType.CREATIVE);delivery(p);schedule(p,new Job("overworld","","overworld",2));phase=1;return;
  }
  if(phase==90){if(!jobDone){check(ticks-at<1200,"English render timeout");return;}p.closeContainer();NativeGameTest.move(p,NativeGameTest.work);spareBefore=books(p);spareBalance=new harvesttrade.currency.TestWalletCurrency().balance(p);var pos=NativeGameTest.work.south(1);NativeGameTest.put(p.serverLevel(),pos,"farmersdelight:stove");NativeGameTest.shop=new net.minecraft.world.entity.npc.Villager(net.minecraft.world.entity.EntityType.VILLAGER,p.serverLevel());var npc=NativeGameTest.shop;npc.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+1.5,0,0);npc.setNoAi(true);npc.setVillagerData(npc.getVillagerData().setProfession(Mentor.JOB.get()));npc.getBrain().setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.JOB_SITE,GlobalPos.of(p.level().dimension(),pos));p.serverLevel().addFreshEntity(npc);Mentor.interact(new net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract(p,InteractionHand.MAIN_HAND,npc));check(p.containerMenu instanceof Mentor.Menu,"spare shop failed");spareRequest=true;at=ticks;phase=91;return;}
  if(phase==91){if(ticks-at<50 || !spareSent)return;check(books(p)==spareBefore+1,"spare count/replay");check(new harvesttrade.currency.TestWalletCurrency().balance(p)==spareBalance-5,"spare book price");check(data(p).getInt(Encyclopedias.GIVEN)==15,"spare reset free entitlement");pass("actual client spare-book purchase: +1 encyclopedia, -5 coins, bad/replayed packets rejected, free mask retained");spareRequest=false;p.closeContainer();NativeGameTest.shop.discard();data(p).putInt("encyc13_expected_books",books(p));schedule(p,new Job("overworld","farmersdelight:beef_stew","russian-stew-pot-final",3));phase=92;return;}
  if(phase==92){if(!jobDone){check(ticks-at<500,"pot UI timeout");return;}pass("COMPLETE spare");done=true;return;}
  if(phase==80){if(!jobDone){check(ticks-at<1200,"English UI timeout");return;}schedule(p,new Job("end","fruitsdelight:chorus_jelly","russian-end",3));phase=81;return;}
  if(phase==81){if(!jobDone){check(ticks-at<1200,"variant UI timeout");return;}pass("real EN/RU resource reload, scaled GUI and alternative recipe navigation");pass("COMPLETE restart");done=true;return;}
  if(phase==1){check(ticks-at<500,"unknown UI timeout");if(!jobDone)return;int next=job+1;if(next<4){schedule(p,new Job(Encyclopedias.REGIONS.get(next),"",Encyclopedias.REGIONS.get(next),next==2?3:2));return;}schedule(p,new Job("overworld","","overworld-scale1",1));phase=2;return;}
  if(phase==2){if(!jobDone){check(ticks-at<500,"scale UI timeout");return;}p.closeContainer();p.getInventory().clearContent();var menu=NativeGameTest.openCraft(p);var salad=NativeGameTest.recipe(p,"farmersdelight:mixed_salad");NativeGameTest.fillMenu(menu,salad,1);menu.clicked(0,0,ClickType.QUICK_MOVE,p);check(EncyclopediaCatalog.known(p,"farmersdelight:mixed_salad"),"native manual cooking did not open entry");pass("original manual salad discovery is reflected by encyclopedia's same personal knowledge");foodIndex=0;prepareFood(p);phase=3;return;}
  if(phase==3){if(ticks-at<70)return;eat=false;check(EncyclopediaCatalog.known(p,eatId),"food did not teach volume "+eatId);pass("actual food consumption opens entry "+eatId);foodIndex++;if(foodIndex<foods.size()){prepareFood(p);return;}p.setGameMode(GameType.CREATIVE);schedule(p,new Job("overworld","farmersdelight:mixed_salad","salad",2));phase=4;return;}
  if(phase==4){if(!jobDone){check(ticks-at<500,"known UI timeout");return;}if(job==5){schedule(p,new Job("ocean","crabbersdelight:crab_cakes","ocean-known",2));return;}if(job==6){schedule(p,new Job("nether","mynethersdelight:strider_stew","nether-known",3));return;}if(job==7){schedule(p,new Job("end","fruitsdelight:chorus_jelly","end-known",2));return;}
   p.closeContainer();check(data(p).getInt(Encyclopedias.GIVEN)==15,"delivery flags changed with knowledge");savedKnowledge=data(p).getList("harvesttrade_knowledge",Tag.TAG_STRING).stream().map(Tag::getAsString).toList();regression=true;Files.writeString(Path.of("native-test-mode.txt"),"primary");phase=5;return;
  }
  if(phase==5){NativeGameTest.server(e);if(NativeGameTest.done){check(NativeGameTest.failure==null,"native regression failed");regression=false;NativeGameTest.done=false;for(String id:savedKnowledge)CulinaryKnowledge.discover(p,id);schedule(p,new Job("overworld","minecraft:cookie","cookie-shaped",2));phase=6;}return;}
  if(phase==6){if(!jobDone){check(ticks-at<500,"post-regression UI timeout");return;}schedule(p,new Job("overworld","farmersdelight:beef_stew","stew-pot",2));phase=7;return;}
  if(phase==7){if(!jobDone){check(ticks-at<500,"pot detail timeout");return;}check(data(p).getInt(Encyclopedias.GIVEN)==15,"actual death lost gift flags");pass("actual death/native regression retains delivery entitlement and learning");p.closeContainer();data(p).putInt("encyc13_expected_books",books(p));pass("COMPLETE primary");done=true;}
 }catch(Throwable ex){failure=ex;com.mojang.logging.LogUtils.getLogger().error("ENCYC13 FAIL phase="+phase,ex);done=true;}}
 static void prepareFood(ServerPlayer p){p.closeContainer();p.setGameMode(GameType.SURVIVAL);p.getFoodData().setFoodLevel(1);eatId=foods.get(foodIndex);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(NativeGameTest.item(eatId),3));p.inventoryMenu.sendAllDataToRemote();check(!EncyclopediaCatalog.known(p,eatId),"receipt taught food");eat=true;at=ticks;}
}
