package harvesttrade.trading;

import com.google.common.collect.ImmutableSet;
import harvesttrade.block.ScalesRegistry;
import harvesttrade.block.TradingScalesBlock;
import harvesttrade.core.HarvestTrade;
import java.util.stream.Collectors;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class TradingRegistry {
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, HarvestTrade.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, HarvestTrade.MOD_ID);
    private static final DeferredRegister<PoiType> POI_TYPES =
            DeferredRegister.create(ForgeRegistries.POI_TYPES, HarvestTrade.MOD_ID);
    private static final DeferredRegister<VillagerProfession> PROFESSIONS =
            DeferredRegister.create(ForgeRegistries.VILLAGER_PROFESSIONS, HarvestTrade.MOD_ID);

    public static final RegistryObject<EntityType<Buyer>> BUYER = ENTITIES.register("buyer", () ->
            EntityType.Builder.of(Buyer::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(8)
                    .noSummon()
                    .build(HarvestTrade.MOD_ID + ":buyer"));
    public static final RegistryObject<MenuType<BuyerMenu>> BUYER_MENU = MENUS.register("buyer", () ->
            net.minecraftforge.common.extensions.IForgeMenuType.create(BuyerMenu::new));
    public static final RegistryObject<PoiType> TRADING_SCALES_POI = POI_TYPES.register("trading_scales", () ->
            new PoiType(ScalesRegistry.TRADING_SCALES.get().getStateDefinition().getPossibleStates().stream()
                    .filter(state -> state.getValue(TradingScalesBlock.MARKET))
                    .collect(Collectors.toUnmodifiableSet()), 1, 1));
    public static final RegistryObject<VillagerProfession> CROP_BUYER = PROFESSIONS.register("crop_buyer", () ->
            new VillagerProfession("crop_buyer", TradingRegistry::isTradingScales, TradingRegistry::isTradingScales,
                    ImmutableSet.of(), ImmutableSet.of(), SoundEvents.VILLAGER_WORK_CARTOGRAPHER));

    private TradingRegistry() {
    }

    public static void register(IEventBus bus) {
        BuyerProtocol.register();
        ENTITIES.register(bus);
        MENUS.register(bus);
        POI_TYPES.register(bus);
        PROFESSIONS.register(bus);
        bus.addListener(TradingRegistry::registerAttributes);
    }

    private static boolean isTradingScales(Holder<PoiType> poi) {
        return poi.is(TRADING_SCALES_POI.getKey());
    }

    private static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(BUYER.get(), Buyer.createMobAttributes().build());
    }
}
