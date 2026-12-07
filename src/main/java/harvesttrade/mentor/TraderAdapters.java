package harvesttrade.mentor;

import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

/** Registry-only optional adapter. Prices and payments use the existing Mentor transaction. */
public final class TraderAdapters {
 public record Profile(String profession,String workstation,List<Mentor.Offer> offers){}
 public record Config(int schema,boolean enabled,int villageRadius,List<Profile> profiles,List<String> restrictedItems){}
 public record Binding(UUID village,BlockPos market){}
 private static Config config=defaults();
 public static Config defaults(){return new Config(1,true,128,List.of(
  profile("andesite_worker","create:basin",offer("harvester","create:mechanical_harvester",25),offer("plough","create:mechanical_plough",15),offer("millstone","create:millstone",50),offer("bearing","create:mechanical_bearing",40)),
  profile("brassworker","create:rotation_speed_controller",offer("windmill","create:windmill_bearing",80),offer("sail","create:white_sail",4),offer("sail_frame","create:sail_frame",2),offer("glue","create:super_glue",12)),
  profile("copperworker","create:steam_engine",offer("slicer","sliceanddice:slicer",100))),
  List.of("create:mechanical_harvester","create:mechanical_plough","create:millstone","create:windmill_bearing","create:white_sail","create:sail_frame","create:super_glue","sliceanddice:slicer"));}
 private static Profile profile(String id,String station,Mentor.Offer... offers){return new Profile("create_better_villagers:"+id,station,List.of(offers));}
 private static Mentor.Offer offer(String id,String item,long coins){return new Mentor.Offer(id,"", "trader.harvesttrade.equipment",List.of(),Math.multiplyExact(coins,10000),item,"supplies",1);}
 public static Config validate(Config c){
  if(c==null||c.schema()!=1||c.villageRadius()<16||c.villageRadius()>256||c.profiles()==null||c.profiles().size()>32||c.restrictedItems()==null)throw new IllegalArgumentException("Invalid trader adapter configuration");
  var ids=new HashSet<String>();
  for(var p:c.profiles()){
   if(p==null||ResourceLocation.tryParse(p.profession())==null||!ids.add(p.profession())||p.profession().startsWith("minecraft:")||p.profession().startsWith("harvesttrade:")||ResourceLocation.tryParse(p.workstation())==null||p.offers()==null)throw new IllegalArgumentException("Invalid/duplicate external profession");
   Mentor.validate(p.offers());if(p.offers().stream().anyMatch(o->!o.tab().equals("supplies")||!o.recipes().isEmpty()||o.microcoins()<=0))throw new IllegalArgumentException("External traders sell only paid supplies");
  }
  if(c.restrictedItems().stream().anyMatch(id->ResourceLocation.tryParse(id)==null))throw new IllegalArgumentException("Invalid restricted item");
  return c;
 }
 public static void load(){
  try{var file=FMLPaths.CONFIGDIR.get().resolve("harvesttrade-trader-adapters.json");var gson=new GsonBuilder().setPrettyPrinting().create();if(!Files.exists(file))Files.writeString(file,gson.toJson(defaults()));config=validate(gson.fromJson(Files.readString(file),Config.class));}
  catch(Exception failure){throw new IllegalStateException("Fix harvesttrade-trader-adapters.json before loading world",failure);}
 }
 public static Profile profile(Villager v){return profile(String.valueOf(ForgeRegistries.VILLAGER_PROFESSIONS.getKey(v.getVillagerData().getProfession())));}
 public static Profile profile(String id){if(!config.enabled())return null;return config.profiles().stream().filter(p->p.profession().equals(id)&&ForgeRegistries.VILLAGER_PROFESSIONS.containsKey(ResourceLocation.tryParse(id))&&ForgeRegistries.BLOCKS.containsKey(ResourceLocation.tryParse(p.workstation()))).findFirst().orElse(null);}
 public static Binding binding(ServerLevel level,Villager v){var market=harvesttrade.settlements.VillageBuyerSpawner.marketNear(level,v.blockPosition(),config.villageRadius());return market==null?null:new Binding(harvesttrade.settlements.VillageBuyerSpawner.villageAt(level,market),market);}
 public static boolean access(ServerPlayer p,Villager v){
  var profile=profile(v);if(profile==null||!v.isAlive()||v.isBaby()||v.isSleeping()||!p.isAlive()||p.isSpectator()||p.hasDisconnected()||p.level()!=v.level()||p.distanceToSqr(v)>64||binding(p.serverLevel(),v)==null)return false;
  return v.getBrain().getMemory(MemoryModuleType.JOB_SITE).filter(site->site.dimension().equals(p.level().dimension())&&p.serverLevel().hasChunkAt(site.pos())&&p.serverLevel().getBlockState(site.pos()).is(ForgeRegistries.BLOCKS.getValue(ResourceLocation.tryParse(profile.workstation())))&&p.serverLevel().getPoiManager().getType(site.pos()).filter(v.getVillagerData().getProfession().heldJobSite()).isPresent()).isPresent();
 }
 public static Set<String> restrictedItems(){
  var sold=new HashSet<String>();for(var p:config.profiles())if(profile(p.profession())!=null)for(var o:p.offers())if(ForgeRegistries.ITEMS.containsKey(ResourceLocation.tryParse(o.icon())))sold.add(o.icon());
  sold.retainAll(config.restrictedItems());return Set.copyOf(sold);
 }
 public static boolean blockVanilla(Villager v){return !v.level().isClientSide&&profile(v)!=null;}
 private TraderAdapters(){}
}
