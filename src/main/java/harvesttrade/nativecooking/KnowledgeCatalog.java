package harvesttrade.nativecooking;
import com.google.gson.*;
import harvesttrade.production.ProductionControl;
import java.util.*;
import java.io.*;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.crafting.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;
public final class KnowledgeCatalog {
    private static final Set<String> candidates=load();
    private static final Map<RecipeManager,Set<String>> active=new WeakHashMap<>();
    static Set<String> load(){try(var reader=new InputStreamReader(Objects.requireNonNull(KnowledgeCatalog.class.getResourceAsStream("/data/harvesttrade/culinary_knowledge.json")),java.nio.charset.StandardCharsets.UTF_8)){
        var ids=new HashSet<String>();JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("dishes").forEach(v->ids.add(v.getAsString()));return Set.copyOf(ids);
    }catch(IOException e){throw new IllegalStateException(e);}}
    public static void refresh(RecipeManager manager,RegistryAccess registries){
        var found=new HashSet<String>();for(var r:ProductionControl.sourceRecipes(manager))try{var s=r.getResultItem(registries);String id=String.valueOf(ForgeRegistries.ITEMS.getKey(s.getItem()));if(candidates.contains(id) && !s.isEmpty() && s.isEdible())found.add(id);}catch(RuntimeException unsupported){}
        active.put(manager,Set.copyOf(found));com.mojang.logging.LogUtils.getLogger().info("KNOWLEDGE_CATALOG active={} candidates={}",found.size(),candidates.size());
    }
    public static boolean dish(net.minecraft.server.MinecraftServer server,String id){var manager=server.getRecipeManager();if(!active.containsKey(manager))refresh(manager,server.registryAccess());return active.get(manager).contains(id);}
    public static Set<String> dishes(net.minecraft.server.MinecraftServer server){dish(server,"");return active.get(server.getRecipeManager());}
    public static String product(Recipe<?> recipe,RegistryAccess registries){try{return String.valueOf(ForgeRegistries.ITEMS.getKey(recipe.getResultItem(registries).getItem()));}catch(RuntimeException unknown){return "";}}
    public static boolean known(net.minecraft.server.level.ServerPlayer p,Recipe<?> r){String id=product(r,p.server.registryAccess());return !dish(p.server,id) || harvesttrade.mentor.MentorRules.knows(p.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG),id);}
    private KnowledgeCatalog(){}
}
