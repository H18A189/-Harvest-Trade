package harvesttrade.trading;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

public final class Buyer extends PathfinderMob {
    private static final String VILLAGE_TAG = "VillageId";
    private static final Component MENU_TITLE = Component.translatable("menu.harvesttrade.buyer");

    @Nullable
    private UUID villageId;

    public Buyer(EntityType<? extends Buyer> type, Level level) {
        super(type, level);
        setNoAi(true);
        setPersistenceRequired();
        setInvulnerable(true);
        setCustomName(Component.translatable(type.getDescriptionId()));
        setCustomNameVisible(true);
    }

    public void assignVillage(UUID villageId) {
        this.villageId = villageId;
    }

    @Nullable
    public UUID villageId() {
        return villageId;
    }

    boolean canTradeWith(Player player) {
        return villageId != null && isAlive() && player.isAlive() && !player.isSpectator()
                && level() == player.level() && distanceToSqr(player) <= 64.0;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        if (level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer && canTradeWith(player)
                && level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            net.minecraft.core.BlockPos desk = harvesttrade.settlements.VillageBuyerSpawner.deskForVillage(serverLevel, villageId);
            if (desk == null || !harvesttrade.settlements.VillageBuyerSpawner.isMarketSite(serverLevel, desk)) {
                return InteractionResult.PASS;
            }
            BuyerMenu.open(serverPlayer,desk,this::canTradeWith,MENU_TITLE);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (villageId != null) {
            tag.putUUID(VILLAGE_TAG, villageId);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        villageId = tag.hasUUID(VILLAGE_TAG) ? tag.getUUID(VILLAGE_TAG) : null;
    }

    @Override
    public boolean canChangeDimensions() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
