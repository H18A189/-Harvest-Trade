package harvesttrade.warehouse;
import java.util.*;import net.minecraft.core.BlockPos;import net.minecraft.nbt.*;import net.minecraft.server.level.ServerLevel;import net.minecraft.world.level.saveddata.SavedData;
/** Financial authority lives in server SavedData, never a copyable agreement item. */
public final class WarehouseData extends SavedData {
 public record Entry(UUID owner,UUID village,BlockPos desk,UUID instance,UUID agreement,String hash){}
 private final Map<BlockPos,Entry> entries=new HashMap<>();
 public static WarehouseData get(ServerLevel l){if(!l.getServer().isSameThread())throw new IllegalStateException("Warehouse requires server thread");return l.getDataStorage().computeIfAbsent(WarehouseData::load,WarehouseData::new,"harvesttrade_warehouses");}
 public Entry at(BlockPos p){return entries.get(p);}public void put(BlockPos p,Entry e){entries.put(p.immutable(),e);setDirty();}
 static WarehouseData load(CompoundTag t){var d=new WarehouseData();if(t.isEmpty())return d;if(t.getInt("Schema")!=1)throw new IllegalStateException("Unsupported warehouse data; restore backup");for(var value:t.getList("Entries",Tag.TAG_COMPOUND)){var e=(CompoundTag)value;d.entries.put(BlockPos.of(e.getLong("Position")),new Entry(e.getUUID("Owner"),e.getUUID("Village"),BlockPos.of(e.getLong("Desk")),e.getUUID("Instance"),e.getUUID("Agreement"),e.getString("Hash")));}return d;}
 public CompoundTag save(CompoundTag t){t.putInt("Schema",1);var all=new ListTag();entries.forEach((p,e)->{var v=new CompoundTag();v.putLong("Position",p.asLong());v.putUUID("Owner",e.owner);v.putUUID("Village",e.village);v.putLong("Desk",e.desk.asLong());v.putUUID("Instance",e.instance);v.putUUID("Agreement",e.agreement);v.putString("Hash",e.hash);all.add(v);});t.put("Entries",all);return t;}
}
