package harvesttrade.foodtest;
import harvesttrade.economy.food.*;
import java.nio.file.*;import com.google.gson.*;import harvesttrade.mentor.*;import harvesttrade.cooking.*;
import net.minecraft.client.*;import net.minecraft.world.InteractionHand;import net.minecraft.world.inventory.ClickType;import net.minecraftforge.api.distmarker.Dist;import net.minecraftforge.event.TickEvent;import net.minecraftforge.eventbus.api.SubscribeEvent;import net.minecraftforge.fml.common.Mod;
@Mod.EventBusSubscriber(modid="harvesttrade_food_test",value=Dist.CLIENT)
public final class CulinarianClientProbe {
 static int stage=-1,phase,wait,reconnect;static boolean captured;static Mentor.Menu menu;static FoodTrading.State quote;static String capture;static int frames;
 static void write(Path p,Object v)throws Exception{var temp=p.resolveSibling(p.getFileName()+".tmp");Files.writeString(temp,new Gson().toJson(v));Files.move(temp,p,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
 @SubscribeEvent public static void render(TickEvent.RenderTickEvent e){if(e.phase==TickEvent.Phase.END&&capture!=null&&--frames<=0){var m=Minecraft.getInstance();if(m.getMainRenderTarget().width>100){m.getToasts().clear();Screenshot.grab(m.gameDirectory,capture,m.getMainRenderTarget(),c->{});capture=null;}}}
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){if(e.phase!=TickEvent.Phase.END)return;var m=Minecraft.getInstance();try{var dir=m.gameDirectory.toPath();if(Files.exists(dir.resolve("stop.txt"))){m.stop();return;}
 if(m.player==null){if(Files.exists(dir.resolve("reconnect.txt"))&&++reconnect>100){Files.delete(dir.resolve("reconnect.txt"));net.minecraft.client.gui.screens.ConnectScreen.startConnecting(new net.minecraft.client.gui.screens.TitleScreen(),m,net.minecraft.client.multiplayer.resolver.ServerAddress.parseString("127.0.0.1:25592"),new net.minecraft.client.multiplayer.ServerData("HT QA","127.0.0.1:25592",false),false);}return;}
 if(!Files.exists(dir.resolve("action.json")))return;var a=JsonParser.parseString(Files.readString(dir.resolve("action.json"))).getAsJsonObject();int next=a.get("stage").getAsInt();String mode=a.get("mode").getAsString(),name=a.get("name").getAsString();if(next!=stage){stage=next;phase=wait=0;menu=null;quote=null;captured=false;}
 if(mode.equals("idle"))return;
 if(mode.equals("cook")){
  if(!(m.player.containerMenu instanceof Cooking.Menu c))return;
  if(phase==0){if(++wait<20)return;for(int cell=0;cell<9;cell++)if(a.getAsJsonArray("occupied").get(cell).getAsBoolean()){m.gameMode.handleInventoryMouseClick(c.containerId,13+cell,0,ClickType.PICKUP,m.player);m.gameMode.handleInventoryMouseClick(c.containerId,cell,0,ClickType.PICKUP,m.player);}phase=1;wait=0;return;}
  if(phase==1&&++wait>25){Cooking.CHANNEL.sendToServer(new Cooking.Action(c.containerId,c.token,c.nextSequence++,5));Cooking.CHANNEL.sendToServer(new Cooking.Action(c.containerId,c.token,c.nextSequence++,6));phase=2;}return;
 }
 if(phase==0){if(++wait<20)return;var npc=m.level.getEntity(a.get("npc").getAsInt());if(npc==null)return;m.gameMode.interact(m.player,npc,InteractionHand.MAIN_HAND);phase=1;wait=0;return;}
 if(phase==1){
  if(mode.equals("crop")){if(!(m.player.containerMenu instanceof harvesttrade.trading.BuyerMenu b))return;harvesttrade.trading.BuyerProtocol.CHANNEL.sendToServer(new harvesttrade.trading.BuyerProtocol.Sell(b.containerId,b.token,0,0,false));write(dir.resolve("done.json"),java.util.Map.of("stage",stage,"status","sent"));phase=9;return;}
  if(!(m.player.containerMenu instanceof Mentor.Menu mm))return;menu=mm;
  if(mode.equals("buy")){String offer=a.get("offer").getAsString();int row=0;while(row<menu.rows.size()&&!menu.rows.get(row).id().equals(offer))row++;Mentor.CHANNEL.sendToServer(new Mentor.Buy(menu.containerId,menu.token,menu.nextSequence++,row));write(dir.resolve("done.json"),java.util.Map.of("stage",stage,"status","sent"));phase=9;if(name.equals("supply")){capture="culinarian-supplies.png";frames=8;}return;}
  if(menu.foodState==null)return;Mentor.CHANNEL.sendToServer(new FoodTrading.Request(menu.containerId,menu.token,menu.nextSequence++,a.get("row").getAsInt(),a.get("quantity").getAsInt()));phase=2;return;
 }
 if(phase==2){var q=menu.foodState;if(q==null||!(q.quote()!=0||java.util.Set.of("unverified","capacity","budget","disabled","no_market").contains(q.status())))return;quote=q;write(dir.resolve("ready.json"),java.util.Map.of("stage",stage,"state",q));phase=3;
  if(name.equals("egg_B")&&dir.getFileName().toString().equals("client-a")&&m.screen instanceof MentorScreen screen){int iw=Math.min(384,screen.width-8),ih=Math.min(238,screen.height-4),left=(screen.width-iw)/2,top=(screen.height-ih)/2;screen.mouseClicked(left+iw/4+5,top+40,0);screen.mouseClicked(left+30,top+60+2*32+10,0);screen.mouseClicked(left+iw/2+20,top+155,0);capture="culinarian-food-quote.png";frames=8;}return;}
 if(phase==3){if(!Files.exists(dir.resolve("go.json")))return;var go=JsonParser.parseString(Files.readString(dir.resolve("go.json"))).getAsJsonObject();if(go.get("stage").getAsInt()!=stage||System.currentTimeMillis()<go.get("when").getAsLong())return;
  if(name.equals("disconnect")){write(dir.resolve("done.json"),java.util.Map.of("stage",stage,"status","disconnecting"));m.getConnection().getConnection().disconnect(net.minecraft.network.chat.Component.literal("Diagnostic disconnect"));m.clearLevel();m.setScreen(new net.minecraft.client.gui.screens.TitleScreen());phase=9;return;}
  long id=quote.quote()+(name.equals("forged_quote")?1:0),payment=quote.payment()+(name.equals("forged_price")?1:0);int seq=menu.nextSequence++;
  var packet=new FoodTrading.Confirm(menu.containerId,menu.token,seq,id,quote.accepted(),payment);Mentor.CHANNEL.sendToServer(packet);
  if(name.equals("replay"))for(int n=0;n<9;n++)Mentor.CHANNEL.sendToServer(packet);
  if(name.equals("replay_new"))for(int n=0;n<9;n++)Mentor.CHANNEL.sendToServer(new FoodTrading.Confirm(menu.containerId,menu.token,menu.nextSequence++,id,quote.accepted(),payment));
  phase=4;wait=0;return;
 }
 if(phase==4&&++wait>30){
  String status=menu.foodState==null?"closed":menu.foodState.status();
  boolean retry=java.util.Set.of("egg_B","egg_S","egg_A","egg_C","egg_D","salad","chicken","beef","batch","partial","budget_partial","replace","cycle_sale").contains(name);
  if(retry&&quote!=null&&quote.quote()!=0&&status.equals("stale")&&m.player.containerMenu==menu){Mentor.CHANNEL.sendToServer(new FoodTrading.Request(menu.containerId,menu.token,menu.nextSequence++,a.get("row").getAsInt(),a.get("quantity").getAsInt()));phase=2;return;}
  write(dir.resolve("done.json"),java.util.Map.of("stage",stage,"status",status));phase=9;
 }
 }catch(NoSuchFileException retry){}catch(Throwable failure){try{Files.writeString(m.gameDirectory.toPath().resolve("client-failure.txt"),failure.toString());}catch(Exception ignored){}m.stop();}}
}
