package harvesttrade.uireview;

import harvesttrade.encyclopedia.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Isolated integrated-server fixture. Replaces only the COPY's inventory. */
@Mod("harvesttrade_ui_review")
@Mod.EventBusSubscriber(modid="harvesttrade_ui_review",value=Dist.CLIENT)
public final class UiReviewProbe {
 static volatile int next; static volatile boolean shown,finished,failed;
 static int frame,serverTick; static String capture;
 static final List<Map<String,Object>> results=new ArrayList<>();
 static final List<String> V=Encyclopedias.REGIONS;
 static void require(boolean b,String m){if(!b)throw new IllegalStateException(m);}
 static void save() throws Exception {Files.writeString(Path.of("ui-review-results.json"),Encyclopedias.GSON.toJson(Map.of("status",failed?"FAIL":"PASS","captures",results,"scope","real rendering and tab/arrow hit areas; artistic judgment recorded separately")));}
 @SubscribeEvent public static void server(TickEvent.ServerTickEvent e){
  if(e.phase!=TickEvent.Phase.END||finished||failed||e.getServer().getPlayerList().getPlayers().isEmpty())return;
  var p=e.getServer().getPlayerList().getPlayers().get(0);
  try{require(++serverTick<6000,"UI timeout");if(shown)return;
   p.closeContainer();p.getInventory().clearContent();p.getInventory().selected=0;
   p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Encyclopedias.BOOKS.get(V.get(next%5)).get()));
   p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0));p.inventoryMenu.sendAllDataToRemote();
   p.getMainHandItem().use(p.level(),p,InteractionHand.MAIN_HAND);shown=true;
  }catch(Throwable ex){com.mojang.logging.LogUtils.getLogger().error("UI_REVIEW FAILED",ex);failed=true;}
 }
 @SubscribeEvent public static void render(TickEvent.RenderTickEvent e){if(e.phase==TickEvent.Phase.END&&capture!=null){String n=capture;capture=null;var mc=Minecraft.getInstance();Screenshot.grab(new java.io.File("."),n,mc.getMainRenderTarget(),c->{});}}
 static java.util.concurrent.CompletableFuture<Void> reload;
 @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){
  if(e.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();
  try{
   if(finished||failed){save();mc.stop();return;}
   if(!shown||!(mc.screen instanceof EncyclopediaScreen s)||s.getMenu().contents==null||!s.getMenu().region.equals(V.get(next%5)))return;
   if(reload!=null&&(!reload.isDone()||mc.getOverlay()!=null))return;
   frame++;
   int scale=next<15?1+next/5:2;String language=next<15?"ru_ru":"en_us";
   if(frame==1){mc.getWindow().setWindowed(1280,800);mc.options.guiScale().set(scale);mc.resizeDisplay();mc.getToasts().clear();
    if(!mc.getLanguageManager().getSelected().equals(language)){mc.getLanguageManager().setSelected(language);mc.options.languageCode=language;reload=mc.reloadResourcePacks();return;}}
   float z=Math.min(1f,Math.min((s.width-12f)/442,(s.height-8f)/240));float x=(s.width-400*z)/2+8*z,y=(s.height-240*z)/2;
   if(frame==15){require(x-23*z>=0&&x+400*z<=s.width&&y>=0&&y+240*z<=s.height,"GUI clipping");
    for(int i=1;i<s.availableFilters().size();i++){String f=s.availableFilters().get(i);require(s.mouseClicked(x-10*z,y+(16+i*25+11)*z,0),"tab hit");require(s.filter.equals(f),"wrong filter "+f);}
    require(s.mouseClicked(x-10*z,y+27*z,0)&&s.filter.equals("all"),"contents tab hit");}
   if(frame==20&&s.visibleRows().size()>12)require(s.mouseClicked(x+364*z,y+222*z,0)&&s.indexPage==1,"next arrow");
   if(frame==24&&s.indexPage>0)require(s.mouseClicked(x+35*z,y+222*z,0)&&s.indexPage==0,"back arrow");
   if(frame==30){String name="review-"+V.get(next%5)+"-"+language+"-scale"+scale+".png";capture=name;results.add(Map.of("volume",V.get(next%5),"language",language,"guiScale",scale,"screenWidth",s.width,"screenHeight",s.height,"scale",z,"tabs",s.availableFilters(),"screenshot",name,"hitAreas","PASS"));}
   if(frame==40){frame=0;next++;if(next==20){finished=true;save();}else shown=false;}
  }catch(Throwable ex){com.mojang.logging.LogUtils.getLogger().error("UI_REVIEW FAILED",ex);failed=true;try{save();}catch(Exception ignored){}}
 }
}
