package harvesttrade.p6physical;

import java.nio.file.*;
import java.util.*;
import com.google.gson.*;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.*;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import harvesttrade.production.*;

/** Destructive fixture for a NEW isolated world only; never included in the release. */
@Mod("harvesttrade_p6_physical")
@Mod.EventBusSubscriber(modid="harvesttrade_p6_physical")
public final class P6PhysicalProbe {
    static final Path root=Path.of(System.getProperty("htp6.root"));
    static final Gson gson=new GsonBuilder().setPrettyPrinting().create();
    static final List<Map<String,Object>> cases=new ArrayList<>();
    static final List<BlockEntity> rotating=new ArrayList<>();
    static final Set<String> phases=new TreeSet<>();
    static final Set<BlockPos> emptiedHoppers=new HashSet<>();
    static final Map<String,Object> result=new LinkedHashMap<>();
    static final String[] crafts={"egg_sandwich","mixed_salad","chicken_sandwich","four_control"};
    static final BlockPos craftBase=new BlockPos(0,100,0),mixBase=new BlockPos(20,100,0),sliceBase=new BlockPos(40,100,0),deployBase=new BlockPos(60,100,0);
    static final BlockPos potBase=new BlockPos(68,100,0);
    static final boolean supplement=Boolean.getBoolean("htp6.supplement");
    static int tick,at,phase,craftIndex,expectedIngredients,craftHopperFed;
    static boolean done,reloaded;
    static volatile Throwable reloadFailure;
    static BlockPos output,basin,sliceBasin;
    static List<BlockPos> crafterPositions=new ArrayList<>(),hopperPositions=new ArrayList<>();
    static Recipe<?> source;
    static void check(boolean b,String why){if(!b)throw new IllegalStateException(why);}
    static ResourceLocation id(String s){return new ResourceLocation(s);}
    static ItemStack stack(String s){return new ItemStack(ForgeRegistries.ITEMS.getValue(id(s)));}
    static void put(ServerLevel l,BlockPos p,String block){l.setBlockAndUpdate(p,ForgeRegistries.BLOCKS.getValue(id(block)).defaultBlockState());}
    static IItemHandler inv(BlockEntity b,Direction d){return b.getCapability(ForgeCapabilities.ITEM_HANDLER,d).orElseThrow(()->new IllegalStateException("missing inventory "+b.getBlockPos()));}
    static IItemHandlerModifiable nativeInv(BlockEntity b,String method)throws Exception{return (IItemHandlerModifiable)b.getClass().getMethod(method).invoke(b);}
    static int count(IItemHandler h,String item){int n=0;for(int s=0;s<h.getSlots();s++)if(h.getStackInSlot(s).is(stack(item).getItem()))n+=h.getStackInSlot(s).getCount();return n;}
    static int countContainer(ServerLevel l,BlockPos p,String item){return count(inv(l.getBlockEntity(p),null),item);}
    static void record(String name,Map<String,Object> values)throws Exception {var c=new LinkedHashMap<String,Object>();c.put("name",name);c.put("status","PASS");c.putAll(values);cases.add(c);result.put("cases",cases);write();com.mojang.logging.LogUtils.getLogger().info("P6_PHYSICAL PASS {} {}",name,values);}
    static void write()throws Exception {Files.writeString(root.resolve("p6-physical-results.json"),gson.toJson(result));}
    static void speed(BlockEntity b,float rpm)throws Exception {b.getClass().getMethod("setSpeed",float.class).invoke(b,rpm);}
    @SuppressWarnings({"rawtypes","unchecked"})
    static BlockState crafterState(Direction target)throws Exception {
        var state=ForgeRegistries.BLOCKS.getValue(id("create:mechanical_crafter")).defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH);
        var method=Class.forName("com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlock").getMethod("getTargetDirection",BlockState.class);
        for(var property:state.getProperties())if(property.getName().equals("pointing"))for(Object value:property.getPossibleValues()){
            var candidate=state.setValue((Property)property,(Comparable)value);
            if(method.invoke(null,candidate)==target)return candidate;
        }
        throw new IllegalStateException("crafter target "+target);
    }
    static void setupCraft(ServerLevel l)throws Exception {
        for(var p:BlockPos.betweenClosed(craftBase.offset(-2,-6,-2),craftBase.offset(7,3,3)))l.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());
        for(var entity:l.getEntitiesOfClass(ItemEntity.class,new AABB(craftBase).inflate(15)))entity.discard();
        rotating.clear();crafterPositions.clear();hopperPositions.clear();phases.clear();emptiedHoppers.clear();craftHopperFed=0;
        source=ProductionControl.source(l.getServer().getRecipeManager(),id(craftIndex==3?"p6physical:crafter_four_control":"farmersdelight:"+crafts[craftIndex])).orElseThrow();
        check(source instanceof ShapelessRecipe,"fixture expects an original shapeless source, not a guessed shaped layout");
        var inputs=source.getIngredients().stream().filter(i->!i.isEmpty()).toList();expectedIngredients=inputs.size();
        // Shapeless recipe: full upper rows and a right-aligned final row; every occupied slot has a real hopper.
        int rows=(inputs.size()+2)/3,n=0;
        for(int row=0;row<rows;row++){
            int amount=Math.min(3,inputs.size()-n),start=3-amount;
            for(int x=start;x<3;x++){
                var p=craftBase.offset(x,-row,0);l.setBlockAndUpdate(p,crafterState(x==2?Direction.DOWN:Direction.EAST));
                crafterPositions.add(p);rotating.add(l.getBlockEntity(p));
                // Alternate front/back per row so a lower hopper cannot pull another row's ingredient.
                var hp=row%2==0?p.south():p.north();l.setBlockAndUpdate(hp,Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING,row%2==0?Direction.NORTH:Direction.SOUTH));hopperPositions.add(hp);
                ((HopperBlockEntity)l.getBlockEntity(hp)).setItem(0,inputs.get(n++).getItems()[0].copyWithCount(1));
            }
        }
        var end=craftBase.offset(2,1-rows,0);put(l,end.below(),"minecraft:chest");
        l.setBlockAndUpdate(end.below(2),Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING,Direction.EAST));
        output=end.below(2).east();put(l,output,"minecraft:chest");at=tick;
    }
    static Map<String,Object> crafterSnapshot(ServerLevel l){var out=new LinkedHashMap<String,Object>();for(var p:crafterPositions)out.put(p.toShortString(),l.getBlockEntity(p).saveWithFullMetadata().toString());return out;}
    static void setupMixer(ServerLevel l)throws Exception {
        rotating.clear();basin=mixBase;put(l,basin,"create:basin");put(l,basin.above(2),"create:mechanical_mixer");rotating.add(l.getBlockEntity(basin.above(2)));
        // A real hopper inserts the tag variant. Water enters the real basin fluid capability.
        l.setBlockAndUpdate(basin.west(),Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING,Direction.EAST));
        ((HopperBlockEntity)l.getBlockEntity(basin.west())).setItem(0,stack("minecraft:diorite"));
        l.getBlockEntity(basin).getCapability(ForgeCapabilities.FLUID_HANDLER).orElseThrow(()->new IllegalStateException("missing fluid capability")).fill(new FluidStack(Fluids.WATER,100),IFluidHandler.FluidAction.EXECUTE);at=tick;
    }
    static void clearBasin(ServerLevel l,BlockPos p)throws Exception {for(String name:List.of("getInputInventory","getOutputInventory")){var h=nativeInv(l.getBlockEntity(p),name);for(int i=0;i<h.getSlots();i++)h.setStackInSlot(i,ItemStack.EMPTY);}var f=l.getBlockEntity(p).getCapability(ForgeCapabilities.FLUID_HANDLER).orElseThrow(()->new IllegalStateException("missing fluid capability"));for(int i=0;i<8;i++)f.drain(1000,IFluidHandler.FluidAction.EXECUTE);}
    static int basinCount(ServerLevel l,BlockPos p,String item)throws Exception {return count(nativeInv(l.getBlockEntity(p),"getInputInventory"),item)+count(nativeInv(l.getBlockEntity(p),"getOutputInventory"),item);}
    static void mixerInput(ServerLevel l,String item)throws Exception {clearBasin(l,basin);((HopperBlockEntity)l.getBlockEntity(basin.west())).setItem(0,stack(item));l.getBlockEntity(basin).getCapability(ForgeCapabilities.FLUID_HANDLER).orElseThrow(()->new IllegalStateException("missing fluid capability")).fill(new FluidStack(Fluids.WATER,100),IFluidHandler.FluidAction.EXECUTE);at=tick;}
    static void notifyBasin(ServerLevel l,BlockPos p)throws Exception {l.getBlockEntity(p).getClass().getMethod("notifyChangeOfContents").invoke(l.getBlockEntity(p));}
    static void assertNoOutput(ServerLevel l,String expectedInput)throws Exception {check(basinCount(l,basin,"farmersdelight:beef_stew")==0,"forbidden chance output");check(basinCount(l,basin,expectedInput)==1,"blocked recipe consumed input");var f=l.getBlockEntity(basin).getCapability(ForgeCapabilities.FLUID_HANDLER).orElseThrow(()->new IllegalStateException("missing fluid capability"));int water=0;for(int i=0;i<f.getTanks();i++){check(f.getFluidInTank(i).getFluid()!=Fluids.LAVA,"restricted fluid produced");if(f.getFluidInTank(i).getFluid()==Fluids.WATER)water+=f.getFluidInTank(i).getAmount();}check(water==100,"blocked recipe consumed fluid");}
    static void potInputs(ServerLevel l,boolean forbidden)throws Exception {
        var top=(HopperBlockEntity)l.getBlockEntity(potBase.above());top.clearContent();
        var list=forbidden?List.of("minecraft:beef","minecraft:carrot","minecraft:potato"):List.of("minecraft:carrot","minecraft:potato","minecraft:beetroot","farmersdelight:cabbage");
        for(int i=0;i<list.size();i++)top.setItem(i,stack(list.get(i)));
        var bowls=(HopperBlockEntity)l.getBlockEntity(potBase.north());bowls.setItem(0,new ItemStack(Items.BOWL));at=tick;
    }
    static void setupPot(ServerLevel l)throws Exception {
        rotating.clear();for(var p:BlockPos.betweenClosed(potBase.offset(-2,-3,-2),potBase.offset(3,3,2)))l.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());
        put(l,potBase.below(2),"minecraft:campfire");
        l.setBlockAndUpdate(potBase.below(),Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING,Direction.EAST));put(l,potBase.below().east(),"minecraft:chest");
        put(l,potBase,"farmersdelight:cooking_pot");put(l,potBase.above(),"minecraft:hopper");
        l.setBlockAndUpdate(potBase.north(),Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING,Direction.SOUTH));potInputs(l,false);
    }
    static void finish(net.minecraft.server.MinecraftServer server)throws Exception {result.put("status","PASS within recorded scope");write();done=true;server.saveEverything(true,true,true);server.halt(false);}
    @SubscribeEvent public static void server(TickEvent.ServerTickEvent event){
        if(event.phase!=TickEvent.Phase.END||done)return;tick++;var server=event.getServer();var l=server.overworld();
        try {
            check(tick<6500,"fixture deadline phase="+phase);if(reloadFailure!=null)throw new IllegalStateException(reloadFailure);
            for(var b:rotating)if(!b.isRemoved())speed(b,b.getClass().getName().contains("Slicer")?-128f:128f);
            if(tick%20==0&&basin!=null)notifyBasin(l,basin);
            if(tick%20==0&&sliceBasin!=null)notifyBasin(l,sliceBasin);
            if(phase==0){if(tick<60)return;result.put("schema",1);result.put("status","RUNNING");result.put("platform","Minecraft 1.20.1 / Forge 47.4.28 / Java17 / Create6.0.8");result.put("sourceCommit","16b1a7a");result.put("power","diagnostic setSpeed +/-128 RPM; real block entities, world ticks, recipes and hopper transfers");
                for(int x=-1;x<=4;x++)for(int z=-1;z<=1;z++)l.setChunkForced(x,z,true);
                result.put("supplementOnly",supplement);check(!net.minecraftforge.fml.ModList.get().isLoaded("numismatics"),"unexpected Numismatics");if(supplement)craftIndex=3;setupCraft(l);phase=1;return;}
            if(phase==1){for(var p:crafterPositions)phases.add(l.getBlockEntity(p).saveWithFullMetadata().getString("Phase"));for(var hp:hopperPositions)if(((HopperBlockEntity)l.getBlockEntity(hp)).isEmpty())emptiedHoppers.add(hp);
                if(tick-at<260)return;check(emptiedHoppers.size()==hopperPositions.size(),"crafter input hoppers never transferred "+emptiedHoppers+" phases="+phases);
                boolean positive=craftIndex==0||craftIndex==3;int made=countContainer(l,output,positive?"farmersdelight:egg_sandwich":"farmersdelight:"+crafts[craftIndex]);
                check(phases.contains("ASSEMBLING")||phases.contains("EXPORTING")||phases.contains("CRAFTING"),"no physical crafter cycle "+crafterSnapshot(l));
                check(positive?made>0:made==0,"crafter policy/output "+crafts[craftIndex]+" made="+made+" "+crafterSnapshot(l));
                if(!positive){String forbidden="farmersdelight:"+crafts[craftIndex];for(var p:crafterPositions)check(!l.getBlockEntity(p).saveWithFullMetadata().toString().contains(forbidden),"forbidden output inside crafter");for(var hp:hopperPositions)check(countContainer(l,hp,forbidden)==0,"forbidden output inside input hopper");for(var entity:l.getEntitiesOfClass(ItemEntity.class,new AABB(craftBase).inflate(15)))check(!entity.getItem().is(stack(forbidden).getItem()),"forbidden output ejected");check(countContainer(l,output.west().above(),forbidden)==0,"forbidden output in intermediate chest");}
                if(positive){var egg=inv(l.getBlockEntity(output),null).getStackInSlot(0);check(harvesttrade.cooking.FoodProvenance.get(l).verify(egg).isEmpty(),"machine forged manual signature");check(harvesttrade.cooking.FoodProvenance.get(l).assess(egg).quality().orElseThrow()==harvesttrade.economy.food.FoodMarket.Quality.C,"machine egg not C");}
                record("crafter_"+crafts[craftIndex],Map.of("inputHoppersObservedEmptyAfterTransfer",emptiedHoppers.size(),"ingredients",expectedIngredients,"outputViaVanillaHopper",made,"observedPhases",List.copyOf(phases),"crafterBlocks",crafterPositions.size()));
                craftIndex++;if(supplement){setupPot(l);phase=11;return;}if(craftIndex<crafts.length){setupCraft(l);return;}setupMixer(l);phase=2;return;}
            if(phase==2){check(tick-at<800,"tag/fluid positive mixer timeout");if(basinCount(l,basin,"farmersdelight:egg_sandwich")==0)return;
                record("mixer_tag_fluid_positive",Map.of("tagVariant","minecraft:diorite","waterConsumedMb",100,"eggOutput",basinCount(l,basin,"farmersdelight:egg_sandwich"),"inputViaVanillaHopper",true));
                check(server.getRecipeManager().byKey(id("p6physical:chance_forbidden")).isEmpty(),"chance recipe retained");mixerInput(l,"minecraft:clay_ball");phase=3;return;}
            if(phase==3){if(tick-at<260)return;assertNoOutput(l,"minecraft:clay_ball");record("mixer_chance_forbidden",Map.of("forbiddenSideChance",0.001,"inputAndWaterUnconsumed",true,"worldTicks",tick-at));
                check(server.getRecipeManager().byKey(id("p6physical:fluid_forbidden")).isEmpty(),"restricted-fluid recipe retained");mixerInput(l,"minecraft:snowball");phase=4;return;}
            if(phase==4){if(tick-at<260)return;assertNoOutput(l,"minecraft:snowball");record("mixer_restricted_fluid",Map.of("restrictedOutput","minecraft:lava","inputAndWaterUnconsumed",true,"worldTicks",tick-at));
                clearBasin(l,basin);phase=5;server.reloadResources(server.getPackRepository().getSelectedIds()).whenComplete((unused,error)->{reloadFailure=error;reloaded=error==null;});return;}
            if(phase==5){if(!reloaded)return;check(server.getRecipeManager().byKey(id("p6physical:chance_forbidden")).isEmpty(),"chance returned after reload");check(server.getRecipeManager().byKey(id("p6physical:fluid_forbidden")).isEmpty(),"fluid returned after reload");check(server.getRecipeManager().byKey(id("sliceanddice:cooking/farmersdelight/cooking/beef_stew_0")).isEmpty(),"dynamic stew returned");mixerInput(l,"minecraft:granite");phase=6;return;}
            if(phase==6){check(tick-at<800,"post reload tag positive timeout");if(basinCount(l,basin,"farmersdelight:egg_sandwich")==0)return;record("reload_tag_fluid_positive",Map.of("tagVariant","minecraft:granite","forbiddenChanceAndFluidStillAbsent",true,"dynamicStewAbsent",true,"eggOutput",basinCount(l,basin,"farmersdelight:egg_sandwich")));
                // New dynamic FD cutting recipes are converted by Slice & Dice at the normal tag event.
                rotating.clear();sliceBasin=sliceBase;put(l,sliceBasin,"create:basin");put(l,sliceBasin.above(2),"sliceanddice:slicer");var slicer=l.getBlockEntity(sliceBasin.above(2));slicer.getClass().getMethod("setHeldItem",ItemStack.class).invoke(slicer,stack("farmersdelight:iron_knife"));rotating.add(slicer);nativeInv(l.getBlockEntity(sliceBasin),"getInputInventory").setStackInSlot(0,stack("minecraft:paper"));at=tick;phase=7;return;}
            if(phase==7){check(tick-at<800,"dynamic slicer positive timeout");if(basinCount(l,sliceBasin,"farmersdelight:egg_sandwich")==0)return;record("slicer_dynamic_positive",Map.of("input","minecraft:paper","eggOutput",basinCount(l,sliceBasin,"farmersdelight:egg_sandwich"),"rpm",-128));clearBasin(l,sliceBasin);nativeInv(l.getBlockEntity(sliceBasin),"getInputInventory").setStackInSlot(0,stack("minecraft:book"));at=tick;phase=8;return;}
            if(phase==8){if(tick-at<300)return;check(basinCount(l,sliceBasin,"farmersdelight:beef_stew")==0,"dynamic slicer forbidden side output");check(basinCount(l,sliceBasin,"minecraft:book")==1,"dynamic slicer consumed forbidden input");record("slicer_dynamic_chance_blocked",Map.of("inputUnconsumed",true,"forbiddenSideChance",0.001,"worldTicks",tick-at));
                rotating.clear();put(l,deployBase,"create:depot");l.setBlockAndUpdate(deployBase.above(2),ForgeRegistries.BLOCKS.getValue(id("create:deployer")).defaultBlockState().setValue(BlockStateProperties.FACING,Direction.DOWN));rotating.add(l.getBlockEntity(deployBase.above(2)));
                l.getBlockEntity(deployBase).getClass().getMethod("setHeldItem",ItemStack.class).invoke(l.getBlockEntity(deployBase),stack("minecraft:bread"));
                l.setBlockAndUpdate(deployBase.above(2).north(),Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING,Direction.SOUTH));((HopperBlockEntity)l.getBlockEntity(deployBase.above(2).north())).setItem(0,new ItemStack(stack("farmersdelight:fried_egg").getItem(),2));at=tick;phase=9;return;}
            if(phase==9){check(tick-at<800,"CentralKitchen deployer/hopper timeout");var depot=l.getBlockEntity(deployBase);var made=(ItemStack)depot.getClass().getMethod("getHeldItem").invoke(depot);if(!made.is(stack("farmersdelight:egg_sandwich").getItem()))return;
                var fake=(ServerPlayer)rotating.get(0).getClass().getMethod("getPlayer").invoke(rotating.get(0));check(fake instanceof net.minecraftforge.common.util.FakePlayer,"deployer actor not FakePlayer");check(harvesttrade.cooking.ChefProgress.xp(fake)==0,"deployer awarded chef XP");var persisted=fake.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);check(!harvesttrade.mentor.MentorRules.knows(persisted,"farmersdelight:egg_sandwich"),"deployer gained knowledge");check(harvesttrade.cooking.FoodProvenance.get(l).verify(made).isEmpty(),"deployer manual proof");check(harvesttrade.cooking.FoodProvenance.get(l).assess(made).quality().orElseThrow()==harvesttrade.economy.food.FoodMarket.Quality.C,"deployer egg not C");
                record("central_kitchen_deployer_fakeplayer",Map.of("eggOutput",made.getCount(),"twoEggsViaVanillaHopper",((HopperBlockEntity)l.getBlockEntity(deployBase.above(2).north())).isEmpty(),"fakePlayerClass",fake.getClass().getName(),"chefXP",harvesttrade.cooking.ChefProgress.xp(fake),"manualProof",false));
                // Try the beginning of the original restricted assembly using the same proven working machine.
                depot.getClass().getMethod("setHeldItem",ItemStack.class).invoke(depot,stack("minecraft:bread"));fake.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,stack("minecraft:cooked_chicken"));at=tick;phase=10;return;}
            if(phase==10){if(tick-at<260)return;var depot=l.getBlockEntity(deployBase);var held=(ItemStack)depot.getClass().getMethod("getHeldItem").invoke(depot);check(held.is(Items.BREAD),"restricted CCK assembly started");check(server.getRecipeManager().byKey(id("create_central_kitchen:sequenced_assembly/chicken_sandwich")).isEmpty(),"restricted assembly present");record("central_kitchen_chicken_blocked",Map.of("breadUnconsumed",true,"restrictedIntermediateNotCreated",true,"worldTicks",tick-at));
                setupPot(l);phase=11;return;}
            if(phase==11){check(tick-at<800,"actual hopper/pot positive timeout");int out=countContainer(l,potBase.below().east(),"farmersdelight:vegetable_soup");if(out==0)return;
                check(((HopperBlockEntity)l.getBlockEntity(potBase.above())).isEmpty(),"pot input hopper not emptied");check(harvesttrade.nativecooking.NativeCredits.get(l).owner(l.getBlockEntity(potBase))==null,"automatic pot gained owner");
                record("pot_hopper_positive",Map.of("nativeRecipe","farmersdelight:cooking/vegetable_soup","outputViaVanillaHopper",out,"inputViaTopHopper",true,"bowlsViaSideHopper",true,"heatThroughUnmodifiedHopperConductorTag",true,"manualOwner",false));
                var h=nativeInv(l.getBlockEntity(potBase),"getInventory");for(int i=0;i<h.getSlots();i++)h.setStackInSlot(i,ItemStack.EMPTY);potInputs(l,true);phase=12;return;}
            if(phase==12){if(tick-at<420)return;check(((HopperBlockEntity)l.getBlockEntity(potBase.above())).isEmpty(),"protected ingredients not transferred");var h=nativeInv(l.getBlockEntity(potBase),"getInventory");check(count(h,"minecraft:beef")==1&&count(h,"minecraft:carrot")==1&&count(h,"minecraft:potato")==1,"protected pot consumed hopper input");check(count(h,"farmersdelight:beef_stew")==0&&countContainer(l,potBase.below().east(),"farmersdelight:beef_stew")==0,"protected pot produced stew");check(harvesttrade.nativecooking.NativeCredits.get(l).owner(l.getBlockEntity(potBase))==null,"hopper assigned owner");record("pot_hopper_protected_blocked",Map.of("nativeRecipe","farmersdelight:cooking/beef_stew","inputHopperEmptied",true,"threeInputsUnconsumed",true,"forbiddenOutput",0,"manualOwner",false,"worldTicks",tick-at));setupMixer(l);mixerInput(l,"minecraft:gravel");phase=13;return;}
            if(phase==13){check(tick-at<800,"permitted physical fluid-output control timeout");if(basinCount(l,basin,"minecraft:gravel")!=0||!((HopperBlockEntity)l.getBlockEntity(basin.west())).isEmpty())return;var f=l.getBlockEntity(basin).getCapability(ForgeCapabilities.FLUID_HANDLER).orElseThrow(()->new IllegalStateException("missing fluid capability"));int water=0;for(int i=0;i<f.getTanks();i++)if(f.getFluidInTank(i).getFluid()==Fluids.WATER)water+=f.getFluidInTank(i).getAmount();check(water==50,"allowed fluid output not produced exactly50mB: "+water);record("mixer_permitted_fluid_output",Map.of("inputViaVanillaHopper","minecraft:gravel","waterInputMb",100,"waterOutputMb",water,"restrictedLavaRecipeStillAbsent",server.getRecipeManager().byKey(id("p6physical:fluid_forbidden")).isEmpty()));finish(server);}
        }catch(Throwable failure){result.put("status","FAIL");result.put("phase",phase);result.put("tick",tick);result.put("error",failure.toString());com.mojang.logging.LogUtils.getLogger().error("P6_PHYSICAL FAIL",failure);try{result.put("crafterSnapshot",crafterSnapshot(l));write();}catch(Exception ignored){}done=true;server.halt(false);}
    }
}
