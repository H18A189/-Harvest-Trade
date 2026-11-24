package harvesttrade.mixin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import harvesttrade.nativecooking.NativeContexts;
@Mixin(value={ShapedRecipe.class,ShapelessRecipe.class},remap=false)
public abstract class CraftingGuardMixin {
 @Inject(method={"matches(Lnet/minecraft/world/inventory/CraftingContainer;Lnet/minecraft/world/level/Level;)Z","m_5818_(Lnet/minecraft/world/inventory/CraftingContainer;Lnet/minecraft/world/level/Level;)Z"},at=@At("HEAD"),cancellable=true,remap=false)
 private void ht$guard(CraftingContainer inv,Level level,CallbackInfoReturnable<Boolean> ci){if(NativeContexts.restricted((Recipe<?>)(Object)this,level) && !NativeContexts.crafting(inv,level))ci.setReturnValue(false);}
}
