package harvesttrade.testing;
import harvesttrade.encyclopedia.*;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import java.util.*;
@Mod("harvesttrade_server_ency_probe")
@Mod.EventBusSubscriber(modid="harvesttrade_server_ency_probe")
public final class EncyclopediaServerProbe {
 static final Set<UUID> checked=new HashSet<>();static int smokeTicks;static ItemStack transferred;static int emptyTicks;
 static void check(boolean value,String msg){if(!value)throw new IllegalStateException(msg);}
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END)return;var server=e.getServer();if(java.nio.file.Files.exists(java.nio.file.Path.of("smoke-only"))){if(++smokeTicks==100){var fake=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(server.overworld());Encyclopedias.deliver(fake);check(fake.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getInt(Encyclopedias.GIVEN)==0,"fake gift mask");check(fake.getInventory().items.stream().noneMatch(s->s.getItem() instanceof Encyclopedias.Encyclopedia),"fake gifts");check(harvesttrade.nativecooking.KnowledgeCatalog.dishes(server).size()==EncyclopediaCatalog.REGIONS.size(),"final catalog");com.mojang.logging.LogUtils.getLogger().info("ENCYCSERVER PASS FINAL_SMOKE final release loads dedicated distribution; current catalog; FakePlayer cannot receive books");server.halt(false);}return;}if(server.getPlayerList().getPlayers().isEmpty()){if(checked.size()==2 && ++emptyTicks==100){com.mojang.logging.LogUtils.getLogger().info("ENCYCSERVER PASS COMPLETE two sequential real client identities");server.halt(false);}return;}emptyTicks=0;
 for(var p:server.getPlayerList().getPlayers())if(p.tickCount>60 && checked.add(p.getUUID())){
  try{var d=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);check(d.getInt(Encyclopedias.GIVEN)==15,"server delivery mask");check(p.getInventory().items.stream().filter(s->s.getItem() instanceof Encyclopedias.Encyclopedia).count()==4,"server four books");boolean first=checked.size()==1;
   if(first){harvesttrade.cooking.CulinaryKnowledge.discover(p,"minecraft:cookie");transferred=p.getInventory().getItem(0).copy();}else{check(!EncyclopediaCatalog.known(p,"minecraft:cookie"),"knowledge shared across remote identities");p.getInventory().setItem(0,transferred.copy());}
   p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,first?transferred.copy():p.getInventory().getItem(0));p.inventoryMenu.sendAllDataToRemote();p.getMainHandItem().use(p.level(),p,net.minecraft.world.InteractionHand.MAIN_HAND);check(p.containerMenu instanceof Encyclopedias.Menu,"real server book use failed");com.mojang.logging.LogUtils.getLogger().info("ENCYCSERVER PASS reader={} mask=15 books=4 cookieKnown={}; first knowledge is diagnostic setup, shared book copied by test tool",checked.size(),EncyclopediaCatalog.known(p,"minecraft:cookie"));
  }catch(Throwable ex){com.mojang.logging.LogUtils.getLogger().error("ENCYCSERVER FAIL",ex);server.halt(false);}
 }
 }
}
