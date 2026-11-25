package harvesttrade.encyclopedia;

import java.util.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

/** Read-only adapter for the pinned BnC recipe API. No machine output becomes manual credit. */
public final class BrewingView {
 public static boolean ferment(Recipe<?> r){return r.getClass().getName().equals("umpaz.brewinandchewin.common.crafting.KegFermentingRecipe");}
 public static boolean pouring(Recipe<?> r){return r.getClass().getName().equals("umpaz.brewinandchewin.common.crafting.KegPouringRecipe");}
 static Object call(Recipe<?> r,String method)throws ReflectiveOperationException{return r.getClass().getMethod(method).invoke(r);}
 public static boolean fills(Recipe<?> r){try{return pouring(r) && (boolean)call(r,"canFill");}catch(ReflectiveOperationException e){return false;}}
 public static Fluid output(Recipe<?> r){try{return (Fluid)call(r,ferment(r)?"getResultFluid":"getRawFluid");}catch(ReflectiveOperationException e){return null;}}
 static String id(Fluid f){return String.valueOf(ForgeRegistries.FLUIDS.getKey(f));}
 static EncyclopediaData.Fluid fluid(Fluid f,int amount,boolean out){return new EncyclopediaData.Fluid(id(f),amount,out);}
 public record Details(String layout,List<EncyclopediaData.Fluid> fluids,int ticks,int temperature,int portions,String container){}
 public static Details details(Recipe<?> r,List<Recipe<?>> sources)throws ReflectiveOperationException {
  if(pouring(r) && fills(r)) {
   ItemStack container=(ItemStack)call(r,"getContainer");
   return new Details("pouring",List.of(fluid(output(r),(int)call(r,"getAmount"),false)),0,0,1,container.isEmpty()?"":String.valueOf(ForgeRegistries.ITEMS.getKey(container.getItem())));
  }
  if(!ferment(r))return null;
  FluidStack input=(FluidStack)call(r,"getFluidIngredient");int amount=(int)call(r,"getAmount");
  var fluids=new ArrayList<EncyclopediaData.Fluid>();if(!input.isEmpty())fluids.add(fluid(input.getFluid(),input.getAmount(),false));
  var result=output(r);if(result==null)return null;fluids.add(fluid(result,amount,true));
  int portions=0;String container="";
  for(var pouring:sources)if(fills(pouring) && output(pouring)==result){int per=(int)call(pouring,"getAmount");if(per>0 && amount%per==0){portions=amount/per;ItemStack stack=(ItemStack)call(pouring,"getContainer");container=String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem()));break;}}
  return new Details("keg",List.copyOf(fluids),(int)call(r,"getFermentTime"),(int)call(r,"getTemperature"),portions,container);
 }
 private BrewingView(){}
}
