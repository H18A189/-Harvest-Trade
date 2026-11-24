package harvesttrade.nativecooking;
import java.util.*;
import java.lang.ref.WeakReference;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.items.IItemHandler;
/** Server SavedData only: no transferable item/BlockEntity NBT can mint manual input credits. */
public final class NativeCredits extends SavedData {
    private final CompoundTag records=new CompoundTag(),pending=new CompoundTag();
    private static final Map<IItemHandler,WeakReference<BlockEntity>> hosts=Collections.synchronizedMap(new WeakHashMap<>());
    public static NativeCredits get(ServerLevel level){return level.getServer().overworld().getDataStorage().computeIfAbsent(NativeCredits::load,NativeCredits::new,"harvesttrade_native_inputs");}
    static NativeCredits load(CompoundTag tag){var data=new NativeCredits();data.records.merge(tag.getCompound("Records"));data.pending.merge(tag.getCompound("Pending"));return data;}
    public CompoundTag save(CompoundTag tag){tag.put("Records",records.copy());tag.put("Pending",pending.copy());return tag;}
    static String key(BlockEntity be){return be.getLevel().dimension().location()+"/"+be.getBlockPos().asLong();}
    public static IItemHandler inventory(BlockEntity be){try{IItemHandler inv;try{inv=(IItemHandler)be.getClass().getMethod("getInventory").invoke(be);}catch(NoSuchMethodException absent){inv=null;for(var field:be.getClass().getDeclaredFields())if(IItemHandler.class.isAssignableFrom(field.getType())){field.setAccessible(true);inv=(IItemHandler)field.get(be);break;}if(inv==null)throw absent;}if(be.getClass().getName().equals("vectorwing.farmersdelight.common.block.entity.CookingPotBlockEntity"))hosts.put(inv,new WeakReference<>(be));return inv;}catch(ReflectiveOperationException e){throw new IllegalStateException("Unsupported native kitchen inventory",e);}}
    public static List<ItemStack> snapshot(BlockEntity be){var inv=inventory(be);var result=new ArrayList<ItemStack>();for(int slot=0;slot<6;slot++)result.add(inv.getStackInSlot(slot).copy());return result;}
    public void reconcile(BlockEntity be){
        if(!(be.getLevel() instanceof ServerLevel level) || level.getBlockEntity(be.getBlockPos())!=be)return;
        var before=records.getCompound(key(be));var inv=inventory(be);var next=before.copy();
        for(int i=0;i<6;i++){String k=String.valueOf(i);var state=next.getCompound(k);var prior=ItemStack.of(state.getCompound("Stack"));var now=inv.getStackInSlot(i);
            int credits=state.getInt("Credits");if(!ItemStack.isSameItemSameTags(prior,now))credits=0;else if(now.getCount()<prior.getCount())credits=Math.max(0,credits-(prior.getCount()-now.getCount()));
            state.putInt("Credits",Math.min(credits,now.getCount()));state.put("Stack",now.save(new CompoundTag()));next.put(k,state);
        }
        if(!before.equals(next)){records.put(key(be),next);setDirty();}
    }
    public static void handlerChanged(IItemHandler handler){var ref=hosts.get(handler);var be=ref==null?null:ref.get();if(be!=null && be.getLevel() instanceof ServerLevel l)get(l).reconcile(be);}
    public void manual(BlockEntity be,UUID actor,List<ItemStack> before){reconcile(be);var record=records.getCompound(key(be));var inv=inventory(be);
        for(int i=0;i<6;i++){var old=before.get(i);var now=inv.getStackInSlot(i);int added=ItemStack.isSameItemSameTags(old,now)?Math.max(0,now.getCount()-old.getCount()):now.getCount();if(added==0)continue;
            var state=record.getCompound(String.valueOf(i));int credit=state.hasUUID("Actor") && actor.equals(state.getUUID("Actor"))?state.getInt("Credits"):0;state.putUUID("Actor",actor);state.putInt("Credits",Math.min(now.getCount(),credit+added));state.put("Stack",now.save(new CompoundTag()));record.put(String.valueOf(i),state);
        }records.put(key(be),record);setDirty();
    }
    public UUID owner(BlockEntity be){reconcile(be);var record=records.getCompound(key(be));var inv=inventory(be);UUID owner=null;boolean occupied=false;
        for(int i=0;i<6;i++)if(!inv.getStackInSlot(i).isEmpty()){occupied=true;var s=record.getCompound(String.valueOf(i));if(s.getInt("Credits")<1 || !s.hasUUID("Actor"))return null;UUID actor=s.getUUID("Actor");if(owner!=null && !owner.equals(actor))return null;owner=actor;}
        return occupied?owner:null;
    }
    public void remove(BlockEntity be){records.remove(key(be));setDirty();}
    public void learned(ServerLevel level,UUID actor,String product){if(actor==null || !KnowledgeCatalog.dish(level.getServer(),product))return;var p=level.getServer().getPlayerList().getPlayer(actor);
        if(p!=null){harvesttrade.cooking.CulinaryKnowledge.discover(p,product);return;}var ids=pending.getList(actor.toString(),Tag.TAG_STRING);if(ids.stream().noneMatch(t->t.getAsString().equals(product)))ids.add(StringTag.valueOf(product));pending.put(actor.toString(),ids);setDirty();
    }
    public void deliver(ServerPlayer p){var ids=pending.getList(p.getUUID().toString(),Tag.TAG_STRING);for(var id:ids)harvesttrade.cooking.CulinaryKnowledge.discover(p,id.getAsString());pending.remove(p.getUUID().toString());setDirty();}
    public static void clearHosts(){hosts.clear();}
}
