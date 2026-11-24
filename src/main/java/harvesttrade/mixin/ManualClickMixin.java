package harvesttrade.mixin;
import net.minecraft.world.inventory.*;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=AbstractContainerMenu.class,remap=false)
public abstract class ManualClickMixin {
 @Inject(method={"clicked","m_150399_"},at=@At("HEAD"),remap=false)private void ht$before(int a,int b,ClickType t,Player p,CallbackInfo ci){harvesttrade.nativecooking.NativeContexts.beginClick((AbstractContainerMenu)(Object)this,p);}
 @Inject(method={"clicked","m_150399_"},at=@At("RETURN"),remap=false)private void ht$after(int a,int b,ClickType t,Player p,CallbackInfo ci){harvesttrade.nativecooking.NativeContexts.endClick();}
}
