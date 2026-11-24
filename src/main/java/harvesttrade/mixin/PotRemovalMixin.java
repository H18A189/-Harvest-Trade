package harvesttrade.mixin;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(targets="vectorwing.farmersdelight.common.block.CookingPotBlock",remap=false)
public abstract class PotRemovalMixin {
 @Inject(method={"onRemove","m_6810_"},at=@At("HEAD"),remap=false)private void ht$remove(BlockState old,Level level,BlockPos pos,BlockState next,boolean moving,CallbackInfo ci){if(level instanceof net.minecraft.server.level.ServerLevel l && old.getBlock()!=next.getBlock()){var be=l.getBlockEntity(pos);if(be!=null)harvesttrade.nativecooking.NativeCredits.get(l).remove(be);}}
}
