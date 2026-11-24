package harvesttrade.cooking;

import harvesttrade.mentor.MentorRules;
import harvesttrade.economy.food.FoodMarket;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Personal prepared-food discovery; verified native adapters are in nativecooking. */
@Mod.EventBusSubscriber(modid="harvesttrade")
public final class CulinaryKnowledge {
    public static final Set<String> PILOTS=Set.of("farmersdelight:egg_sandwich","farmersdelight:mixed_salad","farmersdelight:chicken_sandwich","farmersdelight:beef_stew");
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event){
        if(!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer)return;
        ensureMigration(player);harvesttrade.nativecooking.NativeCredits.get(player.serverLevel()).deliver(player);awardKnown(player);
    }
    public static void ensureMigration(ServerPlayer player){
        var data=player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        boolean legacy=data.contains("harvesttrade_knowledge") || data.contains(ChefProgress.XP_TAG) || data.contains("harvesttrade_test_wallet") || player.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME))>0;
        MentorRules.migrateKnowledge(data,legacy);player.getPersistentData().put(Player.PERSISTED_NBT_TAG,data);
    }
    @SubscribeEvent public static void clonePlayer(PlayerEvent.Clone event){
        var before=event.getOriginal().getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        var after=event.getEntity().getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        for(String key:List.of("harvesttrade_knowledge","harvesttrade_knowledge_schema","harvesttrade_target_seed","harvesttrade_target_index"))if(before.contains(key))after.put(key,before.get(key).copy());
        event.getEntity().getPersistentData().put(Player.PERSISTED_NBT_TAG,after);
    }
    @SubscribeEvent public static void ate(LivingEntityUseItemEvent.Finish event){
        if(event.getEntity() instanceof ServerPlayer player && !(player instanceof FakePlayer) && event.getItem().isEdible())
            discover(player,String.valueOf(ForgeRegistries.ITEMS.getKey(event.getItem().getItem())));
    }
    @SubscribeEvent public static void crafted(PlayerEvent.ItemCraftedEvent event){
        if(event.getEntity() instanceof ServerPlayer player && !(player instanceof FakePlayer) && harvesttrade.nativecooking.NativeContexts.confirmedCraft(player))
            discover(player,String.valueOf(ForgeRegistries.ITEMS.getKey(event.getCrafting().getItem())));
    }
    public static boolean discover(ServerPlayer player,String product){
        if(!player.server.isSameThread())throw new IllegalStateException("Knowledge requires the server thread");
        if(player instanceof FakePlayer || !harvesttrade.nativecooking.KnowledgeCatalog.dish(player.server,product))return false;
        var data=player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if(MentorRules.knows(data,product))return false;
        MentorRules.learn(data,List.of(product));data.putInt("harvesttrade_knowledge_schema",1);player.getPersistentData().put(Player.PERSISTED_NBT_TAG,data);
        awardKnown(player);
        var item=ForgeRegistries.ITEMS.getValue(net.minecraft.resources.ResourceLocation.tryParse(product));
        player.displayClientMessage(Component.translatable("knowledge.harvesttrade.discovered",item.getDescription()),true);return true;
    }
    public static void awardKnown(ServerPlayer player){
        var data=player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);List<Recipe<?>> active=new ArrayList<>();
        for(var recipe:player.server.getRecipeManager().getRecipes())try{
            var type=recipe.getType();
            if(type!=net.minecraft.world.item.crafting.RecipeType.CRAFTING && type!=net.minecraft.world.item.crafting.RecipeType.SMELTING && type!=net.minecraft.world.item.crafting.RecipeType.BLASTING && type!=net.minecraft.world.item.crafting.RecipeType.SMOKING && !String.valueOf(ForgeRegistries.RECIPE_TYPES.getKey(type)).equals("farmersdelight:cooking"))continue;
            var stack=recipe.getResultItem(player.server.registryAccess());String id=String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem()));
            if(harvesttrade.nativecooking.KnowledgeCatalog.dish(player.server,id) && MentorRules.knows(data,id))active.add(recipe);
        }catch(RuntimeException unsupported){ /* A dynamic recipe is not guessed. */ }
        player.awardRecipes(active);
    }
    private CulinaryKnowledge() { }
}
