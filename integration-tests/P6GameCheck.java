package harvesttrade.cooking;

import java.util.*;
import java.nio.file.*;
import harvesttrade.production.*;
import harvesttrade.economy.food.*;
import harvesttrade.mentor.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.items.*;

/** Isolated-only integration harness; never placed in the release source tree. */
@Mod.EventBusSubscriber(modid="harvesttrade",value=Dist.CLIENT)
public final class P6GameCheck {
    static boolean requested,done,reloaded;static volatile boolean bookSeen,closeBook;static volatile Throwable failure;
    static int ticks,phase,scenario,seq,phaseTick;static long beforeXp;static Cooking.Menu kitchen;static Cooking.Choice target;
    static BlockPos work=new BlockPos(160,80,-1580),mill=work.offset(4,0,0),mixer=work.offset(8,2,0),basin=mixer.below(2),slicer=work.offset(12,2,0),sliceBasin=slicer.below(2);
    static BlockEntity deployerEntity,depotEntity;static boolean eggMade;static BlockEntity millEntity,mixerEntity,slicerEntity;static IItemHandlerModifiable millIn,millOut,mixIn,mixOut,sliceIn,sliceOut;
    static final String[] DISH={"egg_sandwich","mixed_salad","chicken_sandwich","beef_stew"};
    static final long DEADLINE=System.nanoTime()+java.util.concurrent.TimeUnit.MINUTES.toNanos(8);
    static void check(boolean value,String why){if(!value)throw new IllegalStateException(why);}
    static void pass(String msg){com.mojang.logging.LogUtils.getLogger().info("P6_GAME PASS {}",msg);}
    static Item item(String id){return ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(id));}
    static ItemStack stack(String id){return new ItemStack(item(id));}
    static void put(ServerLevel l,BlockPos pos,String id){l.setBlockAndUpdate(pos,ForgeRegistries.BLOCKS.getValue(ResourceLocation.tryParse(id)).defaultBlockState());}
    static void speed(BlockEntity entity)throws Exception{entity.getClass().getMethod("setSpeed",float.class).invoke(entity,entity.getClass().getName().contains("Slicer")?-128f:128f);}
    static IItemHandlerModifiable inventory(BlockEntity entity,String method)throws Exception{return (IItemHandlerModifiable)entity.getClass().getMethod(method).invoke(entity);}
    static int count(IItemHandler handler,Item item){int n=0;for(int i=0;i<handler.getSlots();i++)if(handler.getStackInSlot(i).is(item))n+=handler.getStackInSlot(i).getCount();return n;}
    static void clear(IItemHandlerModifiable handler){for(int i=0;i<handler.getSlots();i++)handler.setStackInSlot(i,ItemStack.EMPTY);}
    static void fill(IItemHandlerModifiable handler,List<Ingredient> ingredients){int slot=0;for(var in:ingredients)if(!in.isEmpty())handler.setStackInSlot(slot++,in.getItems()[0].copyWithCount(1));}
    @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();try{
            if(failure!=null)throw new IllegalStateException("server test failed",failure);
            if(done){mc.stop();return;}check(System.nanoTime()<DEADLINE,"timeout phase="+phase);
            if(!requested && mc.screen instanceof TitleScreen title){requested=true;mc.options.pauseOnLostFocus=false;mc.createWorldOpenFlows().loadLevel(title,"p6-verified");}
            if(mc.screen instanceof CookbookScreen){bookSeen=true;if(closeBook){mc.screen.onClose();closeBook=false;}}
        }catch(Throwable ex){com.mojang.logging.LogUtils.getLogger().error("P6_GAME CLIENT FAIL",ex);done=true;mc.stop();}
    }
    static void open(ServerPlayer p,boolean pot){
        p.closeContainer();p.getInventory().clearContent();var l=p.serverLevel();l.setBlockAndUpdate(work.below(),pot?Blocks.CAMPFIRE.defaultBlockState():Blocks.STONE.defaultBlockState());put(l,work,pot?"farmersdelight:cooking_pot":"minecraft:crafting_table");
        var rows=Cooking.choices(p);check(rows.size()==4,"manual sources were lost");kitchen=new Cooking.Menu(90,p.getInventory(),work,3278,rows,Cooking.settings);p.containerMenu=kitchen;seq=0;
    }
    static void act(ServerPlayer p,int kind){kitchen.act(p,new Cooking.Action(kitchen.containerId,kitchen.token,seq++,kind));}
    static void manual(ServerPlayer p){
        int dish=scenario/2;boolean careful=scenario%2==1;open(p,dish==3);target=Cooking.choices(p).stream().filter(c->c.result().is(item("farmersdelight:"+DISH[dish]))).findFirst().orElseThrow();
        for(int i=0;i<9;i++)if(!target.inputs().get(i).isEmpty())kitchen.inputs.setItem(i,target.inputs().get(i).getItems()[0].copyWithCount(64));kitchen.broadcastChanges();check(kitchen.choice()!=null,"valid grid unrecognized");act(p,5);check(kitchen.portions()==64,"master batch 64");beforeXp=ChefProgress.xp(p);act(p,careful?2:6);
        if(careful)check(kitchen.state()==1,"careful start");else check(kitchen.state()==2,"normal start");phase=2;
    }
    static void recipes(ServerPlayer p){
        var manager=p.server.getRecipeManager();for(String id:List.of("farmersdelight:mixed_salad","farmersdelight:chicken_sandwich","farmersdelight:cooking/beef_stew","create_central_kitchen:sequenced_assembly/chicken_sandwich","sliceanddice:cooking/farmersdelight/cooking/beef_stew_0"))check(manager.byKey(ResourceLocation.tryParse(id)).isEmpty(),"external recipe survived "+id);
        check(manager.byKey(ResourceLocation.tryParse("farmersdelight:egg_sandwich")).isPresent(),"egg recipe removed");check(manager.byKey(ResourceLocation.tryParse("create_central_kitchen:sequenced_assembly/egg_sandwich")).isPresent(),"allowed egg assembly removed");check(manager.byKey(ResourceLocation.tryParse("minecraft:bowl")).isEmpty(),"P3 bowl restriction lost");
        for(String id:List.of("minecraft:glass_bottle","minecraft:bucket","minecraft:furnace","minecraft:campfire"))check(manager.byKey(ResourceLocation.tryParse(id)).isPresent(),"vanilla capability removed "+id);
        check(Cooking.choices(p).size()==4,"missing manual/book recipes");pass("Executable recipe paths and P3 restrictions verified; all four authoritative manual sources retained");
    }
    @SubscribeEvent public static void server(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END || done || failure!=null || e.getServer().getPlayerList().getPlayers().isEmpty())return;
        var server=e.getServer();var p=server.getPlayerList().getPlayers().get(0);var l=server.overworld();ticks++;
        try{
            if(phase==0){if(ticks<40)return;p.teleportTo(l,work.getX()+.5,work.getY()+1,work.getZ()+2.5,0,0);p.getAbilities().flying=true;p.onUpdateAbilities();
                check(ChefProgress.xp(p)>=3500_000_000L,"old skill lost");var persisted=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);check(persisted.getLong("harvesttrade_test_wallet")==331,"old balance lost");for(var product:FoodMarket.Product.values())check(MentorRules.knows(persisted,product.id),"old knowledge lost");
                check(p.getInventory().items.stream().anyMatch(s->FoodProvenance.get(l).verify(s).isPresent()),"old signed food lost");pass("0.2.7 test save upgraded: skill, 331-coin wallet, knowledge and manual signatures preserved");recipes(p);if(Files.exists(Minecraft.getInstance().gameDirectory.toPath().resolve("remaining-slicer.flag"))){slicerEntity=l.getBlockEntity(slicer);sliceIn=inventory(l.getBlockEntity(sliceBasin),"getInputInventory");sliceOut=inventory(l.getBlockEntity(sliceBasin),"getOutputInventory");clear(sliceIn);clear(sliceOut);sliceIn.setStackInSlot(0,new ItemStack(Items.BEEF));phaseTick=ticks;phase=6;return;}if(Files.exists(Minecraft.getInstance().gameDirectory.toPath().resolve("resume-machines.flag"))){put(l,mill,"create:millstone");millEntity=l.getBlockEntity(mill);millIn=(IItemHandlerModifiable)millEntity.getClass().getField("inputInv").get(millEntity);millOut=(IItemHandlerModifiable)millEntity.getClass().getField("outputInv").get(millEntity);millIn.setStackInSlot(0,new ItemStack(Items.WHEAT));phaseTick=ticks;phase=3;return;}
                var egg=server.getRecipeManager().byKey(ResourceLocation.tryParse("farmersdelight:egg_sandwich")).orElseThrow();var grid=new TransientCraftingContainer(p.inventoryMenu,3,3);for(int i=0;i<egg.getIngredients().size();i++)grid.setItem(i,egg.getIngredients().get(i).getItems()[0].copy());
                @SuppressWarnings("unchecked") var craft=(Recipe<net.minecraft.world.inventory.CraftingContainer>)egg;check(craft.matches(grid,l),"vanilla egg craft mismatch");long xp=ChefProgress.xp(p);var external=craft.assemble(grid,server.registryAccess());var origin=FoodProvenance.get(l).assess(external);check(origin.origin()==FoodProvenance.Origin.ALLOWED_AUTOMATIC && origin.quality().orElseThrow()==FoodMarket.Quality.C && FoodProvenance.get(l).verify(external).isEmpty() && ChefProgress.xp(p)==xp,"external egg policy");
                var forged=FoodProvenance.get(l).seal(stack("farmersdelight:egg_sandwich"),FoodMarket.Quality.S);forged.getOrCreateTag().getCompound(FoodProvenance.TAG).putString("Quality","A");check(FoodProvenance.get(l).assess(forged).origin()==FoodProvenance.Origin.INVALID,"forgery fallback");
                var swapped=FoodProvenance.get(l).seal(stack("farmersdelight:egg_sandwich"),FoodMarket.Quality.S);var beef=stack("farmersdelight:beef_stew");beef.setTag(swapped.getTag().copy());check(FoodProvenance.get(l).assess(beef).origin()==FoodProvenance.Origin.INVALID,"cross-dish proof");check(FoodProvenance.get(l).assess(stack("farmersdelight:mixed_salad")).origin()==FoodProvenance.Origin.UNCONFIRMED,"legacy unmarked salad");pass("Actual vanilla egg assemble: external C, no chef XP/manual proof; forged and cross-dish proofs rejected");
                var offer=Mentor.offers.stream().filter(o->o.id().equals("beginner")).findFirst().orElseThrow();var available=Mentor.class.getDeclaredMethod("available",ServerPlayer.class,Mentor.Offer.class);available.setAccessible(true);check((boolean)available.invoke(null,p,offer),"disabled recipes removed book availability");var bookFactory=Mentor.class.getDeclaredMethod("book",ServerPlayer.class,Mentor.Offer.class);bookFactory.setAccessible(true);var book=(ItemStack)bookFactory.invoke(null,p,offer);p.setItemInHand(InteractionHand.MAIN_HAND,book);book.getItem().use(l,p,InteractionHand.MAIN_HAND);phase=1;return;
            }
            if(phase==1){if(!bookSeen)return;closeBook=true;check(p.getMainHandItem().is(Mentor.BOOK.get()),"book consumed");pass("Signed cookbook opened real reading screen after external recipes were removed");manual(p);return;}
            if(phase==2){if(kitchen.state()==1 && l.getGameTime()-kitchen.startTick()>=11)act(p,3);if(kitchen.state()!=2)return;int total=0;for(int i=0;i<4;i++)total+=kitchen.output.getItem(i).getCount();check(total==64,"wrong cooked batch");check(FoodProvenance.get(l).assess(kitchen.output.getItem(0)).origin()==FoodProvenance.Origin.MANUAL,"manual proof lost");check(ChefProgress.xp(p)>beforeXp,"no cooking XP");long once=ChefProgress.xp(p);kitchen.act(p,new Cooking.Action(kitchen.containerId,kitchen.token,seq-1,scenario%2==1?3:6));check(ChefProgress.xp(p)==once,"duplicate cooking XP");pass("Manual "+DISH[scenario/2]+" mode="+(scenario%2==1?"careful":"normal")+" portions=64, valid manual proof and XP, replay rejected");p.closeContainer();scenario++;if(scenario<8){manual(p);return;}
                // Actual consumption exercises Farmer's Delight's unchanged bowl return path.
                var meal=stack("farmersdelight:beef_stew");boolean creative=p.getAbilities().instabuild;p.getAbilities().instabuild=false;var returned=meal.finishUsingItem(l,p);p.getAbilities().instabuild=creative;check(returned.is(Items.BOWL),"stew did not return bowl");pass("Actual Farmer's Delight meal finishUsingItem returned bowl");
                put(l,mill,"create:millstone");millEntity=l.getBlockEntity(mill);millIn=(IItemHandlerModifiable)millEntity.getClass().getField("inputInv").get(millEntity);millOut=(IItemHandlerModifiable)millEntity.getClass().getField("outputInv").get(millEntity);millIn.setStackInSlot(0,new ItemStack(Items.WHEAT));phaseTick=ticks;phase=3;return;
            }
            if(phase==3){speed(millEntity);check(ticks-phaseTick<600,"millstone actual output timeout");if(count(millOut,item("create:wheat_flour"))==0)return;pass("Actual rotating Create millstone turned wheat into flour");
                put(l,basin,"create:basin");put(l,mixer,"create:mechanical_mixer");mixerEntity=l.getBlockEntity(mixer);mixIn=inventory(l.getBlockEntity(basin),"getInputInventory");mixOut=inventory(l.getBlockEntity(basin),"getOutputInventory");mixIn.setStackInSlot(0,new ItemStack(item("create:wheat_flour"),3));l.getBlockEntity(basin).getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER).orElseThrow(()->new IllegalStateException("basin fluid handler")).fill(new net.minecraftforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER,1000),net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                var depot=work.offset(16,0,0);put(l,depot,"create:depot");depotEntity=l.getBlockEntity(depot);var deploy=depot.above(2);var deployState=ForgeRegistries.BLOCKS.getValue(ResourceLocation.tryParse("create:deployer")).defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING,Direction.DOWN);l.setBlockAndUpdate(deploy,deployState);deployerEntity=l.getBlockEntity(deploy);depotEntity.getClass().getMethod("setHeldItem",ItemStack.class).invoke(depotEntity,new ItemStack(Items.BREAD));beforeXp=ChefProgress.xp(p);phaseTick=ticks;phase=4;return;
            }
            if(phase==4){speed(mixerEntity);speed(deployerEntity);var deployPlayer=(ServerPlayer)deployerEntity.getClass().getMethod("getPlayer").invoke(deployerEntity);if(deployPlayer!=null && deployPlayer.getMainHandItem().isEmpty())deployPlayer.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(item("farmersdelight:fried_egg"),64));if(ticks%20==0)l.getBlockEntity(basin).getClass().getMethod("notifyChangeOfContents").invoke(l.getBlockEntity(basin));check(ticks-phaseTick<800,"mixer/deployer output timeout");var egg=(ItemStack)depotEntity.getClass().getMethod("getHeldItem").invoke(depotEntity);if(egg.is(item("farmersdelight:egg_sandwich"))){var a=FoodProvenance.get(l).assess(egg);check(a.origin()==FoodProvenance.Origin.ALLOWED_AUTOMATIC && a.quality().orElseThrow()==FoodMarket.Quality.C && FoodProvenance.get(l).verify(egg).isEmpty(),"actual machine quality policy");eggMade=true;}if(!eggMade || count(mixOut,item("farmersdelight:wheat_dough"))+count(mixIn,item("farmersdelight:wheat_dough"))+count(mixOut,item("create:dough"))+count(mixIn,item("create:dough"))==0)return;check(ChefProgress.xp(p)==beforeXp,"machine awarded XP");pass("Actual rotating Create mixer produced dough from flour/water; actual Central Kitchen deployer completed egg sandwich: C, no manual proof, no chef XP");
                clear(mixIn);clear(mixOut);var heatState=ForgeRegistries.BLOCKS.getValue(ResourceLocation.tryParse("create:blaze_burner")).defaultBlockState();for(net.minecraft.world.level.block.state.properties.Property property:heatState.getProperties())if(property.getValue("kindled").isPresent())heatState=heatState.setValue(property,(Comparable)property.getValue("kindled").get());l.setBlockAndUpdate(basin.below(),heatState);var burner=l.getBlockEntity(basin.below());var fuel=burner.getClass().getDeclaredMethod("tryUpdateFuel",ItemStack.class,boolean.class,boolean.class);fuel.setAccessible(true);check((boolean)fuel.invoke(burner,new ItemStack(Items.COAL_BLOCK),false,false),"burner fuel refused");check(burner.getClass().getMethod("getHeatLevelFromBlock").invoke(burner).toString().equals("KINDLED"),"not properly heated");var stew=Cooking.choices(p).stream().filter(c->c.pot()).findFirst().orElseThrow();fill(mixIn,stew.inputs());phaseTick=ticks;phase=5;return;
            }
            if(phase==5){speed(mixerEntity);if(ticks%20==0)l.getBlockEntity(basin).getClass().getMethod("notifyChangeOfContents").invoke(l.getBlockEntity(basin));if(ticks-phaseTick<300)return;check(count(mixOut,item("farmersdelight:beef_stew"))+count(mixIn,item("farmersdelight:beef_stew"))==0,"mixer produced forbidden stew");pass("Actual heated mixer with stew ingredients produced no forbidden meal");
                put(l,sliceBasin,"create:basin");put(l,slicer,"sliceanddice:slicer");slicerEntity=l.getBlockEntity(slicer);slicerEntity.getClass().getMethod("setHeldItem",ItemStack.class).invoke(slicerEntity,stack("farmersdelight:iron_knife"));sliceIn=inventory(l.getBlockEntity(sliceBasin),"getInputInventory");sliceOut=inventory(l.getBlockEntity(sliceBasin),"getOutputInventory");sliceIn.setStackInSlot(0,new ItemStack(Items.BEEF));phaseTick=ticks;phase=6;return;
            }
            if(phase==6){speed(slicerEntity);if(ticks%20==0)l.getBlockEntity(sliceBasin).getClass().getMethod("notifyChangeOfContents").invoke(l.getBlockEntity(sliceBasin));check(ticks-phaseTick<800,"slicer raw processing timeout");if(count(sliceOut,item("farmersdelight:minced_beef"))+count(sliceIn,item("farmersdelight:minced_beef"))==0)return;pass("Actual rotating Slice & Dice slicer with knife produced minced beef");
                p.closeContainer();var assembly=server.getRecipeManager().byKey(ResourceLocation.tryParse("create_central_kitchen:sequenced_assembly/egg_sandwich")).orElseThrow();var pool=(java.util.List)assembly.getClass().getField("resultPool").get(assembly);var output=Class.forName("com.simibubi.create.content.processing.recipe.ProcessingOutput").getConstructor(ItemStack.class,float.class).newInstance(stack("farmersdelight:beef_stew"),0.001f);pool.add(output);check(ProductionControl.filter(server.getRecipeManager(),server.registryAccess(),"secondary-result-test").contains(assembly.getId().toString()),"weighted forbidden byproduct bypass");pass("Actual Create weighted resultPool: forbidden secondary output blocked");var configFile=net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve("harvesttrade-production.json");var document=com.google.gson.JsonParser.parseString(Files.readString(configFile)).getAsJsonObject();document.getAsJsonObject("items").addProperty("minecraft:apple","BASIC_INGREDIENT");Files.writeString(configFile,new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(document));phase=7;server.reloadResources(server.getPackRepository().getSelectedIds()).whenComplete((unused,error)->{if(error!=null)failure=error;else reloaded=true;});return;
            }
            if(phase==7){if(!reloaded)return;recipes(p);check(Cooking.choices(p).size()==4,"reload lost manual layouts");check(ProductionControl.config.category("minecraft:apple")==ProductionRules.Category.BASIC_INGREDIENT,"configuration reload ignored");pass("Actual datapack and changed configuration reload: blocked dynamic recipes stay absent, book/manual sources survive");
                open(p,false);var c=Cooking.choices(p).stream().filter(v->v.result().is(item("farmersdelight:chicken_sandwich"))).findFirst().orElseThrow();for(int i=0;i<9;i++)if(!c.inputs().get(i).isEmpty())kitchen.inputs.setItem(i,c.inputs().get(i).getItems()[0].copy());var persisted=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).copy();var restricted=persisted.copy();restricted.remove("harvesttrade_knowledge");p.getPersistentData().put(Player.PERSISTED_NBT_TAG,restricted);long xp=ChefProgress.xp(p);kitchen.broadcastChanges();check(kitchen.choice()==null,"unknown recipe preview");act(p,6);act(p,2);check(kitchen.state()!=1 && ChefProgress.xp(p)==xp,"knowledge bypass");p.getPersistentData().put(Player.PERSISTED_NBT_TAG,persisted);int occupied=0,empty=0;while(c.inputs().get(occupied).isEmpty())occupied++;while(!c.inputs().get(empty).isEmpty())empty++;kitchen.inputs.setItem(empty,kitchen.inputs.removeItemNoUpdate(occupied));kitchen.broadcastChanges();check(kitchen.choice()==null,"wrong layout preview");act(p,6);act(p,2);check(kitchen.state()!=1 && ChefProgress.xp(p)==xp,"wrong layout bypass");p.closeContainer();pass("Both modes still reject unknown recipes and wrong placement after P6 reload");pass("COMPLETE");done=true;}
        }catch(Throwable ex){failure=ex;com.mojang.logging.LogUtils.getLogger().error("P6_GAME SERVER FAIL phase="+phase,ex);}
    }
}
