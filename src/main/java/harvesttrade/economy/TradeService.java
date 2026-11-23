package harvesttrade.economy;

import harvesttrade.currency.CurrencyAdapter;
import harvesttrade.currency.TestWalletCurrency;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public final class TradeService {
    private static final CurrencyAdapter CURRENCY = new TestWalletCurrency();

    private TradeService() {
    }

    public static long balance(ServerPlayer player) {
        return CURRENCY.balance(player);
    }

    public static VillageMarketData.Market market(ServerPlayer player, BlockPos desk) {
        return VillageMarketData.get(player.serverLevel()).market(player.serverLevel(), desk);
    }

    public static int countStock(ServerPlayer player, TradeOffer offer) {
        int count = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(offer.item())) count += stack.getCount();
        }
        return count;
    }

    public static Sale sell(ServerPlayer player, BlockPos desk, TradeOffer offer, int requested) {
        if (!player.server.isSameThread()) throw new IllegalStateException("Sales require server thread");
        if (requested <= 0 || requested > offer.item().getDefaultInstance().getMaxStackSize()) return new Sale(Result.NO_ITEM, 0, 0);
        VillageMarketData data = VillageMarketData.get(player.serverLevel());
        VillageMarketData.Market market = data.market(player.serverLevel(), desk);
        if (market == null) return new Sale(Result.NO_DEMAND, 0, 0);
        int available = countStock(player, offer);
        if (available == 0) return new Sale(Result.NO_ITEM, 0, 0);

        MarketMath.Batch batch = MarketMath.quoteBatch(market.basePrice(offer), market.stock(offer), requested, available);
        int amount = batch.amount();
        long payment = batch.payment();
        if (amount == 0) return new Sale(Result.NO_DEMAND, 0, 0);
        var before=harvesttrade.trading.PlayerTradeTransaction.snapshot(player);
        var after=before.stream().map(ItemStack::copy).toList();
        int remaining = amount;
        for (int slot = 0; slot < after.size() && remaining > 0; slot++) {
            ItemStack stack = after.get(slot);
            if (!stack.is(offer.item())) continue;
            int take = Math.min(remaining, stack.getCount());
            stack.shrink(take);
            remaining -= take;
        }
        if(remaining!=0 || !harvesttrade.trading.PlayerTradeTransaction.commit(player,before,after,()->CURRENCY.tryCredit(player,payment)))return new Sale(Result.PAYMENT_FAILED,0,0);
        data.recordSale(market, offer, amount);
        return new Sale(Result.SOLD, amount, payment);
    }

    public record Sale(Result result, int amount, long payment) {
    }

    public enum Result {
        SOLD,
        NO_ITEM,
        NO_DEMAND,
        PAYMENT_FAILED
    }
}
