package harvesttrade.economy.food;

import harvesttrade.settlements.VillageBuyerSpawner;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

public final class FoodMarkets extends SavedData {
    private final Map<UUID, Entry> markets = new HashMap<>();
    private record Entry(BlockPos desk, FoodMarket market) { }
    public static boolean publicTradingEnabled() { return FoodTrading.enabled(); }

    public static FoodMarkets get(ServerLevel level) {
        requireThread(level);
        return level.getDataStorage().computeIfAbsent(FoodMarkets::load, FoodMarkets::new, "harvesttrade_food_markets");
    }

    private static void requireThread(ServerLevel level) {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("Food markets require server thread");
    }

    public FoodMarket.Quote quote(ServerLevel level, BlockPos desk, FoodMarket.Product product,
                                   FoodMarket.Quality quality, int amount) {
        return resolve(level, desk).quote(product, quality, amount);
    }

    public FoodMarket.State snapshot(ServerLevel level,BlockPos desk){return resolve(level,desk).snapshot();}

    /** Trusted server accounts, including verified physical deliveries. Callers authorize ownership and origin. */
    public FoodMarket.Result commitDelivery(ServerLevel level,BlockPos desk,FoodMarket.Quote quote,int confirmed,FoodMarket.Account account){requireThread(level);var result=resolve(level,desk).commit(quote,confirmed,account);if(result==FoodMarket.Result.SOLD)setDirty();return result;}

    FoodMarket.Result commitFixture(ServerLevel level, BlockPos desk, FoodMarket.Quote quote,
                                      int confirmedQuantity, FoodMarket.Account account) {
        FoodMarket.Result result = resolve(level, desk).commit(quote, confirmedQuantity, account);
        if (result == FoodMarket.Result.SOLD) setDirty();
        return result;
    }

    public FoodMarket.Quote quoteVerified(ServerLevel level, BlockPos desk, net.minecraft.world.item.ItemStack stack, int amount) {
        requireThread(level);
        var quality=harvesttrade.cooking.FoodProvenance.get(level).tradeQuality(stack).orElseThrow(()->new IllegalArgumentException("Unverified food origin"));
        var product=harvesttrade.cooking.FoodProvenance.product(stack).orElseThrow();
        return quote(level,desk,product,quality,amount);
    }

    public FoodMarket.Result commitVerified(ServerLevel level, BlockPos desk, FoodMarket.Quote quote, int confirmed, net.minecraft.server.level.ServerPlayer player) {
        requireThread(level);
        if(player.level()!=level || !player.isAlive() || player.isSpectator() || (player.distanceToSqr(desk.getX()+.5,desk.getY()+.5,desk.getZ()+.5)>64 && !(player.containerMenu instanceof harvesttrade.mentor.Mentor.Menu menu && menu.foodAccess(player,desk))))return FoodMarket.Result.ACCOUNT_REJECTED;
        var result=resolve(level,desk).commit(quote,confirmed,new VerifiedFoodAccount(player));
        if(result==FoodMarket.Result.SOLD)setDirty();return result;
    }

    private FoodMarket resolve(ServerLevel level, BlockPos desk) {
        requireThread(level);
        if (!VillageBuyerSpawner.isMarketSite(level, desk)) throw new IllegalArgumentException("Not an official village market");
        UUID village = VillageBuyerSpawner.villageAt(level, desk);
        Entry entry = markets.get(village);
        if (entry == null) {
            entry = new Entry(desk.immutable(), new FoodMarket(level.getGameTime()));
            markets.put(village, entry); setDirty();
        }
        long revision = entry.market().snapshot().revision();
        entry.market().advance(level.getGameTime());
        if (revision != entry.market().snapshot().revision()) setDirty();
        return entry.market();
    }

    static FoodMarkets load(CompoundTag tag) {
        FoodMarkets data = new FoodMarkets();
        if (tag.isEmpty()) return data;
        if (tag.getInt("Schema") != 1) throw new IllegalArgumentException("Unsupported food market schema");
        ListTag entries = tag.getList("Markets", Tag.TAG_COMPOUND);
        for (int index = 0; index < entries.size(); index++) {
            CompoundTag entry = entries.getCompound(index);
            UUID village = entry.getUUID("Village");
            EnumMap<FoodMarket.Product, Integer> stock = new EnumMap<>(FoodMarket.Product.class);
            for (FoodMarket.Product product : FoodMarket.Product.values()) stock.put(product, entry.getCompound("Stock").getInt(product.id));
            FoodMarket market = new FoodMarket(new FoodMarket.State(entry.getUUID("Identity"), stock,
                    entry.getLong("Budget"), entry.getLong("LastUpdate"), entry.getLong("Revision")));
            data.markets.put(village, new Entry(BlockPos.of(entry.getLong("Desk")), market));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("Schema", 1);
        ListTag entries = new ListTag();
        markets.forEach((village, entry) -> {
            FoodMarket.State state = entry.market().snapshot();
            CompoundTag value = new CompoundTag();
            value.putUUID("Village", village); value.putLong("Desk", entry.desk().asLong());
            value.putUUID("Identity", state.identity()); value.putLong("Budget", state.budget());
            value.putLong("LastUpdate", state.lastUpdate()); value.putLong("Revision", state.revision());
            CompoundTag stock = new CompoundTag();
            state.stock().forEach((product, amount) -> stock.putInt(product.id, amount));
            value.put("Stock", stock); entries.add(value);
        });
        tag.put("Markets", entries);
        return tag;
    }
}
