package harvesttrade.cooking;

import com.google.gson.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import java.nio.file.*;

@Mod.EventBusSubscriber(modid="harvesttrade")
public final class ChefProgress {
    public static CookingRules.Config config=CookingRules.defaults();
    public static final String XP_TAG="harvesttrade_chef_microxp";
    @SubscribeEvent public static void start(ServerAboutToStartEvent event){
        try{
            var file=FMLPaths.CONFIGDIR.get().resolve("harvesttrade-chef.json");var gson=new GsonBuilder().setPrettyPrinting().create();
            if(!Files.exists(file))Files.writeString(file,gson.toJson(CookingRules.defaults()));
            config=gson.fromJson(Files.readString(file),CookingRules.Config.class);
            if(config==null)throw new IllegalArgumentException("Empty chef configuration");
            CulinaryLayouts.load();
        }catch(Exception failure){throw new IllegalStateException("Invalid harvesttrade-chef.json: check rank thresholds and XP coefficients",failure);}
    }
    private static void server(ServerPlayer player){if(!player.server.isSameThread())throw new IllegalStateException("Chef progression requires the server thread");}
    public static long xp(ServerPlayer player){server(player);return Math.max(0,player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getLong(XP_TAG));}
    public static int limit(ServerPlayer player){return config.ranks().get(CookingRules.rank(config,xp(player))).portions();}
    public static long prepareAward(ServerPlayer player,String product,harvesttrade.economy.food.FoodMarket.Quality quality,int portions){
        return prepareAward(player,product,quality,portions,java.math.BigDecimal.ONE);
    }
    public static long prepareAward(ServerPlayer player,String product,harvesttrade.economy.food.FoodMarket.Quality quality,int portions,java.math.BigDecimal mode){
        server(player);long calculated=java.math.BigDecimal.valueOf(CookingRules.xp(config,product,quality,portions)).multiply(mode).longValueExact();
        var event=new ExperienceAward(player,product,portions,calculated);MinecraftForge.EVENT_BUS.post(event);
        return Math.min(event.awarded,Long.MAX_VALUE-xp(player));
    }
    static void commit(ServerPlayer player,long newTotal){
        server(player);var persisted=player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);persisted.putLong(XP_TAG,newTotal);player.getPersistentData().put(Player.PERSISTED_NBT_TAG,persisted);
    }
    /** Extension point for future anti-farming policies; defaults to the complete calculated award. */
    public static final class ExperienceAward extends Event {
        public final ServerPlayer player;
        public final String product;
        public final int portions;
        public final long calculated;
        private long awarded;
        ExperienceAward(ServerPlayer player,String product,int portions,long calculated){this.player=player;this.product=product;this.portions=portions;this.calculated=calculated;this.awarded=calculated;}
        public long awarded(){return awarded;}
        public void restrictTo(long award){if(award<0 || award>calculated)throw new IllegalArgumentException("XP limiter may only reduce the award");awarded=award;}
    }
    private ChefProgress() { }
}
