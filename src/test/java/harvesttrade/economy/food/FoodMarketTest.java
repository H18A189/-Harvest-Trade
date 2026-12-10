package harvesttrade.economy.food;

import harvesttrade.currency.MicroMoney;
import java.util.*;
import java.util.concurrent.*;
import java.nio.file.*;
import net.minecraft.nbt.*;

public final class FoodMarketTest {
    private static int checks;
    private static final class Wallet implements FoodMarket.Account {
        int inventory = 1000;
        long paid;
        @Override public boolean exchange(FoodMarket.Product product, FoodMarket.Quality quality, int amount, long payment) {
            if (inventory < amount || payment > Long.MAX_VALUE - paid) return false;
            inventory -= amount; paid += payment; return true;
        }
    }
    private static FoodMarket.Quote sell(FoodMarket market, FoodMarket.Product product, FoodMarket.Quality quality, int amount, Wallet wallet) {
        var quote = market.quote(product, quality, amount);
        check(market.commit(quote, quote.accepted(), wallet) == FoodMarket.Result.SOLD, "sale failed");
        return quote;
    }
    public static void main(String[] args) throws Exception {
        for (var quality : FoodMarket.Quality.values()) {
            for (var product : FoodMarket.Product.values()) {
                FoodMarket whole = new FoodMarket(0), split = new FoodMarket(0);
                Wallet first = new Wallet(), second = new Wallet();
                sell(whole, product, quality, 64, first);
                for (int batch = 0; batch < 4; batch++) sell(split, product, quality, 16, second);
                check(first.paid == second.paid && whole.snapshot().stock().equals(split.snapshot().stock()), "batch rounding exploit");
            }
        }
        check(FoodMarket.price(FoodMarket.Product.EGG, FoodMarket.Quality.B, 1) == 10969, "half up");
        FoodMarket shared = new FoodMarket(100);
        Wallet player1 = new Wallet(), player2 = new Wallet();
        check(sell(shared, FoodMarket.Product.EGG, FoodMarket.Quality.B, 128, player1).paymentMicrocoins() == 1154016, "reference egg payout");
        var partial = shared.quote(FoodMarket.Product.SALAD, FoodMarket.Quality.B, 128);
        check(partial.accepted() == 23 && partial.paymentMicrocoins() == 245097, "reference partial sale");
        check(shared.commit(partial, 128, player2) == FoodMarket.Result.CONFIRM_QUANTITY, "unconfirmed partial sale");
        check(shared.commit(partial, 23, player2) == FoodMarket.Result.SOLD, "confirmed partial sale");
        check(shared.snapshot().budget() == 887, "shared village budget");
        check(shared.commit(partial, 23, player2) == FoodMarket.Result.STALE_QUOTE, "quote replay");
        shared.advance(24100);
        check(shared.snapshot().stock().get(FoodMarket.Product.EGG) == 74 && shared.snapshot().stock().get(FoodMarket.Product.SALAD) == 13, "largest remainder distribution");
        check(shared.snapshot().budget() == 800887, "daily budget replenishment");
        var snapshot = shared.snapshot(); shared.advance(24100); shared.advance(0);
        check(snapshot.equals(shared.snapshot()), "repeat tick or time rollback");
        shared.advance(Long.MAX_VALUE);
        check(shared.snapshot().stock().values().stream().mapToInt(Integer::intValue).sum() == 0 && shared.snapshot().budget() == FoodMarket.BUDGET_CAP, "large catchup cap");
        var full = new FoodMarket(new FoodMarket.State(UUID.randomUUID(), Map.of(FoodMarket.Product.EGG, 256), FoodMarket.BUDGET_CAP, 0, 0));
        check(full.quote(FoodMarket.Product.BEEF, FoodMarket.Quality.S, 64).accepted() == 0, "aggregate capacity bypass");
        var emptyWallet = new Wallet(); emptyWallet.inventory = 0;
        var fresh = new FoodMarket(0); var before = fresh.snapshot(); var quote = fresh.quote(FoodMarket.Product.EGG, FoodMarket.Quality.B, 1);
        check(fresh.commit(quote, 1, emptyWallet) == FoodMarket.Result.ACCOUNT_REJECTED && before.equals(fresh.snapshot()), "inventory failure changed market");
        var poor = new FoodMarket(new FoodMarket.State(UUID.randomUUID(), Map.of(), 1, 0, 0));
        check(poor.quote(FoodMarket.Product.BEEF, FoodMarket.Quality.D, 64).accepted() == 0, "discount to remaining budget");
        concurrentSales();
        var micro = new MicroMoney.Balance(27, 0);
        for (int index = 0; index < 10000; index++) micro = MicroMoney.credit(micro.coins(), micro.remainder(), 1);
        check(micro.coins() == 28 && micro.remainder() == 0, "fractional migration/rounding");
        check(MicroMoney.credit(Long.MAX_VALUE, 0, 1).remainder() == 1, "legacy huge whole balance");
        boolean rejected = false;
        try { MicroMoney.credit(Long.MAX_VALUE, 9999, 1); } catch (ArithmeticException expected) { rejected = true; }
        check(rejected, "wallet overflow");
        persistence();
        check(!FoodMarkets.publicTradingEnabled(), "food trading must remain closed until server configuration is loaded");
        System.out.println("FOOD_P1 PASS checks=" + checks);
    }

    private static void concurrentSales() throws Exception {
        FoodMarket market = new FoodMarket(0);
        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Wallet> wallets = new ArrayList<>();
        List<Future<?>> futures = new ArrayList<>();
        try {
            for (int index = 0; index < 32; index++) {
                Wallet wallet = new Wallet(); wallets.add(wallet);
                futures.add(pool.submit(() -> {
                    for (int retry = 0; retry < 1000; retry++) {
                        var quote = market.quote(FoodMarket.Product.EGG, FoodMarket.Quality.D, 16);
                        if (quote.accepted() == 0) return;
                        var result = market.commit(quote, quote.accepted(), wallet);
                        if (result == FoodMarket.Result.SOLD) return;
                        if (result != FoodMarket.Result.STALE_QUOTE) throw new AssertionError(result);
                    }
                    throw new AssertionError("transaction starvation");
                }));
            }
            for (var future : futures) future.get(10, TimeUnit.SECONDS);
        } finally { pool.shutdownNow(); }
        long credited = wallets.stream().mapToLong(wallet -> wallet.paid).sum();
        long sold = wallets.stream().mapToLong(wallet -> 1000 - wallet.inventory).sum();
        check(credited + market.snapshot().budget() == FoodMarket.BUDGET_CAP, "concurrent budget conservation");
        check(sold == 256 && market.snapshot().stock().get(FoodMarket.Product.EGG) == 256, "concurrent stock overflow/lost inventory");
    }

    private static void persistence() throws Exception {
        FoodMarket market = new FoodMarket(400);
        sell(market, FoodMarket.Product.CHICKEN, FoodMarket.Quality.A, 16, new Wallet());
        var state = market.snapshot();
        CompoundTag root = new CompoundTag(), entry = new CompoundTag(), stock = new CompoundTag();
        root.putInt("Schema", 1); entry.putUUID("Village", UUID.randomUUID()); entry.putUUID("Identity", state.identity());
        entry.putLong("Desk", 123); entry.putLong("Budget", state.budget()); entry.putLong("LastUpdate", state.lastUpdate()); entry.putLong("Revision", state.revision());
        state.stock().forEach((product, amount) -> stock.putInt(product.id, amount)); entry.put("Stock", stock);
        ListTag entries = new ListTag(); entries.add(entry); root.put("Markets", entries);
        var data = FoodMarkets.load(root); var encoded = data.save(new CompoundTag());
        Path file = Files.createTempFile("harvesttrade-food-p1-", ".dat");
        try {
            NbtIo.writeCompressed(encoded, file.toFile());
            var restored = FoodMarkets.load(NbtIo.readCompressed(file.toFile()));
            check(encoded.equals(restored.save(new CompoundTag())), "NBT disk restart roundtrip");
        } finally { Files.delete(file); }
        check(FoodMarkets.load(new CompoundTag()).save(new CompoundTag()).getList("Markets", Tag.TAG_COMPOUND).isEmpty(), "old save migration");
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }
}
