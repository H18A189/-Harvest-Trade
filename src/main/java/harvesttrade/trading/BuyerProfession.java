package harvesttrade.trading;

import harvesttrade.core.HarvestTrade;
import harvesttrade.settlements.VillageBuyerSpawner;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;

@Mod.EventBusSubscriber(modid = HarvestTrade.MOD_ID)
public final class BuyerProfession {
    private static final Component MENU_TITLE = Component.translatable("menu.harvesttrade.buyer");
    private static final Component TRADE_UNAVAILABLE = Component.translatable("message.harvesttrade.buyer.unavailable");

    private BuyerProfession() {
    }

    @SubscribeEvent
    public static void onVillagerInteract(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || player.isSpectator()
                || !(event.getTarget() instanceof Villager villager) || !isBuyer(villager) || villager.isBaby()) {
            return;
        }

        if (player instanceof ServerPlayer serverPlayer) {
            if (canTradeWith(villager, player)) {
                net.minecraft.core.BlockPos desk = villager.getBrain().getMemory(MemoryModuleType.JOB_SITE)
                        .orElseThrow().pos();
                BuyerMenu.open(serverPlayer,desk,
                                customer -> canTradeWith(villager, customer) && villager.getBrain()
                                        .getMemory(MemoryModuleType.JOB_SITE).map(site -> site.pos().equals(desk))
                                        .orElse(false),
                        MENU_TITLE);
            } else {
                serverPlayer.displayClientMessage(TRADE_UNAVAILABLE, true);
            }
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(player.level().isClientSide));
        event.setCanceled(true);
    }

    static boolean canTradeWith(Villager villager, Player player) {
        if (!(villager.level() instanceof ServerLevel level) || level != player.level()
                || !villager.isAlive() || villager.isBaby() || villager.isSleeping() || !isBuyer(villager)
                || !player.isAlive() || player.isSpectator() || villager.distanceToSqr(player) > 64.0
                || villager.getBrain().isActive(Activity.PANIC)) {
            return false;
        }

        return villager.getBrain().getMemory(MemoryModuleType.JOB_SITE)
                .filter(site -> site.dimension().equals(level.dimension()))
                .map(GlobalPos::pos)
                .filter(pos -> VillageBuyerSpawner.isMarketSite(level, pos))
                .isPresent();
    }

    private static boolean isBuyer(Villager villager) {
        return villager.getVillagerData().getProfession() == TradingRegistry.CROP_BUYER.get();
    }
}
