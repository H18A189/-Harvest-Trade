package harvesttrade.mixin;
import harvesttrade.mentor.TraderAdapters;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.item.trading.MerchantOffers;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
/** Hide emerald offers from all consumers, while retaining existing offers in saved NPC data. */
@Mixin(value=AbstractVillager.class,remap=false)
public abstract class ExternalTraderMixin {
 @Unique private MerchantOffers harvesttrade$originalOffers;
 @Inject(method={"getOffers()Lnet/minecraft/world/item/trading/MerchantOffers;","m_6616_()Lnet/minecraft/world/item/trading/MerchantOffers;"},at=@At("RETURN"),cancellable=true)
 private void harvesttrade$offers(CallbackInfoReturnable<MerchantOffers> ci){if((Object)this instanceof Villager v&&TraderAdapters.blockVanilla(v)){harvesttrade$originalOffers=ci.getReturnValue();if(!harvesttrade$originalOffers.isEmpty())ci.setReturnValue(new MerchantOffers());}}
 @Inject(method={"addAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V","m_7380_(Lnet/minecraft/nbt/CompoundTag;)V"},at=@At("RETURN"))
 private void harvesttrade$saveOffers(CompoundTag tag,CallbackInfo ci){if((Object)this instanceof Villager v&&TraderAdapters.blockVanilla(v)&&harvesttrade$originalOffers!=null&&!harvesttrade$originalOffers.isEmpty())tag.put("Offers",harvesttrade$originalOffers.createTag());}
}
