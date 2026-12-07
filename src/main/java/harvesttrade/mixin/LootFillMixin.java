package harvesttrade.mixin;

import harvesttrade.loot.RegionalLoot;
import net.minecraft.world.Container;
import net.minecraft.world.level.storage.loot.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=LootTable.class,remap=false)
public abstract class LootFillMixin {
    @Inject(method={"fill(Lnet/minecraft/world/Container;Lnet/minecraft/world/level/storage/loot/LootParams;J)V","m_287188_(Lnet/minecraft/world/Container;Lnet/minecraft/world/level/storage/loot/LootParams;J)V"},at=@At("RETURN"),remap=false)
    private void ht$afterVanillaFill(Container inventory,LootParams params,long seed,CallbackInfo ci){RegionalLoot.afterFill((LootTable)(Object)this,inventory,params,seed);}
}
