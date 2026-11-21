package harvesttrade.currency;

public final class MicroMoney {
    public static final long SCALE = 10000;
    private MicroMoney() { }
    public record Balance(long coins, int remainder) { }

    public static Balance credit(long coins, int remainder, long microcoins) {
        if (coins < 0 || remainder < 0 || remainder >= SCALE || microcoins <= 0)
            throw new IllegalArgumentException("Invalid money value");
        long fraction = remainder + microcoins % SCALE;
        long whole = Math.addExact(coins, microcoins / SCALE);
        whole = Math.addExact(whole, fraction / SCALE);
        return new Balance(whole, (int) (fraction % SCALE));
    }
}
