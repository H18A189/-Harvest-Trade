package harvesttrade.mixin;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(targets="vectorwing.farmersdelight.common.utility.ItemUtils",remap=false)
public abstract class OutputMixin {
 @Group(name="ht$spawn",min=1) @Redirect(method="spawnItemEntity",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;m_7967_(Lnet/minecraft/world/entity/Entity;)Z"),require=0,remap=false)
 private static boolean ht$spawn(Level level,Entity entity){return harvesttrade.nativecooking.NativeContexts.spawn(level,entity);}
 @Group(name="ht$spawn",min=1) @Redirect(method="spawnItemEntity",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"),require=0,remap=false)
 private static boolean ht$namedSpawn(Level level,Entity entity){return harvesttrade.nativecooking.NativeContexts.spawn(level,entity);}
}
