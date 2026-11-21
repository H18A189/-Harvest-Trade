package harvesttrade.economy;

import harvesttrade.settlements.VillageBuyerSpawner;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

public final class VillageMarketData extends SavedData {
    private static final String FILE = "harvesttrade_village_markets";
    private static final long DAY_TICKS = 24000;
    private final Map<UUID, Market> markets = new HashMap<>();

    private VillageMarketData() {
    }

    public static VillageMarketData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(VillageMarketData::load, VillageMarketData::new, FILE);
    }

    private static VillageMarketData load(CompoundTag tag) {
        VillageMarketData data = new VillageMarketData();
        ListTag entries = tag.getList("Markets", Tag.TAG_COMPOUND);
        for (int index = 0; index < entries.size(); index++) {
            CompoundTag entry = entries.getCompound(index);
            if (!entry.hasUUID("Village") || !entry.contains("Desk", Tag.TAG_LONG)) continue;
            Market market = new Market(entry.getUUID("Village"), BlockPos.of(entry.getLong("Desk")),
                    entry.getLong("LastUpdate"));
            for (TradeOffer offer : TradeOffer.values()) {
                market.stock[offer.id()] = Math.max(0, Math.min(MarketMath.LAST_ACCEPTED_STOCK + 1,
                        entry.getInt("Stock" + offer.id())));
                int savedPrice = entry.getInt("BasePrice" + offer.id());
                if (savedPrice > 0) market.basePrice[offer.id()] = Math.min(10000, savedPrice);
            }
            data.markets.put(market.village, market);
        }
        return data;
    }

    @Nullable
    public Market market(ServerLevel level, BlockPos desk) {
        if (!VillageBuyerSpawner.isMarketSite(level, desk)) return null;
        UUID village = VillageBuyerSpawner.villageAt(level, desk);
        if (village == null) return null;
        Market market = markets.get(village);
        if (market == null) {
            market = new Market(village, desk.immutable(), level.getGameTime());
            markets.put(village, market);
            setDirty();
        }
        advance(market, level.getGameTime());
        return market;
    }

    private void advance(Market market, long time) {
        if (time < market.lastUpdate) {
            market.lastUpdate = time;
            setDirty();
            return;
        }
        long days = (time - market.lastUpdate) / DAY_TICKS;
        if (days == 0) return;
        for (TradeOffer offer : TradeOffer.values()) {
            int consumption = EconomyConfig.consumption(offer);
            market.stock[offer.id()] = MarketMath.afterDays(market.stock[offer.id()], consumption, days);
        }
        market.lastUpdate += days * DAY_TICKS;
        setDirty();
    }

    public void recordSale(Market market, TradeOffer offer, int amount) {
        market.stock[offer.id()] += amount;
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag entries = new ListTag();
        for (Market market : markets.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Village", market.village);
            entry.putLong("Desk", market.desk.asLong());
            entry.putLong("LastUpdate", market.lastUpdate);
            for (TradeOffer offer : TradeOffer.values()) {
                entry.putInt("Stock" + offer.id(), market.stock[offer.id()]);
                entry.putInt("BasePrice" + offer.id(), market.basePrice[offer.id()]);
            }
            entries.add(entry);
        }
        tag.put("Markets", entries);
        return tag;
    }

    public static final class Market {
        private final UUID village;
        private final BlockPos desk;
        private final int[] stock = new int[TradeOffer.values().length];
        private final int[] basePrice = new int[TradeOffer.values().length];
        private long lastUpdate;

        private Market(UUID village, BlockPos desk, long lastUpdate) {
            this.village = village;
            this.desk = desk;
            this.lastUpdate = lastUpdate;
            for (TradeOffer offer : TradeOffer.values()) basePrice[offer.id()] = offer.basePrice();
        }

        public int stock(TradeOffer offer) {
            return stock[offer.id()];
        }

        public int basePrice(TradeOffer offer) {
            return basePrice[offer.id()];
        }

        public int price(TradeOffer offer) {
            return priceAt(offer, stock(offer));
        }

        public int priceAt(TradeOffer offer, int stock) {
            return MarketMath.price(basePrice[offer.id()], stock);
        }

        public int demand(TradeOffer offer) {
            return MarketMath.demand(stock(offer));
        }
    }
}
