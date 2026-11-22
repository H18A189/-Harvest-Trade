package harvesttrade.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class ClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue PROFESSION_LABELS;
    static {
        var builder=new ForgeConfigSpec.Builder();
        PROFESSION_LABELS=builder.comment("Show Harvest & Trade profession labels within 24 blocks; normal depth-tested rendering never draws through walls.").define("professionLabels",true);
        SPEC=builder.build();
    }
    private ClientConfig() { }
}
