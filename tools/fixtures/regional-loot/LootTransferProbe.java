package harvesttrade.loottest;

import harvesttrade.cooking.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Additional two-real-client run; only active with -Dhtloot.transfer=true. */
@Mod.EventBusSubscriber(modid="harvesttrade_loot_test")
public final class LootTransferProbe {
 static int tick,phase,at;static boolean done;static String fingerprint;static java.util.concurrent.CompletableFuture<Void> reload;
 static final Path root=LootServerProbe.root;
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
  if(!Boolean.getBoolean("htloot.transfer")||e.phase!=TickEvent.Phase.END||done)return;
  tick++;var server=e.getServer();var level=server.overworld();try{
   LootServerProbe.check(tick<6000,"two-client transfer timeout phase="+phase);
   var a=server.getPlayerList().getPlayerByName("HTQA_A");var b=server.getPlayerList().getPlayerByName("HTQA_B");
   if(a==null||b==null||a.tickCount<80||b.tickCount<80)return;
   var proof=FoodProvenance.get(level);
   if(phase==0){
    var pools=new TreeMap<String,Object>();var unknown=new TreeSet<String>();
    harvesttrade.loot.RegionalLoot.data().pools().forEach((name,ids)->{int valid=0;for(String id:ids){var key=net.minecraft.resources.ResourceLocation.tryParse(id);if(net.minecraftforge.registries.ForgeRegistries.ITEMS.containsKey(key)&&new ItemStack(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(key)).isEdible())valid++;else unknown.add(id);}pools.put(name,Map.of("configured",ids.size(),"registeredEdible",valid));});
    LootServerProbe.write("loot-runtime-pools.json",Map.of("pools",pools,"unavailableOrNonEdible",unknown));
    for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++)level.setBlockAndUpdate(new BlockPos(x,80,z),Blocks.STONE.defaultBlockState());
    for(var p:List.of(a,b)){p.closeContainer();p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);p.getInventory().clearContent();p.teleportTo(level,0,81,0,0,0);p.setHealth(20);p.getFoodData().setFoodLevel(10);}
    b.teleportTo(level,0,81,3,180,0);
    // Same ID as actual container-roll/consumption test; mint only a fixture specimen.
    var stack=proof.sealWorldLoot(new ItemStack(Items.COOKIE,2));fingerprint=FoodProvenance.fingerprint(stack);
    a.setItemInHand(InteractionHand.MAIN_HAND,stack);a.inventoryMenu.sendAllDataToRemote();
    Files.writeString(root.resolve("client-a/drop.txt"),"drop");phase=1;at=tick;return;
   }
   if(phase==1){
    var drops=level.getEntitiesOfClass(ItemEntity.class,new AABB(-10,80,-10,10,90,10),entity->proof.isVerifiedWorldLoot(entity.getItem()));
    if(drops.isEmpty()){LootServerProbe.check(tick-at<300,"network drop absent");return;}
    var drop=drops.get(0);LootServerProbe.check(FoodProvenance.fingerprint(drop.getItem()).equals(fingerprint),"drop changed proof");
    // Move receiver to the actual dropped entity; vanilla pickup still performs the transfer.
    a.teleportTo(level,4,81,4,0,0);drop.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
    b.teleportTo(level,drop.getX(),drop.getY(),drop.getZ(),180,0);drop.setNoPickUpDelay();phase=2;at=tick;return;
   }
   if(phase==2){
    var received=b.getInventory().items.stream().filter(s->!s.isEmpty()&&proof.isVerifiedWorldLoot(s)).findFirst();
    if(received.isEmpty()){LootServerProbe.check(tick-at<200,"vanilla pickup absent");return;}
    var stack=received.get();LootServerProbe.check(stack.getCount()==1&&a.getMainHandItem().getCount()==1,"transfer quantity");
    LootServerProbe.check(proof.isVerifiedWorldLoot(a.getMainHandItem())&&FoodProvenance.fingerprint(stack).equals(fingerprint)&&!proof.assess(stack).eligibleForFutureTrade(),"transfer trust");
    LootServerProbe.check(!harvesttrade.mentor.MentorRules.knows(b.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG),"minecraft:cookie"),"mere pickup taught receiver");
    LootServerProbe.check(ChefProgress.xp(a)==0&&ChefProgress.xp(b)==0,"transfer XP");
    LootServerProbe.write("loot-transfer.json",Map.of("status","PASS","realClients",2,"clientNetworkDrop",true,"vanillaItemPickup",true,"splitQuantityPreserved",true,"sourceAndSignaturePreserved",true,"receiverNotTaughtByPickup",true,"noXp",true,"tradeRejected",true,"scope","fixture-minted sealed cookie; actual container rolls covered in separate main run"));
    a.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(harvesttrade.encyclopedia.Encyclopedias.BOOKS.get("winemaking").get()));a.inventoryMenu.sendAllDataToRemote();a.getMainHandItem().use(level,a,InteractionHand.MAIN_HAND);reload=server.reloadResources(server.getPackRepository().getSelectedIds());phase=3;at=tick;return;
   }
   if(phase==3&&tick-at>140&&reload.isDone()){reload.join();LootServerProbe.check(harvesttrade.loot.RegionalLoot.data().enabled()&&harvesttrade.loot.RegionalLoot.data().tables().size()==30,"rules lost after resource reload");level.getChunkAt(LootServerProbe.pos);var c=(net.minecraft.world.level.block.entity.ChestBlockEntity)level.getBlockEntity(LootServerProbe.pos);LootServerProbe.check(c!=null&&!c.saveWithFullMetadata().contains("LootTable")&&LootServerProbe.contents(c,true).hashCode()==Integer.parseInt(Files.readString(root.resolve("found-hash.txt"))),"reload changed persistent loot");LootServerProbe.check(!harvesttrade.economy.food.FoodMarkets.publicTradingEnabled(),"food trading accidentally enabled");LootServerProbe.write("loot-resource-reload.json",Map.of("status","PASS","actualServerReloadResources",true,"tables",30,"persistedContainerUnchanged",true,"publicTradingStillDisabled",true));done=true;for(String who:List.of("a","b"))Files.writeString(root.resolve("client-"+who+"/stop.txt"),"stop");server.saveEverything(true,true,true);server.halt(false);}
  }catch(Throwable failure){done=true;com.mojang.logging.LogUtils.getLogger().error("LOOT_TRANSFER FAILED",failure);try{LootServerProbe.write("loot-transfer-failure.json",Map.of("phase",phase,"error",failure.toString()));for(String who:List.of("a","b"))Files.writeString(root.resolve("client-"+who+"/stop.txt"),"stop");}catch(Exception ignored){}server.halt(false);}
 }
 private LootTransferProbe(){}
}
