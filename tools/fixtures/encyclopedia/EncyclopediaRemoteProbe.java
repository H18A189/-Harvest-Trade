package harvesttrade.testing;
import harvesttrade.encyclopedia.*;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
@Mod("harvesttrade_remote_ency_probe")
@Mod.EventBusSubscriber(modid="harvesttrade_remote_ency_probe",value=Dist.CLIENT)
public final class EncyclopediaRemoteProbe {
 static int tick,waiting;static boolean selected,done;static void check(boolean b,String s){if(!b)throw new IllegalStateException(s);}
 @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){if(e.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();tick++;if(done){mc.stop();return;}try{check(tick<6000,"network test timeout");if(!(mc.screen instanceof EncyclopediaScreen screen) || screen.getMenu().contents==null)return;boolean known=java.nio.file.Files.readString(java.nio.file.Path.of("remote-reader.txt")).trim().equals("a");if(!selected){var rows=screen.getMenu().contents.rows();var row=known?rows.stream().filter(r->r.item().equals("minecraft:cookie")).findFirst().orElseThrow():rows.get(0);if(!known)check(rows.stream().noneMatch(r->r.item().equals("minecraft:cookie")),"sender knowledge revealed in recipient TOC");screen.select(row.number());selected=true;}
 if(screen.getMenu().page!=null && waiting++>25){check(screen.getMenu().page.known()==known,"server recipient knowledge mismatch");com.mojang.logging.LogUtils.getLogger().info("ENCYCREMOTE PASS actual dedicated-server reader={} renders personal page and receives authoritative snapshot",known?"a":"b");done=true;}
 }catch(Throwable ex){com.mojang.logging.LogUtils.getLogger().error("ENCYCREMOTE FAIL",ex);done=true;}}
}
