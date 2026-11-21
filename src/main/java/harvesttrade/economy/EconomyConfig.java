package harvesttrade.economy;

import net.minecraftforge.common.ForgeConfigSpec;

public final class EconomyConfig {
    public static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.IntValue WHEAT_PER_DAY;
    private static final ForgeConfigSpec.IntValue CARROT_PER_DAY;
    private static final ForgeConfigSpec.IntValue POTATO_PER_DAY;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("dailyConsumption");
        WHEAT_PER_DAY = builder.defineInRange("wheat", 16, 0, 10000);
        CARROT_PER_DAY = builder.defineInRange("carrot", 12, 0, 10000);
        POTATO_PER_DAY = builder.defineInRange("potato", 12, 0, 10000);
        builder.pop();
        SPEC = builder.build();
    }

    private EconomyConfig() {
    }

    public static int consumption(TradeOffer offer) {
        return switch (offer) {
            case WHEAT -> WHEAT_PER_DAY.get();
            case CARROT -> CARROT_PER_DAY.get();
            case POTATO -> POTATO_PER_DAY.get();
        };
    }
}
