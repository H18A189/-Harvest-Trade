package harvesttrade.mixin;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.items.wrapper.RecipeWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(targets={"vectorwing.farmersdelight.common.crafting.CookingPotRecipe","vectorwing.farmersdelight.common.crafting.CuttingBoardRecipe"},remap=false)
public abstract class NativeRecipeMixin {
 @Inject(method="matches(Lnet/minecraftforge/items/wrapper/RecipeWrapper;Lnet/minecraft/world/level/Level;)Z",at=@At("HEAD"),cancellable=true,remap=false)
 private void ht$guard(RecipeWrapper inv,Level level,CallbackInfoReturnable<Boolean> ci){var r=(Recipe<?>)(Object)this;if(harvesttrade.nativecooking.NativeContexts.restricted(r,level) && !harvesttrade.nativecooking.NativeContexts.recipeWrapper(inv,level,r.getClass().getName().endsWith("CuttingBoardRecipe")))ci.setReturnValue(false);}
}
