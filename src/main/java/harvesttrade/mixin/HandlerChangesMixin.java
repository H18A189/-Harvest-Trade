package harvesttrade.mixin;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(value=ItemStackHandler.class,remap=false)
public abstract class HandlerChangesMixin {
 @Inject(method="setStackInSlot",at=@At("RETURN"),remap=false)private void ht$set(int s,ItemStack v,CallbackInfo ci){harvesttrade.nativecooking.NativeCredits.handlerChanged((ItemStackHandler)(Object)this);}
 @Inject(method="insertItem",at=@At("RETURN"),remap=false)private void ht$insert(int s,ItemStack v,boolean simulation,CallbackInfoReturnable<ItemStack> ci){if(!simulation)harvesttrade.nativecooking.NativeCredits.handlerChanged((ItemStackHandler)(Object)this);}
 @Inject(method="extractItem",at=@At("RETURN"),remap=false)private void ht$extract(int s,int n,boolean simulation,CallbackInfoReturnable<ItemStack> ci){if(!simulation)harvesttrade.nativecooking.NativeCredits.handlerChanged((ItemStackHandler)(Object)this);}
}
