package harvesttrade.mixin;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.network.protocol.game.ServerboundPlaceRecipePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=ServerGamePacketListenerImpl.class,remap=false)
public abstract class RecipePlacementMixin {
 @Inject(method={"handlePlaceRecipe","m_7191_"},at=@At("HEAD"),cancellable=true,remap=false)
 private void ht$place(ServerboundPlaceRecipePacket packet,CallbackInfo ci){var p=((ServerGamePacketListenerImpl)(Object)this).player;if(!p.server.isSameThread())return;var r=p.server.getRecipeManager().byKey(packet.getRecipe());if(r.isPresent() && !harvesttrade.nativecooking.KnowledgeCatalog.known(p,r.get()))ci.cancel();}
}
