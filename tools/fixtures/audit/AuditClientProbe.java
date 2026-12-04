package harvesttrade.auditprobe;
import java.nio.file.*;import java.util.*;import com.google.gson.Gson;
import net.minecraft.client.Minecraft;import net.minecraftforge.api.distmarker.Dist;import net.minecraftforge.fml.common.Mod;import net.minecraftforge.event.TickEvent;import net.minecraftforge.eventbus.api.SubscribeEvent;import net.minecraftforge.fml.ModList;
@Mod.EventBusSubscriber(modid="harvesttrade_audit_probe",value=Dist.CLIENT)
public final class AuditClientProbe{
 static int ticks;static boolean done;
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){if(e.phase!=TickEvent.Phase.END||done)return;var mc=Minecraft.getInstance();if(mc.getOverlay()!=null||++ticks<120)return;
 try{if(!(mc.screen instanceof net.minecraft.client.gui.screens.TitleScreen))return;if(ModList.get().isLoaded("numismatics"))throw new IllegalStateException("numismatics loaded");var version=ModList.get().getModContainerById("harvesttrade").orElseThrow().getModInfo().getVersion().toString();if(!version.equals("0.2.13.1-alpha"))throw new IllegalStateException(version);Files.writeString(mc.gameDirectory.toPath().resolve("client-audit.json"),new Gson().toJson(Map.of("status","PASS title screen","numismaticsAbsent",true,"harvesttrade",version,"modCount",ModList.get().getMods().size())));net.minecraft.client.Screenshot.grab(mc.gameDirectory,mc.getMainRenderTarget(),c->{});done=true;mc.stop();}catch(Exception ex){com.mojang.logging.LogUtils.getLogger().error("HTAUDIT CLIENT FAIL",ex);mc.stop();}}
}