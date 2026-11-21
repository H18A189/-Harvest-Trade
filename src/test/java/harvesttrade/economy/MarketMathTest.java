package harvesttrade.economy;

public final class MarketMathTest {
    private MarketMathTest() {
    }

    public static void main(String[] args) {
        check(MarketMath.price(2, 0) == 3, "high demand price");
        check(MarketMath.price(3, 16) == 3, "normal demand price");
        check(MarketMath.price(2, 48) == 1, "low demand price");
        check(MarketMath.price(3, 64) == 1, "surplus price");
        check(MarketMath.price(2, 97) == 0, "halted purchase");
        check(MarketMath.demand(97) == 3, "no demand indicator");
        check(MarketMath.quoteBatch(2, 0, 64, 64).equals(new MarketMath.Batch(64, 128)),
                "64 items cross price tiers");
        check(MarketMath.quoteBatch(2, 48, 64, 64).equals(new MarketMath.Batch(49, 49)),
                "batch stops at market saturation");
        check(MarketMath.afterDays(80, 16, 3) == 32, "three days of consumption");
        check(MarketMath.afterDays(32, 16, 0) == 32, "no duplicate consumption");
        check(MarketMath.afterDays(97, 16, Long.MAX_VALUE) == 0, "large unloaded interval");
        check(MarketMath.afterDays(50, 0, 10) == 50, "disabled consumption");
        System.out.println("MARKET_MATH PASS");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
