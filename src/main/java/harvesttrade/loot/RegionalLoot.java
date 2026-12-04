package harvesttrade.loot;

import com.google.gson.*;
import com.mojang.logging.LogUtils;
import harvesttrade.cooking.FoodProvenance;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.*;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.entity.vehicle.AbstractMinecartContainer;
import net.minecraft.world.level.storage.loot.*;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Adds food only AFTER successful vanilla fill. Never replaces or drops an original reward. */
@Mod.EventBusSubscriber(modid="harvesttrade")
public final class RegionalLoot {
    public record Data(boolean enabled,Map<String,List<String>> pools,Map<ResourceLocation,LootSelection.Rule> tables) { }
    private static volatile Data data=new Data(false,Map.of(),Map.of());
    private static final Set<String> warnings=new HashSet<>();
    private static final Set<Container> processing=Collections.newSetFromMap(new IdentityHashMap<>());
    public static volatile long fills,inserted,omitted;
    public static Data data(){return data;}
    @SubscribeEvent public static void reload(AddReloadListenerEvent event){event.addListener(new SimpleJsonResourceReloadListener(new Gson(),"harvesttrade_loot"){
        @Override protected void apply(Map<ResourceLocation,JsonElement> resources,ResourceManager manager,ProfilerFiller profiler){
            try{
                var raw=resources.get(new ResourceLocation("harvesttrade","regions"));if(raw==null)throw new IllegalArgumentException("Missing regional loot rules");
                var root=raw.getAsJsonObject();if(root.get("schema").getAsInt()!=1)throw new IllegalArgumentException("Unsupported regional loot schema");
                var pools=new TreeMap<String,List<String>>();
                for(var entry:root.getAsJsonObject("pools").entrySet()){
                    var ids=new TreeSet<String>();for(var value:entry.getValue().getAsJsonArray()){String id=value.getAsString();if(ResourceLocation.tryParse(id)==null)throw new IllegalArgumentException("Invalid item "+id);ids.add(id);}pools.put(entry.getKey(),List.copyOf(ids));
                }
                var tables=new HashMap<ResourceLocation,LootSelection.Rule>();
                for(var value:root.getAsJsonArray("structures")){
                    var o=value.getAsJsonObject();var weights=new TreeMap<String,Integer>();o.getAsJsonObject("poolWeights").entrySet().forEach(e->weights.put(e.getKey(),e.getValue().getAsInt()));
                    for(String name:weights.keySet())if(!pools.containsKey(name))throw new IllegalArgumentException("Unknown pool "+name);
                    var names=new ArrayList<String>();o.getAsJsonArray("lootTableIds").forEach(e->names.add(e.getAsString()));var range=o.getAsJsonObject("distinctDishes");
                    var rule=new LootSelection.Rule(o.get("id").getAsString(),o.get("chancePercent").getAsInt(),range.get("min").getAsInt(),range.get("max").getAsInt(),weights,names);
                    for(String name:names){var id=ResourceLocation.tryParse(name);if(id==null||!id.getNamespace().equals("minecraft")||tables.put(id,rule)!=null)throw new IllegalArgumentException("Invalid/duplicate vanilla table "+name);}
                }
                data=new Data(root.get("enabled").getAsBoolean(),Map.copyOf(pools),Map.copyOf(tables));synchronized(warnings){warnings.clear();}
                LogUtils.getLogger().info("HT regional loot loaded: {} tables, enabled={}",tables.size(),data.enabled);
            }catch(RuntimeException invalid){data=new Data(false,Map.of(),Map.of());LogUtils.getLogger().error("HT regional loot disabled: invalid data",invalid);}
        }
    });}
    private static void warn(String key,String message){synchronized(warnings){if(warnings.add(key))LogUtils.getLogger().warn("HT regional loot: {}",message);}}
    public static void afterFill(LootTable table,Container inventory,LootParams params,long seed){
        var current=data;if(!current.enabled)return;var id=table.getLootTableId();if(id==null)return;var rule=current.tables.get(id);
        if(rule==null)return;
        // Lootr and modded containers require their own personal-loot adapter.
        if(!(inventory instanceof RandomizableContainerBlockEntity||inventory instanceof AbstractMinecartContainer)||!inventory.getClass().getName().startsWith("net.minecraft."))return;
        var level=params.getLevel();if(!level.getServer().isSameThread()||!processing.add(inventory))return;
        try{
            var pools=new HashMap<String,List<String>>();
            for(var p:rule.weights().keySet()){
                var valid=current.pools.getOrDefault(p,List.of()).stream().filter(name->{var key=ResourceLocation.tryParse(name);return ForgeRegistries.ITEMS.containsKey(key)&&new ItemStack(ForgeRegistries.ITEMS.getValue(key)).isEdible();}).toList();pools.put(p,valid);
            }
            // Vanilla fill is complete; fixed seeds use a separate salted RNG for the addition.
            var random=new Random(seed==0?level.random.nextLong():seed^0x48544c4f4f543031L^id.toString().hashCode());
            List<LootSelection.Food> rolled;
            try{rolled=LootSelection.roll(rule,pools,random);}catch(IllegalArgumentException missing){warn(rule.id(),rule.id()+": "+missing.getMessage()+"; no fallback or reroll");return;}
            fills++;int skipped=0;
            for(var food:rolled){
                var item=ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(food.id()));var result=FoodProvenance.get(level).sealWorldLoot(new ItemStack(item));int left=food.count();
                // Only empty slots: even a matching original reward is never mutated.
                for(int slot=0;slot<inventory.getContainerSize()&&left>0;slot++)if(inventory.getItem(slot).isEmpty()&&inventory.canPlaceItem(slot,result)){
                    int count=Math.min(left,Math.min(result.getMaxStackSize(),inventory.getMaxStackSize()));if(count<=0)continue;var stack=result.copy();stack.setCount(count);inventory.setItem(slot,stack);left-=count;inserted+=count;
                }
                skipped+=left;
            }
            inventory.setChanged();omitted+=skipped;if(skipped>0)warn("capacity:"+rule.id(),rule.id()+": original loot kept; additional food reduced for container capacity");
        }finally{processing.remove(inventory);}
    }
    private RegionalLoot(){ }
}
