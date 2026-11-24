package harvesttrade.testing;
import harvesttrade.encyclopedia.*;
import harvesttrade.nativecooking.*;
import harvesttrade.cooking.CulinaryKnowledge;
import java.util.*;
import java.nio.file.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.ForgeRegistries;
@Mod("harvesttrade_ency_audit")
@Mod.EventBusSubscriber(modid="harvesttrade_ency_audit",value=Dist.CLIENT)
public class EncyclopediaAuditProbe {
 static int tick,phase,at;static volatile int job=-1;static volatile boolean completed,done;static volatile String capture;static int frame;static Throwable failure;static BlockEntity pot;static Recipe<?> rice;static List<String> prior;
 record Job(String region,String item,boolean unknown,String image){}
 static final List<Job> JOBS=List.of(new Job("overworld","",false,"final-overworld"),new Job("ocean","oceansdelight:seagrass_salad",false,"final-ocean"),new Job("nether","",false,"final-nether"),new Job("end","ends_delight:chorus_cookie",false,"final-end"),new Job("end","",true,"final-end-unknown"),new Job("end","ends_delight:ender_bamboo_rice",false,"final-end-pot"));
 static void check(boolean b,String m){if(!b)throw new IllegalStateException(m);}static void pass(String m){com.mojang.logging.LogUtils.getLogger().info("ENCYAUDIT PASS {}",m);}
 static void show(ServerPlayer p,int index){job=index;frame=0;completed=false;p.closeContainer();String r=JOBS.get(index).region;p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Encyclopedias.BOOKS.get(r).get()));p.inventoryMenu.sendAllDataToRemote();p.getMainHandItem().use(p.level(),p,InteractionHand.MAIN_HAND);at=tick;}
 @SubscribeEvent public static void render(TickEvent.RenderTickEvent e){if(e.phase==TickEvent.Phase.END && capture!=null){String c=capture;capture=null;var mc=Minecraft.getInstance();Screenshot.grab(new java.io.File("."),c,mc.getMainRenderTarget(),ignored->{});}}
 @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){if(e.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();try{if(done){mc.stop();return;}if(job<0 || completed || mc.getOverlay()!=null || !(mc.screen instanceof EncyclopediaScreen screen) || screen.getMenu().contents==null)return;var j=JOBS.get(job);if(!screen.getMenu().region.equals(j.region))return;frame++;
  if(frame==8){mc.getToasts().clear();if(j.unknown){var row=screen.getMenu().contents.rows().stream().filter(r->!r.known()).findFirst().orElseThrow();screen.select(row.number());}else if(!j.item.isEmpty()){var row=screen.getMenu().contents.rows().stream().filter(r->r.item().equals(j.item)).findFirst().orElseThrow();screen.select(row.number());}}
  if(frame<30)return;
  if(j.unknown){var page=screen.getMenu().page;if(page==null)return;check(!page.known() && page.item().isEmpty() && page.variants().isEmpty(),"new unknown entry leaks details");}
  if(!j.item.isEmpty()){var page=screen.getMenu().page;if(page==null)return;check(page.item().equals(j.item),"wrong new learned page");String wanted=j.item.equals("ends_delight:ender_bamboo_rice")?"pot":"shapeless";for(int v=0;v<page.variants().size();v++)if(page.variants().get(v).layout().equals(wanted)){screen.variant=v;break;}}
  if(frame<36)return;capture=j.image+".png";pass("actual final GUI "+j.region+" entries="+screen.getMenu().contents.rows().size()+" page="+(j.unknown?"unknown":j.item));completed=true;
 }catch(Throwable ex){failure=ex;com.mojang.logging.LogUtils.getLogger().error("ENCYAUDIT CLIENT FAIL",ex);done=true;}}
 static void craft(ServerPlayer p,String recipeId,String output,int expected){var r=NativeGameTest.recipe(p,recipeId);check(!EncyclopediaCatalog.known(p,output),"new dish was already learned by receipt");p.awardRecipes(p.server.getRecipeManager().getRecipes());check(!p.getRecipeBook().contains(r),"mass recipe award exposed new unknown dish");var menu=NativeGameTest.openCraft(p);NativeGameTest.fillMenu(menu,r,1);menu.clicked(0,0,ClickType.QUICK_MOVE,p);check(NativeGameTest.count(p,NativeGameTest.item(output))==expected,"new original recipe output");check(EncyclopediaCatalog.known(p,output),"new original craft did not teach");check(p.getRecipeBook().contains(r),"new native book did not unlock");pass("original unknown recipe "+recipeId+" -> "+expected+" "+output+" learns and unlocks; mass award blocked before cooking");}
 static void export(ServerPlayer p)throws Exception{var rows=new ArrayList<Map<String,Object>>();for(String region:Encyclopedias.REGIONS)for(String id:EncyclopediaCatalog.ids(p,region)){var item=ForgeRegistries.ITEMS.getValue(net.minecraft.resources.ResourceLocation.tryParse(id));var stack=new ItemStack(item);var row=new LinkedHashMap<String,Object>();row.put("registryId",id);row.put("region",region);row.put("descriptionId",item.getDescriptionId());row.put("nameEn",stack.getHoverName().getString());row.put("maxStackSize",stack.getMaxStackSize());row.put("craftingRemainder",String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getCraftingRemainingItem().getItem())));var food=stack.getFoodProperties(p);if(food!=null)row.put("food",Map.of("nutrition",food.getNutrition(),"saturationModifier",food.getSaturationModifier(),"alwaysEdible",food.canAlwaysEat()));row.put("methods",EncyclopediaCatalog.recipes(p,id).stream().map(r->Map.of("recipeId",r.getId().toString(),"recipeType",String.valueOf(ForgeRegistries.RECIPE_TYPES.getKey(r.getType())),"serializer",String.valueOf(ForgeRegistries.RECIPE_SERIALIZERS.getKey(r.getSerializer())),"view",EncyclopediaCatalog.variant(p,r))).toList());rows.add(row);}Files.writeString(Path.of("encyclopedia-runtime-catalog-final.json"),Encyclopedias.GSON.toJson(rows));pass("targeted final encyclopedia snapshot="+rows.size()+" registered prepared products, not a new full registry export");}
 @SubscribeEvent public static void server(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END || done || e.getServer().getPlayerList().getPlayers().isEmpty())return;tick++;var p=e.getServer().getPlayerList().getPlayers().get(0);try{
  check(tick<3500,"audit timeout phase="+phase);
  if(phase==0){if(tick<80)return;var ids=KnowledgeCatalog.dishes(p.server);check(ids.size()==416 && EncyclopediaCatalog.REGIONS.keySet().containsAll(ids),"final active catalog count");var audit=com.google.gson.JsonParser.parseReader(Files.newBufferedReader(Path.of("encyclopedia-additions.json"))).getAsJsonObject();for(var row:audit.getAsJsonArray("additions")){String id=row.getAsJsonObject().get("registryId").getAsString();check(ids.contains(id) && ForgeRegistries.ITEMS.getValue(net.minecraft.resources.ResourceLocation.tryParse(id)).isEdible(),"unconfirmed addition "+id);check(!EncyclopediaCatalog.recipes(p,id).isEmpty(),"no original source "+id);}check(!ids.contains("ends_delight:raw_dragon_meat") && !ids.contains("ends_delight:shulker_omelette_mixture"),"raw/preparation wrongly cataloged");pass("32 additions validated against actual item registry and original RecipeManager; raw ingredients excluded");prior=NativeGameTest.data(p).getList("harvesttrade_knowledge",Tag.TAG_STRING).stream().map(Tag::getAsString).toList();p.setGameMode(GameType.CREATIVE);craft(p,"ends_delight:food/chorus_cookie","ends_delight:chorus_cookie",8);craft(p,"oceansdelight:seagrass_salad","oceansdelight:seagrass_salad",1);
   var pos=new BlockPos(245,80,-1580);for(var b:BlockPos.betweenClosed(pos.offset(-1,-1,-1),pos.offset(2,-1,4)))p.serverLevel().setBlockAndUpdate(b,Blocks.STONE.defaultBlockState());pot=NativeGameTest.makePot(p,pos,false);rice=NativeGameTest.recipe(p,"ends_delight:food/ender_bamboo_rice");p.closeContainer();NativeGameTest.move(p,pos);NetworkHooks.openScreen(p,(MenuProvider)pot,pos);var menu=p.containerMenu;for(int i=0;i<rice.getIngredients().size();i++){menu.setCarried(rice.getIngredients().get(i).getItems()[0].copy());menu.clicked(i,0,ClickType.PICKUP,p);}var container=(ItemStack)rice.getClass().getMethod("getOutputContainer").invoke(rice);if(!container.isEmpty()){menu.setCarried(container.copyWithCount(16));menu.clicked(7,0,ClickType.PICKUP,p);}NativeGameTest.put(p.serverLevel(),pos.below(),"minecraft:campfire");at=tick;phase=1;return;
  }
  if(phase==1){if(!EncyclopediaCatalog.known(p,"ends_delight:ender_bamboo_rice")){check(tick-at<700,"new End pot did not finish/teach");return;}var inv=NativeCredits.inventory(pot);check(inv.getStackInSlot(6).getCount()+inv.getStackInSlot(8).getCount()==2,"End pot yield !=2");for(int i=0;i<6;i++)check(inv.getStackInSlot(i).isEmpty(),"new pot ingredients not spent");for(String id:prior)check(EncyclopediaCatalog.known(p,id),"old progress lost during expansion");pass("End native six-input pot cooked two portions and taught; existing knowledge preserved");export(p);show(p,0);phase=2;return;}
  if(phase==2){check(tick-at<500,"final GUI job timeout");if(!completed)return;if(job+1<JOBS.size()){show(p,job+1);return;}p.closeContainer();pass("COMPLETE final audit");done=true;}
 }catch(Throwable ex){failure=ex;com.mojang.logging.LogUtils.getLogger().error("ENCYAUDIT FAIL phase="+phase,ex);done=true;}}
}
