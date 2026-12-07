package harvesttrade.loottest;
import java.nio.file.*;import net.minecraft.client.*;import net.minecraft.world.InteractionHand;import net.minecraftforge.api.distmarker.Dist;import net.minecraftforge.event.TickEvent;import net.minecraftforge.eventbus.api.SubscribeEvent;import net.minecraftforge.fml.common.Mod;
@Mod.EventBusSubscriber(modid="harvesttrade_loot_test",value=Dist.CLIENT)
public final class LootClientProbe {
 static boolean eating,captured,dropped,respawnSent;static int frames;static String capture;
 @SubscribeEvent public static void render(TickEvent.RenderTickEvent e){if(e.phase==TickEvent.Phase.END&&capture!=null){String n=capture;capture=null;var m=Minecraft.getInstance();Screenshot.grab(m.gameDirectory,n,m.getMainRenderTarget(),c->{});}}
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){if(e.phase!=TickEvent.Phase.END)return;var m=Minecraft.getInstance();try{var dir=m.gameDirectory.toPath();if(Files.exists(dir.resolve("stop.txt"))){m.stop();return;}if(m.player==null)return;if(m.player.isDeadOrDying()){if(!respawnSent){m.player.respawn();respawnSent=true;}return;}respawnSent=false;if(Files.exists(dir.resolve("drop.txt"))&&!dropped){m.player.drop(false);dropped=true;}boolean eat=Files.exists(dir.resolve("eat.txt"));if(eat&&!eating){eating=true;m.options.keyUse.setDown(true);m.gameMode.useItem(m.player,InteractionHand.MAIN_HAND);}if(!eat){m.options.keyUse.setDown(false);eating=false;}
 if(m.screen instanceof harvesttrade.encyclopedia.EncyclopediaScreen s&&s.getMenu().contents!=null){if(++frames==10){m.options.hideGui=true;m.getWindow().setWindowed(1280,800);m.options.guiScale().set(2);m.resizeDisplay();m.getToasts().clear();}if(frames==35)capture="loot-encyclopedia-readable.png";}
 }catch(Exception ex){com.mojang.logging.LogUtils.getLogger().error("LOOT_CLIENT_TEST FAILED",ex);m.stop();}}
}
