package harvesttrade.encyclopedia;
import static harvesttrade.encyclopedia.EncyclopediaData.*;
import com.google.gson.*;
import harvesttrade.nativecooking.KnowledgeCatalog;
import harvesttrade.production.ProductionControl;
import java.util.*;
import java.io.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraftforge.registries.ForgeRegistries;
public final class EncyclopediaCatalog {
 public static final Map<String,String> REGIONS=load();
 public static final Map<String,String> DRINKS=metadata("encyclopedia_drinks.json"), NUMBERS=metadata("encyclopedia_numbers.json");
 private static Map<String,String> metadata(String file){try(var r=new InputStreamReader(Objects.requireNonNull(EncyclopediaCatalog.class.getResourceAsStream("/data/harvesttrade/"+file)),java.nio.charset.StandardCharsets.UTF_8)){Map<String,String> out=new TreeMap<>();JsonParser.parseReader(r).getAsJsonObject().entrySet().forEach(e->out.put(e.getKey(),e.getValue().getAsString()));return Map.copyOf(out);}catch(IOException e){throw new IllegalStateException(e);}}
 public static String volume(String id){return DRINKS.containsKey(id)?"winemaking":REGIONS.get(id);}
 public static int number(String id){return Integer.parseInt(NUMBERS.get(id));}
 private static Map<String,String> load(){try(var r=new InputStreamReader(Objects.requireNonNull(EncyclopediaCatalog.class.getResourceAsStream("/data/harvesttrade/encyclopedia_regions.json")),java.nio.charset.StandardCharsets.UTF_8)){Map<String,String> result=new TreeMap<>();JsonParser.parseReader(r).getAsJsonObject().entrySet().forEach(e->{String region=e.getValue().getAsString();if(!Set.of("overworld","ocean","nether","end","requires_review").contains(region))throw new IllegalArgumentException("Bad encyclopedia region");result.put(e.getKey(),region);});return Map.copyOf(result);}catch(IOException e){throw new IllegalStateException(e);}}
 public static List<String> ids(ServerPlayer p,String region){return KnowledgeCatalog.dishes(p.server).stream().filter(id->region.equals(volume(id))).sorted().toList();}
 public static boolean known(ServerPlayer p,String id){return harvesttrade.mentor.MentorRules.knows(p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG),id);}
 public static String equipment(Recipe<?> r){String type=String.valueOf(ForgeRegistries.RECIPE_TYPES.getKey(r.getType()));return switch(type){case "minecraft:crafting"->"crafting";case "farmersdelight:cooking"->"pot";case "farmersdelight:cutting"->"board";case "minecraft:smelting","minecraft:smoking","minecraft:campfire_cooking","minecraft:blasting"->"frying";case "brewinandchewin:fermenting","brewinandchewin:keg_pouring"->"keg";default->"other";};}
 private static final Map<RecipeManager,Map<String,List<Recipe<?>>>> INDEX=new WeakHashMap<>();
 public static void invalidate(){INDEX.clear();}
 public static List<Recipe<?>> recipes(ServerPlayer p,String item){var index=INDEX.computeIfAbsent(p.server.getRecipeManager(),manager->{Map<String,List<Recipe<?>>> map=new HashMap<>();for(var r:ProductionControl.sourceRecipes(manager)){String id=KnowledgeCatalog.product(r,p.server.registryAccess());if(!id.isEmpty())map.computeIfAbsent(id,k->new ArrayList<>()).add(r);}var ferments=new HashMap<net.minecraft.world.level.material.Fluid,List<Recipe<?>>>();for(var r:ProductionControl.sourceRecipes(manager))if(BrewingView.ferment(r)){var fluid=BrewingView.output(r);if(fluid!=null)ferments.computeIfAbsent(fluid,k->new ArrayList<>()).add(r);}for(var entry:map.entrySet()){var additions=new LinkedHashSet<Recipe<?>>();for(var r:entry.getValue())if(BrewingView.fills(r))additions.addAll(ferments.getOrDefault(BrewingView.output(r),List.of()));entry.getValue().addAll(additions);}

 map.values().forEach(list->list.sort(Comparator.comparing(r->r.getId().toString())));return map;});return index.getOrDefault(item,List.of());}
 public static Contents contents(ServerPlayer p,String region){var rows=new ArrayList<Row>();var ids=ids(p,region);int learned=0;for(int i=0;i<ids.size();i++){String id=ids.get(i);boolean knows=known(p,id);if(knows)learned++;var equipment=new ArrayList<>(recipes(p,id).stream().map(EncyclopediaCatalog::equipment).distinct().sorted().toList());if(DRINKS.containsKey(id))equipment.add(DRINKS.get(id));rows.add(new Row(number(id),knows?id:"",List.copyOf(equipment)));}return new Contents(region,List.copyOf(rows),learned);}
 public static Page page(ServerPlayer p,String region,int number){var ids=ids(p,region);String id=ids.stream().filter(candidate->number(candidate)==number).findFirst().orElse(null);if(id==null)return null;if(!known(p,id))return new Page(number,"",List.of());return new Page(number,id,recipes(p,id).stream().map(r->variant(p,r)).sorted(java.util.Comparator.comparing(v->!v.status().equals("supported"))).toList());}
 private static String id(ItemStack stack){return stack.isEmpty()?"":String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem()));}
 private static Input input(Ingredient in){var all=in.getItems();List<String> choices=new ArrayList<>(),remainders=new ArrayList<>();for(var s:all){if(choices.size()<32)choices.add(id(s));var rem=s.getCraftingRemainingItem();if(!rem.isEmpty() && !remainders.contains(id(rem)))remainders.add(id(rem));}return new Input(List.copyOf(choices),all.length==0?0:Math.max(1,all[0].getCount()),all.length,List.copyOf(remainders));}
 public static Variant variant(ServerPlayer p,Recipe<?> r){
  String equipment=equipment(r),layout="unsupported",container="",tool="",status="requires_review";int width=0,height=0,ticks=0,temperature=0,servings=-1;List<Fluid> fluids=List.of();double chance=1;ItemStack result=ItemStack.EMPTY;var inputs=new ArrayList<Input>();var byproducts=new ArrayList<String>();
  try {
   result=r.getResultItem(p.server.registryAccess());
   if(BrewingView.ferment(r) || BrewingView.fills(r)){var brewing=BrewingView.details(r,new ArrayList<Recipe<?>>(ProductionControl.sourceRecipes(p.server.getRecipeManager())));if(brewing!=null){layout=brewing.layout();status="supported";width=2;height=2;container=brewing.container();ticks=brewing.ticks();temperature=brewing.temperature();fluids=brewing.fluids();servings=brewing.portions();}}
   else if(r.getClass()==ShapedRecipe.class){var shaped=(ShapedRecipe)r;layout="shaped";width=shaped.getWidth();height=shaped.getHeight();status="supported";}
   else if(r.getClass()==ShapelessRecipe.class){layout="shapeless";status="supported";}
   else if(r.getClass().getName().equals("vectorwing.farmersdelight.common.crafting.CookingPotRecipe")){layout="pot";status="supported";width=3;height=2;container=id((ItemStack)r.getClass().getMethod("getOutputContainer").invoke(r));ticks=(int)r.getClass().getMethod("getCookTime").invoke(r);}
   else if(r.getClass().getName().equals("vectorwing.farmersdelight.common.crafting.CuttingBoardRecipe")){layout="board";status="supported";}
   else if(r instanceof AbstractCookingRecipe cooking){layout="frying";status="supported";ticks=cooking.getCookingTime();}
   if(status.equals("supported"))for(var in:r.getIngredients())inputs.add(input(in));
   if(layout.equals("board")){
    var resource=new net.minecraft.resources.ResourceLocation(r.getId().getNamespace(),"recipes/"+r.getId().getPath()+".json");var res=p.server.getResourceManager().getResource(resource);
    if(res.isPresent())try(var reader=res.get().openAsReader()){var raw=JsonParser.parseReader(reader).getAsJsonObject();if(raw.has("tool"))tool=raw.get("tool").toString();if(raw.has("result") && raw.get("result").isJsonArray())for(var output:raw.getAsJsonArray("result")){var o=output.getAsJsonObject();byproducts.add(o.toString());if(o.has("item") && o.get("item").getAsString().equals(id(result))){if(o.has("chance"))chance=o.get("chance").getAsDouble();}}}
    else status="requires_review";
   }
  }catch(ReflectiveOperationException|IOException|RuntimeException unsupported){status="requires_review";layout="unsupported";inputs.clear();}
  // Unsupported serializers retain device/status only; never infer a universal slot scheme.
  return new Variant(equipment,layout,width,height,List.copyOf(inputs),tool,container,servings>=0?servings:result.isEmpty()?0:result.getCount(),chance,ticks,List.copyOf(byproducts),status,fluids,temperature);
 }
 private EncyclopediaCatalog(){}
}
