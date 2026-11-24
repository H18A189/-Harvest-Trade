package harvesttrade.mixin;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(targets="vectorwing.farmersdelight.common.item.SkilletItem",remap=false)
public abstract class SkilletMixin {
 @Inject(method={"finishUsingItem","m_5922_"},at=@At("HEAD"),remap=false)private void ht$before(ItemStack stack,Level level,LivingEntity user,CallbackInfoReturnable<ItemStack> ci){harvesttrade.nativecooking.NativeContexts.skilletStart(stack,level,user);}
 @Inject(method={"finishUsingItem","m_5922_"},at=@At("RETURN"),remap=false)private void ht$after(ItemStack stack,Level level,LivingEntity user,CallbackInfoReturnable<ItemStack> ci){harvesttrade.nativecooking.NativeContexts.skilletEnd(stack,user);}
}
