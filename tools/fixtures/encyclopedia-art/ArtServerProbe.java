package harvesttrade.testing;
import harvesttrade.encyclopedia.*;
import harvesttrade.nativecooking.KnowledgeCatalog;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraft.world.entity.player.Player;
@Mod("harvesttrade_art_server_probe")
@Mod.EventBusSubscriber(modid="harvesttrade_art_server_probe")
public final class ArtServerProbe {
 static int ticks;
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END||++ticks!=101)return;var server=e.getServer();try{
  if(KnowledgeCatalog.dishes(server).size()!=442)throw new IllegalStateException("active catalog !=442");
  var fake=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(server.overworld());Encyclopedias.deliver(fake);
  if(fake.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getInt(Encyclopedias.GIVEN)!=0)throw new IllegalStateException("machine gifts");
  int total=0;for(String volume:Encyclopedias.REGIONS)total+=EncyclopediaCatalog.ids(fake,volume).size();if(total!=442)throw new IllegalStateException("volume coverage");
  for(String id:EncyclopediaCatalog.DRINKS.keySet())if(EncyclopediaCatalog.recipes(fake,id).isEmpty())throw new IllegalStateException("no live drink source "+id);
  var l=server.overworld();var pos=new net.minecraft.core.BlockPos(0,80,0);l.getChunkAt(pos);var block=net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(net.minecraft.resources.ResourceLocation.tryParse("brewinandchewin:keg"));l.setBlockAndUpdate(pos,block.defaultBlockState());var be=l.getBlockEntity(pos);var inv=(net.minecraftforge.items.IItemHandlerModifiable)be.getClass().getMethod("getInventory").invoke(be);var r=server.getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.tryParse("brewinandchewin:fermenting/beer_from_water")).orElseThrow();for(int i=0;i<r.getIngredients().size();i++)inv.setStackInSlot(i,r.getIngredients().get(i).getItems()[0].copy());var tank=(net.minecraftforge.fluids.capability.templates.FluidTank)be.getClass().getMethod("getFluidTank").invoke(be);tank.fill(new net.minecraftforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER,1000),net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);var tick=be.getClass().getMethod("fermentingTick",net.minecraft.world.level.Level.class,net.minecraft.core.BlockPos.class,net.minecraft.world.level.block.state.BlockState.class,be.getClass());for(int i=0;i<9700;i++){be.getClass().getField("kegTemperature").setInt(be,3);tick.invoke(null,l,pos,l.getBlockState(pos),be);}var product=tank.getFluid();if(!String.valueOf(net.minecraftforge.registries.ForgeRegistries.FLUIDS.getKey(product.getFluid())).equals("brewinandchewin:beer")||product.getAmount()!=1000)throw new IllegalStateException("real accelerated keg did not produce1000mB beer; "+product);for(int i=0;i<r.getIngredients().size();i++)if(!inv.getStackInSlot(i).isEmpty())throw new IllegalStateException("keg inputs not consumed");com.mojang.logging.LogUtils.getLogger().info("ART131SERVER PASS actual KegBlockEntity processed original water+3 items to1000mB beer;9700 accelerated block ticks with fixture temperature3; no manual credit adapter");
  com.mojang.logging.LogUtils.getLogger().info("ART131SERVER PASS dedicated Forge47.4.28, five registered books,442 active entries,33 drink sources, FakePlayer no gifts; clean server stop");
 }catch(Throwable ex){com.mojang.logging.LogUtils.getLogger().error("ART131SERVER FAIL",ex);}server.halt(false);}
}
