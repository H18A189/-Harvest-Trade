package harvesttrade.mixin;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(targets="vectorwing.farmersdelight.common.block.entity.CookingPotBlockEntity",remap=false)
public abstract class PotMixin {
 @Inject(method="getMatchingRecipe",at=@At("HEAD"),remap=false)private void ht$lookup(CallbackInfoReturnable<?> ci){harvesttrade.nativecooking.NativeContexts.enterPot((BlockEntity)(Object)this);}
 @Inject(method="getMatchingRecipe",at=@At("RETURN"),remap=false)private void ht$looked(CallbackInfoReturnable<?> ci){harvesttrade.nativecooking.NativeContexts.exitPot();}
 @Inject(method="canCook",at=@At("HEAD"),cancellable=true,remap=false)private void ht$can(@Coerce Object recipe,CallbackInfoReturnable<Boolean> ci){var be=(BlockEntity)(Object)this;if(be.getLevel()!=null && !be.getLevel().isClientSide && !harvesttrade.nativecooking.NativeContexts.canCook(be,(Recipe<?>)recipe))ci.setReturnValue(false);}
 @Inject(method="processCooking",at=@At("HEAD"),remap=false)private void ht$before(@Coerce Object r,@Coerce Object pot,CallbackInfoReturnable<Boolean> ci){harvesttrade.nativecooking.NativeContexts.beforeCook((BlockEntity)(Object)this,(Recipe<?>)r);}
 @Inject(method="processCooking",at=@At("RETURN"),remap=false)private void ht$after(@Coerce Object r,@Coerce Object pot,CallbackInfoReturnable<Boolean> ci){harvesttrade.nativecooking.NativeContexts.afterCook(ci.getReturnValueZ());}
}
