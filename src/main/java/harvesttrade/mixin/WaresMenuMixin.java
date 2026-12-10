package harvesttrade.mixin;
import harvesttrade.warehouse.Warehouses;import net.minecraft.world.entity.player.Player;import net.minecraft.world.inventory.AbstractContainerMenu;import org.spongepowered.asm.mixin.Mixin;import org.spongepowered.asm.mixin.injection.*;import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(targets="io.github.mortuusars.wares.menu.DeliveryTableMenu",remap=false)
public abstract class WaresMenuMixin {
 @Inject(method={"clickMenuButton(Lnet/minecraft/world/entity/player/Player;I)Z","m_6366_(Lnet/minecraft/world/entity/player/Player;I)Z"},at=@At("HEAD"),cancellable=true)private void htButton(Player p,int id,CallbackInfoReturnable<Boolean> ci){if(Warehouses.button(p,(AbstractContainerMenu)(Object)this,id))ci.setReturnValue(true);}
}
