package harvesttrade.nativecooking;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
@Mod.EventBusSubscriber(modid="harvesttrade")
public final class NativeLifecycle {
 @SubscribeEvent(priority=EventPriority.LOWEST)public static void tick(TickEvent.ServerTickEvent e){if(e.phase==TickEvent.Phase.END)NativeContexts.clear();}
 @SubscribeEvent public static void stop(ServerStoppedEvent e){NativeContexts.clear();NativeCredits.clearHosts();}
 @SubscribeEvent(priority=EventPriority.LOWEST)public static void sync(OnDatapackSyncEvent e){if(e.getPlayer()==null){var server=e.getPlayerList().getServer();KnowledgeCatalog.refresh(server.getRecipeManager(),server.registryAccess());for(var p:e.getPlayerList().getPlayers()){p.resetRecipes(server.getRecipeManager().getRecipes().stream().filter(r->!KnowledgeCatalog.known(p,r)).toList());harvesttrade.cooking.CulinaryKnowledge.awardKnown(p);}}}
}
