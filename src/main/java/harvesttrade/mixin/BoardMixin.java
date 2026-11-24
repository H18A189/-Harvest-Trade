package harvesttrade.mixin;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(targets="vectorwing.farmersdelight.common.block.entity.CuttingBoardBlockEntity",remap=false)
public abstract class BoardMixin {
 @Inject(method="processStoredItemUsingTool",at=@At("HEAD"),remap=false)private void ht$before(ItemStack tool,Player p,CallbackInfoReturnable<Boolean> ci){harvesttrade.nativecooking.NativeContexts.enterBoard((BlockEntity)(Object)this,p);}
 @Inject(method="processStoredItemUsingTool",at=@At("RETURN"),remap=false)private void ht$after(ItemStack tool,Player p,CallbackInfoReturnable<Boolean> ci){harvesttrade.nativecooking.NativeContexts.exitBoard();}
}
