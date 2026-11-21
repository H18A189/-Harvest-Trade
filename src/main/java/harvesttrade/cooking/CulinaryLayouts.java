package harvesttrade.cooking;

import com.google.gson.*;
import harvesttrade.economy.food.FoodMarket;
import java.math.BigDecimal;
import java.nio.file.*;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

/** One data model feeds both the server matcher and the read-only cookbook pages. */
public final class CulinaryLayouts {
    public record Layout(String recipe,List<Integer> cells,List<String> equipment){
        public Layout {cells=List.copyOf(cells);equipment=List.copyOf(equipment);if(cells.size()!=9 || equipment.isEmpty() || equipment.size()>3 || equipment.stream().anyMatch(s->!Set.of("minecraft:crafting_table","farmersdelight:cutting_board","farmersdelight:cooking_pot").contains(s)))throw new IllegalArgumentException("Invalid layout equipment or grid");}
    }
    public record Config(List<Layout> layouts,List<FoodMarket.Quality> normalQuality,List<Integer> accuracyMinimum,BigDecimal normalXp,BigDecimal carefulXp,Map<FoodMarket.Quality,Integer> qualityPricePercent){
        public Config{
            qualityPricePercent=qualityPricePercent==null?defaultPrices():Map.copyOf(qualityPricePercent);
            for(var grade:FoodMarket.Quality.values())if(!qualityPricePercent.containsKey(grade) || qualityPricePercent.get(grade)<1 || qualityPricePercent.get(grade)>10000)throw new IllegalArgumentException("Five quality price percentages in 1..10000 required");
            layouts=List.copyOf(layouts);normalQuality=List.copyOf(normalQuality);accuracyMinimum=List.copyOf(accuracyMinimum);
            if(layouts.size()!=4 || layouts.stream().map(Layout::recipe).distinct().count()!=4 || normalQuality.size()!=7 || normalQuality.contains(FoodMarket.Quality.S) || accuracyMinimum.size()!=5 || accuracyMinimum.get(4)!=0)throw new IllegalArgumentException("Four pilots, seven ordinary grades (without S), and five descending thresholds required");
            for(int i=0;i<5;i++)if(accuracyMinimum.get(i)<0 || accuracyMinimum.get(i)>100 || i>0 && accuracyMinimum.get(i)>=accuracyMinimum.get(i-1))throw new IllegalArgumentException("Invalid accuracy thresholds");
            if(normalXp==null || carefulXp==null || normalXp.signum()<0 || carefulXp.signum()<=0 || normalXp.compareTo(carefulXp)>0 || carefulXp.compareTo(BigDecimal.ONE)>0)throw new IllegalArgumentException("Mode XP must satisfy 0 <= normal <= careful <= 1");
        }
    }
    private static final List<String> TABLE=List.of("minecraft:crafting_table","farmersdelight:cutting_board");
    public static Config config=defaults();
    public static Config defaults(){return new Config(List.of(
        new Layout("farmersdelight:egg_sandwich",List.of(-1,1,-1,-1,0,-1,-1,2,-1),TABLE),
        new Layout("farmersdelight:mixed_salad",List.of(0,1,2,-1,3,-1,-1,-1,-1),TABLE),
        new Layout("farmersdelight:chicken_sandwich",List.of(-1,0,-1,2,1,3,-1,-1,-1),TABLE),
        new Layout("farmersdelight:cooking/beef_stew",List.of(0,1,2,-1,3,-1,-1,-1,-1),List.of("farmersdelight:cooking_pot"))),
        List.of(FoodMarket.Quality.C,FoodMarket.Quality.C,FoodMarket.Quality.B,FoodMarket.Quality.B,FoodMarket.Quality.B,FoodMarket.Quality.A,FoodMarket.Quality.A),List.of(95,80,60,35,0),new BigDecimal("0.6"),BigDecimal.ONE,defaultPrices());}
    public static Map<FoodMarket.Quality,Integer> defaultPrices(){return Map.of(FoodMarket.Quality.S,140,FoodMarket.Quality.A,120,FoodMarket.Quality.B,100,FoodMarket.Quality.C,80,FoodMarket.Quality.D,60);}
    public static void load(){
        try{
            var file=FMLPaths.CONFIGDIR.get().resolve("harvesttrade-layouts.json");var gson=new GsonBuilder().setPrettyPrinting().create();
            if(!Files.exists(file))Files.writeString(file,gson.toJson(defaults()));
            config=Objects.requireNonNull(gson.fromJson(Files.readString(file),Config.class));
            FoodMarket.configureQualityPrices(config.qualityPricePercent());
            for(var product:FoodMarket.Product.values())for(var quality:FoodMarket.Quality.values())for(var mode:List.of(config.normalXp(),config.carefulXp()))
                BigDecimal.valueOf(CookingRules.xp(ChefProgress.config,product.id,quality,1)).multiply(mode).longValueExact();
        }catch(Exception failure){throw new IllegalStateException("Invalid harvesttrade-layouts.json; mode coefficients must preserve exact millionth-XP precision",failure);}
    }
    public static FoodMarket.Quality careful(int accuracy){if(accuracy<0 || accuracy>100)throw new IllegalArgumentException("Invalid accuracy");for(int i=0;i<5;i++)if(accuracy>=config.accuracyMinimum().get(i))return FoodMarket.Quality.values()[i];throw new IllegalStateException();}
    public static FoodMarket.Quality normal(int rank){return config.normalQuality().get(rank);}
    public static List<Cooking.Choice> compile(ServerPlayer player){
        List<Cooking.Choice> choices=new ArrayList<>();
        for(var layout:config.layouts()){
            var optional=harvesttrade.production.ProductionControl.source(player.server.getRecipeManager(),ResourceLocation.tryParse(layout.recipe()));if(optional.isEmpty())continue;
            var recipe=optional.get();var result=recipe.getResultItem(player.server.registryAccess());
            if(result.isEmpty() || FoodProvenance.product(result).isEmpty())continue;
            String serializer=String.valueOf(ForgeRegistries.RECIPE_SERIALIZERS.getKey(recipe.getSerializer()));boolean pot=serializer.equals("farmersdelight:cooking");
            if(!pot && !Set.of("minecraft:crafting_shapeless","minecraft:crafting_shaped").contains(serializer))continue;
            if(pot!=layout.equipment().equals(List.of("farmersdelight:cooking_pot")))throw new IllegalStateException("Cooking pot recipes need pot-only equipment: "+layout.recipe());
            List<Ingredient> original=new ArrayList<>(recipe.getIngredients());
            if(pot)try{
                var serving=(ItemStack)recipe.getClass().getMethod("getOutputContainer").invoke(recipe);
                if(!serving.isEmpty())for(int i=0;i<serving.getCount()*result.getCount();i++)original.add(Ingredient.of(serving.copyWithCount(1)));
            }catch(ReflectiveOperationException unsupported){continue;}
            List<Integer> cells=layout.cells();
            if(recipe instanceof ShapedRecipe shaped){
                List<Integer> actual=new ArrayList<>(Collections.nCopies(9,-1));
                for(int y=0;y<shaped.getHeight();y++)for(int x=0;x<shaped.getWidth();x++){int index=y*shaped.getWidth()+x;if(!original.get(index).isEmpty())actual.set(y*3+x,index);}cells=actual;
            }
            boolean[] required=new boolean[original.size()];for(int i=0;i<required.length;i++)required[i]=!original.get(i).isEmpty();
            LayoutRules.validate(cells,required);
            List<Ingredient> grid=new ArrayList<>();for(int index:cells)grid.add(index<0?Ingredient.EMPTY:original.get(index));
            if(grid.stream().filter(i->!i.isEmpty()).anyMatch(i->i.getItems().length==0 || Arrays.stream(i.getItems()).anyMatch(s->s.is(Items.BARRIER))))continue;
            choices.add(new Cooking.Choice(layout.recipe(),result.copy(),List.copyOf(grid),pot,layout.equipment(),recipe));
        }
        for(int a=0;a<choices.size();a++)for(int b=a+1;b<choices.size();b++){
            var first=choices.get(a);var second=choices.get(b);if(Collections.disjoint(first.equipment(),second.equipment()))continue;
            boolean overlap=true;
            for(int cell=0;cell<9;cell++){
                var i=first.inputs().get(cell);var j=second.inputs().get(cell);
                if(i.isEmpty()!=j.isEmpty() || !i.isEmpty() && Arrays.stream(i.getItems()).noneMatch(j::test)){overlap=false;break;}
            }
            if(overlap)throw new IllegalStateException("Ambiguous layouts: "+first.id()+" and "+second.id());
        }
        return List.copyOf(choices);
    }
    private CulinaryLayouts() { }
}
