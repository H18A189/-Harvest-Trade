package harvesttrade.mentor;

import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.server.packs.resources.*;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid="harvesttrade")
public final class RecipeRestrictions {
    public record Config(boolean enabled, List<String> restrictedItems, List<String> preserveRecipeIds, List<String> disableRecipeIds) { }
    private static final Set<String> KNOWN_PRODUCTION = Set.of("minecraft:crafting_shaped", "minecraft:crafting_shapeless",
            "create:mechanical_crafting", "create:mixing", "create:compacting", "create:pressing", "create:deploying",
            "create:cutting", "create:milling", "create:crushing", "farmersdelight:cutting");
    public static boolean shouldDisable(String recipe, String serializer, Set<String> outputs, boolean consumesSameItem, Config config) {
        if (!config.enabled() || config.preserveRecipeIds().contains(recipe)) return false;
        if (config.disableRecipeIds().contains(recipe)) return true;
        if (Collections.disjoint(config.restrictedItems(), outputs)) return false;
        if (serializer.equals("create:emptying")) return false;
        return KNOWN_PRODUCTION.contains(serializer) && !consumesSameItem;
    }
    @SubscribeEvent public static void reload(AddReloadListenerEvent event) {
        RecipeManager manager=event.getServerResources().getRecipeManager();
        var registries=event.getRegistryAccess();
        event.addListener(new SimplePreparableReloadListener<Object>() {
            @Override protected Object prepare(ResourceManager resources, ProfilerFiller profiler) { return new Object(); }
            @Override protected void apply(Object prepared,ResourceManager resources,ProfilerFiller profiler) {
                try {
                    Path file=FMLPaths.CONFIGDIR.get().resolve("harvesttrade-supply-restrictions.json");
                    Gson gson=new GsonBuilder().setPrettyPrinting().create();
                    if(!Files.exists(file)) Files.writeString(file,gson.toJson(new Config(true,List.of("minecraft:bowl","farmersdelight:cutting_board","farmersdelight:skillet","farmersdelight:cooking_pot","farmersdelight:stove","brewinandchewin:keg"),List.of(),List.of("minecraft:bowl","fruitsdelight:durian_lower_to_bowl","fruitsdelight:durian_upper_to_bowl"))));
                    Config original=gson.fromJson(Files.readString(file),Config.class);
                    Objects.requireNonNull(original.restrictedItems());Objects.requireNonNull(original.preserveRecipeIds());Objects.requireNonNull(original.disableRecipeIds());
                    TraderAdapters.load();var restricted=new HashSet<>(original.restrictedItems());restricted.addAll(TraderAdapters.restrictedItems());Config config=new Config(original.enabled(),List.copyOf(restricted),original.preserveRecipeIds(),original.disableRecipeIds());
                    harvesttrade.production.ProductionControl.capture(manager,registries);
                    List<Recipe<?>> kept=new ArrayList<>();List<String> removed=new ArrayList<>(),review=new ArrayList<>();
                    for(Recipe<?> recipe:manager.getRecipes()) {
                        String id=recipe.getId().toString();String serializer=String.valueOf(ForgeRegistries.RECIPE_SERIALIZERS.getKey(recipe.getSerializer()));
                        Set<String> results=new HashSet<>();
                        ItemStack generic=recipe.getResultItem(registries);if(!generic.isEmpty())results.add(String.valueOf(ForgeRegistries.ITEMS.getKey(generic.getItem())));
                        try {
                            Object values=recipe.getClass().getMethod("getRollableResults").invoke(recipe);
                            if(values instanceof Iterable<?> iterable)for(Object value:iterable){Object stack=value.getClass().getMethod("getStack").invoke(value);if(stack instanceof ItemStack item && !item.isEmpty())results.add(String.valueOf(ForgeRegistries.ITEMS.getKey(item.getItem())));}
                        } catch(NoSuchMethodException absent) { }
                        catch(ReflectiveOperationException unsupported){review.add(id+": cannot inspect secondary results");}
                        // Reload listeners run before the new tags are bound. Do not populate caches on live recipe ingredients here.
                        boolean same=!Collections.disjoint(config.restrictedItems(),results) && recipe.getIngredients().stream().anyMatch(ingredient -> Arrays.stream(Ingredient.fromJson(ingredient.toJson()).getItems()).anyMatch(stack -> results.contains(String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem())))));
                        if(shouldDisable(id,serializer,results,same,config))removed.add(id);
                        else {kept.add(recipe);if(!Collections.disjoint(config.restrictedItems(),results) && !serializer.equals("create:emptying"))review.add(id+": retained; transformation/unknown serializer requires review");}
                    }
                    manager.replaceRecipes(kept);
                    harvesttrade.production.ProductionControl.filter(manager,registries,"resource-reload");
                    var report=new LinkedHashMap<String,Object>();report.put("removed",removed);report.put("requires_review",review);report.put("remaining",kept.size());
                    Files.writeString(FMLPaths.GAMEDIR.get().resolve("harvesttrade-supply-restrictions-report.json"),gson.toJson(report));
                    com.mojang.logging.LogUtils.getLogger().info("SUPPLY_RESTRICTIONS removed {} recipes, review {}",removed.size(),review.size());
                } catch(Exception failure) {throw new IllegalStateException("Supply restrictions failed; fix configuration before loading world",failure);}
            }
        });
    }
}
