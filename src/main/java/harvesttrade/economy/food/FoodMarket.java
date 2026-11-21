package harvesttrade.economy.food;

import java.util.*;

public final class FoodMarket {
    public static final int SCALE = 10000;
    public static final int CAPACITY = 256;
    public static final long BUDGET_CAP = 140L * SCALE;
    private static final int[] POINTS = {0, 32, 64, 96, 128, 192, 256};
    private static final int[] FACTORS = {11000, 10000, 9000, 8000, 7000, 3500, 0};
    private final EnumMap<Product, Integer> stock = new EnumMap<>(Product.class);
    private long budget = BUDGET_CAP;
    private long lastUpdate;
    private long revision;
    private final UUID identity;

    private static Map<Quality,Integer> qualityPrices = Map.of(Quality.S,140,Quality.A,120,Quality.B,100,Quality.C,80,Quality.D,60);

    public static void configureQualityPrices(Map<Quality,Integer> prices) {
        var checked = Map.copyOf(prices);
        for (var quality : Quality.values()) if (!checked.containsKey(quality) || checked.get(quality)<1 || checked.get(quality)>10000) throw new IllegalArgumentException("Five quality price percentages in 1..10000 are required");
        qualityPrices = checked;
    }

    public enum Quality {
        S(140), A(120), B(100), C(80), D(60);
        final int percent;
        Quality(int percent) { this.percent = percent; }
        public int percent() { return qualityPrices.getOrDefault(this,percent); }
        public static Quality fromAccuracy(int accuracy) {
            if(accuracy<0 || accuracy>100)throw new IllegalArgumentException("Accuracy must be 0..100");
            return accuracy>=95?S:accuracy>=80?A:accuracy>=60?B:accuracy>=35?C:D;
        }
    }

    public enum Product {
        EGG("farmersdelight:egg_sandwich", 10000),
        SALAD("farmersdelight:mixed_salad", 10000),
        CHICKEN("farmersdelight:chicken_sandwich", 15000),
        BEEF("farmersdelight:beef_stew", 18000);
        public final String id;
        public final int baseMicrocoins;
        Product(String id, int baseMicrocoins) { this.id = id; this.baseMicrocoins = baseMicrocoins; }
    }

    public interface Account {
        boolean exchange(Product product, Quality quality, int amount, long paymentMicrocoins);
    }

    public record Quote(UUID market, long revision, Product product, Quality quality, int requested,
                        int accepted, long paymentMicrocoins) { }
    public record State(UUID identity, Map<Product, Integer> stock, long budget, long lastUpdate, long revision) { }
    public enum Result { SOLD, STALE_QUOTE, CONFIRM_QUANTITY, NO_DEMAND_OR_BUDGET, ACCOUNT_REJECTED }

    public FoodMarket(long gameTime) {
        if (gameTime < 0) throw new IllegalArgumentException("Negative gameTime");
        identity = UUID.randomUUID();
        lastUpdate = gameTime;
    }

    public FoodMarket(State state) {
        Objects.requireNonNull(state.identity());
        if (state.budget() < 0 || state.budget() > BUDGET_CAP || state.lastUpdate() < 0 || state.revision() < 0)
            throw new IllegalArgumentException("Invalid food market state");
        state.stock().forEach((product, amount) -> {
            if (amount < 0 || amount > CAPACITY) throw new IllegalArgumentException("Invalid stock");
            stock.put(Objects.requireNonNull(product), amount);
        });
        if (total() > CAPACITY) throw new IllegalArgumentException("Food warehouse overflow");
        identity = state.identity();
        budget = state.budget(); lastUpdate = state.lastUpdate(); revision = state.revision();
    }

    public static long price(Product product, Quality quality, int existingStock) {
        Objects.requireNonNull(product); Objects.requireNonNull(quality);
        if (existingStock < 0) throw new IllegalArgumentException("Negative stock");
        if (existingStock >= CAPACITY) return 0;
        int segment = 0;
        while (existingStock >= POINTS[segment + 1]) segment++;
        int width = POINTS[segment + 1] - POINTS[segment];
        long factor = (long) FACTORS[segment] * width
                + (long) (FACTORS[segment + 1] - FACTORS[segment]) * (existingStock - POINTS[segment]);
        long numerator = (long) product.baseMicrocoins * quality.percent() * factor;
        long denominator = 100L * SCALE * width;
        return (numerator + denominator / 2) / denominator;
    }

    public synchronized Quote quote(Product product, Quality quality, int requested) {
        Objects.requireNonNull(product); Objects.requireNonNull(quality);
        if (requested < 1 || requested > CAPACITY) throw new IllegalArgumentException("Invalid quantity");
        long payment = 0;
        int amount = 0;
        while (amount < requested && total() + amount < CAPACITY) {
            long next = price(product, quality, stock.getOrDefault(product, 0) + amount);
            if (next == 0 || next > budget - payment) break;
            payment += next;
            amount++;
        }
        return new Quote(identity, revision, product, quality, requested, amount, payment);
    }

    public synchronized Result commit(Quote quote, int confirmedQuantity, Account account) {
        Objects.requireNonNull(quote); Objects.requireNonNull(account);
        if (!identity.equals(quote.market()) || quote.revision() != revision) return Result.STALE_QUOTE;
        Quote current = quote(quote.product(), quote.quality(), quote.requested());
        if (!current.equals(quote)) return Result.STALE_QUOTE;
        if (current.accepted() == 0) return Result.NO_DEMAND_OR_BUDGET;
        if (confirmedQuantity != current.accepted()) return Result.CONFIRM_QUANTITY;
        if (revision == Long.MAX_VALUE) throw new IllegalStateException("Revision exhausted");
        synchronized (account) {
            if (!account.exchange(current.product(), current.quality(), current.accepted(), current.paymentMicrocoins()))
                return Result.ACCOUNT_REJECTED;
            stock.merge(current.product(), current.accepted(), Integer::sum);
            budget -= current.paymentMicrocoins();
            revision++;
        }
        return Result.SOLD;
    }

    public synchronized void advance(long gameTime) {
        if (gameTime < lastUpdate) return;
        long days = (gameTime - lastUpdate) / 24000;
        if (days == 0) return;
        if (revision == Long.MAX_VALUE) throw new IllegalStateException("Revision exhausted");
        for (long day = 0; day < Math.min(days, 4); day++) consumeDay();
        budget = days >= 2 ? BUDGET_CAP : Math.min(BUDGET_CAP, budget + 80L * SCALE);
        lastUpdate += days * 24000;
        revision++;
    }

    private void consumeDay() {
        int total = total();
        if (total == 0) return;
        int consume = Math.min(64, total);
        EnumMap<Product, Integer> take = new EnumMap<>(Product.class);
        List<Product> order = new ArrayList<>(Arrays.asList(Product.values()));
        int assigned = 0;
        for (Product product : order) {
            int amount = stock.getOrDefault(product, 0) * consume / total;
            take.put(product, amount); assigned += amount;
        }
        order.sort(Comparator.<Product>comparingInt(product -> -(stock.getOrDefault(product, 0) * consume % total))
                .thenComparing(product -> product.id));
        for (int index = 0; index < consume - assigned; index++) take.merge(order.get(index), 1, Integer::sum);
        take.forEach((product, amount) -> stock.computeIfPresent(product, (key, value) -> value - amount));
    }

    private int total() { return stock.values().stream().mapToInt(Integer::intValue).sum(); }

    public synchronized State snapshot() {
        return new State(identity, Map.copyOf(stock), budget, lastUpdate, revision);
    }
}
