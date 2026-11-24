package harvesttrade.core;

import com.mojang.logging.LogUtils;
import harvesttrade.block.ScalesRegistry;
import harvesttrade.economy.EconomyConfig;
import harvesttrade.trading.TradingRegistry;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(HarvestTrade.MOD_ID)
public final class HarvestTrade {
    public static final String MOD_ID = "harvesttrade";
    private static final Logger LOGGER = LogUtils.getLogger();

    public HarvestTrade(FMLJavaModLoadingContext context) {
        harvesttrade.mentor.Mentor.register(context.getModEventBus());
        harvesttrade.cooking.Cooking.register(context.getModEventBus());
        harvesttrade.encyclopedia.Encyclopedias.register(context.getModEventBus());
        ScalesRegistry.register(context.getModEventBus());
        TradingRegistry.register(context.getModEventBus());
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, EconomyConfig.SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, harvesttrade.config.ClientConfig.SPEC, "harvesttrade-client.toml");
        LOGGER.info("Harvest & Trade initialized ({})", MOD_ID);
    }
}
