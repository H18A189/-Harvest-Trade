package harvesttrade.economy;

public final class MarketMath {
    public static final int CAPACITY = 64;
    public static final int LAST_ACCEPTED_STOCK = 96;

    private MarketMath() {
    }

    public static int price(int base, int stock) {
        if (stock < CAPACITY / 4) return (base * 3 + 1) / 2;
        if (stock < CAPACITY * 3 / 4) return base;
        if (stock < CAPACITY) return Math.max(1, base * 3 / 4);
        if (stock <= LAST_ACCEPTED_STOCK) return Math.max(1, base / 2);
        return 0;
    }

    public static int demand(int stock) {
        if (stock > LAST_ACCEPTED_STOCK) return 3;
        if (stock < CAPACITY / 4) return 0;
        if (stock < CAPACITY * 3 / 4) return 1;
        return 2;
    }

    public static int afterDays(int stock, int consumption, long days) {
        if (consumption == 0 || days == 0) return stock;
        if (days >= stock) return 0;
        return (int) Math.max(0, stock - days * consumption);
    }

    public static Batch quoteBatch(int base, int stock, int requested, int available) {
        int amount = 0;
        long payment = 0;
        while (amount < requested && amount < available) {
            int price = price(base, stock + amount);
            if (price == 0) break;
            payment += price;
            amount++;
        }
        return new Batch(amount, payment);
    }

    public record Batch(int amount, long payment) {
    }
}
