package harvesttrade.mixin;
import harvesttrade.warehouse.*;import java.util.UUID;import net.minecraft.world.level.block.entity.BlockEntity;import net.minecraftforge.items.IItemHandlerModifiable;import org.spongepowered.asm.mixin.*;import org.spongepowered.asm.mixin.injection.*;import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(targets="io.github.mortuusars.wares.block.entity.DeliveryTableBlockEntity",remap=false)
public abstract class WaresTableMixin implements WaresAccess {
 @Shadow protected boolean canDeliverManually;@Shadow protected boolean deliveringManually;@Shadow protected int progress;@Shadow protected UUID ownerUUID;@Shadow public abstract IItemHandlerModifiable getInventory();
 public IItemHandlerModifiable htInventory(){return getInventory();}public UUID htNativeOwner(){return ownerUUID;}
 @Inject(method="serverTick",at=@At("HEAD"),cancellable=true)private void htTick(CallbackInfo ci){if(Warehouses.managed((BlockEntity)(Object)this)){canDeliverManually=true;deliveringManually=false;progress=0;ci.cancel();}}
 @Inject(method="deliver",at=@At("HEAD"),cancellable=true)private void htDeliver(int batches,CallbackInfoReturnable<Integer> ci){if(Warehouses.managed((BlockEntity)(Object)this)||Warehouses.nativeRestricted((BlockEntity)(Object)this))ci.setReturnValue(0);}
 @Inject(method="startManualDelivery",at=@At("HEAD"),cancellable=true)private void htStart(CallbackInfo ci){if(Warehouses.managed((BlockEntity)(Object)this))ci.cancel();}
}
