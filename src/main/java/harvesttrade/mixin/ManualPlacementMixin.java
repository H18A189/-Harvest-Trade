package harvesttrade.mixin;
import net.minecraft.world.inventory.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=RecipeBookMenu.class,remap=false)
public abstract class ManualPlacementMixin {
 @Inject(method={"handlePlacement","m_6951_"},at=@At("HEAD"),cancellable=true,remap=false)private void ht$before(boolean shift,Recipe<?> r,ServerPlayer p,CallbackInfo ci){if(!harvesttrade.nativecooking.KnowledgeCatalog.known(p,r)){ci.cancel();return;}harvesttrade.nativecooking.NativeContexts.beginClick((AbstractContainerMenu)(Object)this,p);}
 @Inject(method={"handlePlacement","m_6951_"},at=@At("RETURN"),remap=false)private void ht$after(boolean shift,Recipe<?> r,ServerPlayer p,CallbackInfo ci){harvesttrade.nativecooking.NativeContexts.endPlacement(r);}
}
