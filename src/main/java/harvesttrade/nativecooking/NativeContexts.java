package harvesttrade.nativecooking;
import java.util.*;
import java.lang.reflect.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.items.IItemHandler;
public final class NativeContexts {
    private record Click(BlockEntity host,ServerPlayer actor,List<ItemStack> before){}
    private record Work(BlockEntity host,UUID actor,Recipe<?> recipe){}
    private static final ThreadLocal<Click> click=new ThreadLocal<>();
    private static final ThreadLocal<BlockEntity> pot=new ThreadLocal<>(),board=new ThreadLocal<>();
    private static final ThreadLocal<ServerPlayer> actor=new ThreadLocal<>();
    private static final ThreadLocal<ServerPlayer> craftActor=new ThreadLocal<>();
    private static final ThreadLocal<Work> work=new ThreadLocal<>();
    public static boolean real(ServerPlayer p){return !(p instanceof FakePlayer) && p.isAlive() && !p.hasDisconnected();}
    public static boolean restricted(Recipe<?> recipe,Level level){return level!=null && !level.isClientSide && harvesttrade.production.ProductionRules.blocked(harvesttrade.production.ProductionControl.config,recipe.getId().toString(),Set.of(KnowledgeCatalog.product(recipe,level.registryAccess())),Set.of());}
    public static boolean nativeSource(Recipe<?> r){if(!NativeMixinStatus.ready)return false;String name=r.getClass().getName();return name.equals("net.minecraft.world.item.crafting.ShapedRecipe") || name.equals("net.minecraft.world.item.crafting.ShapelessRecipe") || name.equals("vectorwing.farmersdelight.common.crafting.CookingPotRecipe") || name.equals("vectorwing.farmersdelight.common.crafting.CuttingBoardRecipe");}
    public static boolean crafting(CraftingContainer container,Level level){
        if(!(level instanceof ServerLevel l))return true;
        for(var p:l.getServer().getPlayerList().getPlayers())if(real(p) && p.level()==level && p.containerMenu.stillValid(p)){
            for(Class<?> type=container.getClass();type!=null;type=type.getSuperclass())for(var f:type.getDeclaredFields())if(AbstractContainerMenu.class.isAssignableFrom(f.getType()))try{f.setAccessible(true);if(f.get(container)==p.containerMenu)return true;}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
        }return false;
    }
    public static BlockEntity host(AbstractContainerMenu menu,ServerPlayer p){
        if(!real(p) || p.containerMenu!=menu || !menu.stillValid(p) || !menu.getClass().getName().equals("vectorwing.farmersdelight.common.block.entity.container.CookingPotMenu"))return null;
        try{var be=(BlockEntity)menu.getClass().getField("blockEntity").get(menu);if(be.getLevel()!=p.level() || p.serverLevel().getBlockEntity(be.getBlockPos())!=be || p.distanceToSqr(be.getBlockPos().getX()+.5,be.getBlockPos().getY()+.5,be.getBlockPos().getZ()+.5)>64)return null;return be;}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    public static void beginClick(AbstractContainerMenu menu,Player player){click.remove();craftActor.remove();if(player instanceof ServerPlayer p){if(real(p) && p.containerMenu==menu && menu.stillValid(p) && (menu.getClass()==CraftingMenu.class || menu.getClass()==InventoryMenu.class))craftActor.set(p);var be=host(menu,p);if(be!=null){NativeCredits.get(p.serverLevel()).reconcile(be);click.set(new Click(be,p,NativeCredits.snapshot(be)));}}}
    public static void endClick(){var c=click.get();click.remove();craftActor.remove();if(c!=null)NativeCredits.get(c.actor.serverLevel()).manual(c.host,c.actor.getUUID(),c.before);}
    public static boolean confirmedCraft(ServerPlayer p){return craftActor.get()==p && StackWalker.getInstance().walk(s->s.anyMatch(f->f.getClassName().equals("net.minecraft.world.inventory.AbstractContainerMenu") && (f.getMethodName().equals("clicked") || f.getMethodName().equals("m_150399_"))));}
    public static void endPlacement(Recipe<?> recipe){
        var c=click.get();click.remove();if(c==null)return;
        // A real, knowledgeable player explicitly requested the native placement. Only approve its matching recipe.
        var wrapper=new net.minecraftforge.items.wrapper.RecipeWrapper((net.minecraftforge.items.IItemHandlerModifiable)NativeCredits.inventory(c.host));
        @SuppressWarnings("unchecked") var typed=(Recipe<net.minecraft.world.Container>)(Recipe<?>)recipe;
        if(typed.matches(wrapper,c.actor.level()))NativeCredits.get(c.actor.serverLevel()).manual(c.host,c.actor.getUUID(),java.util.Collections.nCopies(6,ItemStack.EMPTY));
    }
    public static void enterPot(BlockEntity be){NativeCredits.inventory(be);pot.set(be);}
    public static void exitPot(){pot.remove();}
    public static boolean recipeWrapper(Object wrapper,Level level,boolean cutting){
        if(level.isClientSide)return true;BlockEntity be=cutting?board.get():pot.get();
        if(be==null && !cutting && level instanceof ServerLevel l)for(var p:l.getServer().getPlayerList().getPlayers()){var candidate=host(p.containerMenu,p);if(candidate!=null && wrapperMatches(wrapper,candidate)){be=candidate;break;}}
        return be!=null && be.getLevel()==level && wrapperMatches(wrapper,be) && (!cutting || actor.get()!=null);
    }
    private static boolean wrapperMatches(Object wrapper,BlockEntity be){var inv=NativeCredits.inventory(be);for(Class<?> type=wrapper.getClass();type!=null;type=type.getSuperclass())for(var f:type.getDeclaredFields())if(IItemHandler.class.isAssignableFrom(f.getType()))try{f.setAccessible(true);if(f.get(wrapper)==inv)return true;}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}return false;}
    public static boolean canCook(BlockEntity be,Recipe<?> recipe){return !restricted(recipe,be.getLevel()) || be.getLevel() instanceof ServerLevel l && NativeCredits.get(l).owner(be)!=null;}
    public static void beforeCook(BlockEntity be,Recipe<?> r){work.remove();if(be.getLevel() instanceof ServerLevel l)work.set(new Work(be,NativeCredits.get(l).owner(be),r));}
    public static void afterCook(boolean completed){var state=work.get();work.remove();if(state!=null && state.host.getLevel() instanceof ServerLevel l){var credits=NativeCredits.get(l);credits.reconcile(state.host);if(completed)credits.learned(l,state.actor,KnowledgeCatalog.product(state.recipe,l.registryAccess()));}}
    public static void enterBoard(BlockEntity be,Player player){board.set(be);actor.set(player instanceof ServerPlayer p && real(p) && p.level()==be.getLevel() && p.serverLevel().getBlockEntity(be.getBlockPos())==be && p.distanceToSqr(be.getBlockPos().getX()+.5,be.getBlockPos().getY()+.5,be.getBlockPos().getZ()+.5)<=64?p:null);}
    public static void exitBoard(){board.remove();actor.remove();}
    public static boolean spawn(Level level,net.minecraft.world.entity.Entity entity){boolean added=level.addFreshEntity(entity);var p=actor.get();if(added && p!=null && level==p.level() && entity instanceof net.minecraft.world.entity.item.ItemEntity item)harvesttrade.cooking.CulinaryKnowledge.discover(p,String.valueOf(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(item.getItem().getItem())));return added;}
    private static final ThreadLocal<String> skilletResult=new ThreadLocal<>();
    public static void skilletStart(ItemStack skillet,Level level,net.minecraft.world.entity.LivingEntity user){skilletResult.remove();if(user instanceof ServerPlayer p && real(p) && p.isUsingItem() && p.getUseItem()==skillet && skillet.hasTag() && skillet.getTag().contains("Cooking")){
        ItemStack input=ItemStack.of(skillet.getTag().getCompound("Cooking"));var recipe=level.getRecipeManager().getRecipeFor(RecipeType.CAMPFIRE_COOKING,new net.minecraft.world.SimpleContainer(input),level);recipe.ifPresent(r->skilletResult.set(KnowledgeCatalog.product(r,level.registryAccess())));
    }}
    public static void skilletEnd(ItemStack skillet,net.minecraft.world.entity.LivingEntity user){String result=skilletResult.get();skilletResult.remove();if(result!=null && user instanceof ServerPlayer p && (!skillet.hasTag() || !skillet.getTag().contains("Cooking")))harvesttrade.cooking.CulinaryKnowledge.discover(p,result);}
    public static void clear(){click.remove();craftActor.remove();pot.remove();board.remove();actor.remove();work.remove();skilletResult.remove();}
    private NativeContexts(){}
}
