package harvesttrade.mixin;
import java.util.*;
import net.minecraft.stats.ServerRecipeBook;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(value=ServerRecipeBook.class,remap=false)
public abstract class RecipeBookGuardMixin {
 @Inject(method={"addRecipes","m_12791_"},at=@At("HEAD"),cancellable=true,remap=false)
 private void ht$filter(Collection<Recipe<?>> recipes,ServerPlayer p,CallbackInfoReturnable<Integer> ci){var safe=recipes.stream().filter(r->harvesttrade.nativecooking.KnowledgeCatalog.known(p,r)).toList();if(safe.size()!=recipes.size())ci.setReturnValue(((ServerRecipeBook)(Object)this).addRecipes(safe,p));}
 @Inject(method={"sendInitialRecipeBook","m_12789_"},at=@At("HEAD"),remap=false)
 private void ht$initial(ServerPlayer p,CallbackInfo ci){harvesttrade.cooking.CulinaryKnowledge.ensureMigration(p);var hidden=p.server.getRecipeManager().getRecipes().stream().filter(r->!harvesttrade.nativecooking.KnowledgeCatalog.known(p,r)).toList();((ServerRecipeBook)(Object)this).removeRecipes(hidden,p);}
}
