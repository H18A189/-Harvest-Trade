package harvesttrade.production;

import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.fluids.FluidStack;

/** Keep authoritative manual sources separate from externally executable recipes. */
@Mod.EventBusSubscriber(modid="harvesttrade")
public final class ProductionControl {
    public static ProductionRules.Config config=ProductionRules.defaults();
    private static final Map<RecipeManager,Map<ResourceLocation,Recipe<?>>> sources=new WeakHashMap<>();
    private static final Gson GSON=new GsonBuilder().setPrettyPrinting().create();
    public static void capture(RecipeManager manager,RegistryAccess registries){
        try{
            Path file=FMLPaths.CONFIGDIR.get().resolve("harvesttrade-production.json");
            if(!Files.exists(file))Files.writeString(file,GSON.toJson(ProductionRules.defaults()));
            var next=Objects.requireNonNull(GSON.fromJson(Files.readString(file),ProductionRules.Config.class));
            var snapshot=new HashMap<ResourceLocation,Recipe<?>>();manager.getRecipes().forEach(r->snapshot.put(r.getId(),r));
            sources.put(manager,Map.copyOf(snapshot));config=next;
            harvesttrade.nativecooking.KnowledgeCatalog.refresh(manager,registries);
        }catch(Exception failure){throw new IllegalStateException("Invalid harvesttrade-production.json",failure);}
    }
    public static Optional<Recipe<?>> source(RecipeManager manager,ResourceLocation id){Recipe<?> saved=sources.getOrDefault(manager,Map.of()).get(id);if(saved!=null)return Optional.of(saved);var current=manager.byKey(id);return current.isPresent()?Optional.of(current.get()):Optional.empty();}
    public static Collection<Recipe<?>> sourceRecipes(RecipeManager manager){return sources.containsKey(manager)?sources.get(manager).values():manager.getRecipes();}
    public static boolean current(RecipeManager manager,Recipe<?> recipe){return recipe!=null && source(manager,recipe.getId()).orElse(null)==recipe;}
    public static List<String> filter(RecipeManager manager,RegistryAccess registries,String phase){
        var kept=new ArrayList<Recipe<?>>();var removed=new ArrayList<String>();var review=new ArrayList<String>();
        for(var recipe:manager.getRecipes()){
            var items=new HashSet<String>();var fluids=new HashSet<String>();
            try{
                add(items,recipe.getResultItem(registries));
                for(String method:List.of("getRollableResults","getFluidResults"))try{
                    Object values=recipe.getClass().getMethod(method).invoke(recipe);
                    if(values instanceof Iterable<?> all)for(Object value:all){
                        if(value instanceof FluidStack fluid){if(!fluid.isEmpty())fluids.add(String.valueOf(ForgeRegistries.FLUIDS.getKey(fluid.getFluid())));}
                        else {Object stack=value instanceof ItemStack?value:value.getClass().getMethod("getStack").invoke(value);if(stack instanceof ItemStack item)add(items,item);}
                    }
                }catch(NoSuchMethodException absent){ }
                // Create sequenced assembly exposes the complete weighted pool as a public field.
                try{Object pool=recipe.getClass().getField("resultPool").get(recipe);if(pool instanceof Iterable<?> all)for(Object value:all){Object stack=value.getClass().getMethod("getStack").invoke(value);if(stack instanceof ItemStack item)add(items,item);}}catch(NoSuchFieldException absent){ }
                try{Object transitional=recipe.getClass().getMethod("getTransitionalItem").invoke(recipe);if(transitional instanceof ItemStack item)add(items,item);}catch(NoSuchMethodException absent){ }
                if(recipe.isSpecial() && items.isEmpty() && fluids.isEmpty())review.add(recipe.getId()+": dynamic result requires review ("+recipe.getClass().getName()+")");
            }catch(Exception unsupported){review.add(recipe.getId()+": output inspection requires review ("+unsupported.getClass().getSimpleName()+")");}
            boolean nativeManual=harvesttrade.nativecooking.NativeContexts.nativeSource(recipe) && !config.disableRecipeIds().contains(recipe.getId().toString()) && Collections.disjoint(config.restrictedIntermediates(),items) && Collections.disjoint(config.restrictedFluids(),fluids);
            if(ProductionRules.blocked(config,recipe.getId().toString(),items,fluids) && !nativeManual)removed.add(recipe.getId().toString());else kept.add(recipe);
        }
        if(!removed.isEmpty())manager.replaceRecipes(kept);
        try{
            var report=new LinkedHashMap<String,Object>();report.put("schema",1);report.put("phase",phase);report.put("removed",removed);report.put("requires_review",review);report.put("retained",kept.size());report.put("manualSourceCount",sources.getOrDefault(manager,Map.of()).size());
            Files.writeString(FMLPaths.GAMEDIR.get().resolve("harvesttrade-production-"+phase+".json"),GSON.toJson(report));
        }catch(Exception failure){throw new IllegalStateException("Cannot write production diagnostics",failure);}
        com.mojang.logging.LogUtils.getLogger().info("PRODUCTION_CONTROL {} removed={}, review={}",phase,removed.size(),review.size());return List.copyOf(removed);
    }
    private static void add(Set<String> outputs,ItemStack stack){if(!stack.isEmpty())outputs.add(String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem())));}
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void beforeServer(ServerAboutToStartEvent e){filter(e.getServer().getRecipeManager(),e.getServer().registryAccess(),"server-ready");}
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void synced(OnDatapackSyncEvent e){if(e.getPlayer()==null)filter(e.getPlayerList().getServer().getRecipeManager(),e.getPlayerList().getServer().registryAccess(),"post-tags");}
    @SubscribeEvent public static void stopped(ServerStoppedEvent e){sources.clear();config=ProductionRules.defaults();}
    private ProductionControl() { }
}
