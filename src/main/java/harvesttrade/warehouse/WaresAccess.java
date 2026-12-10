package harvesttrade.warehouse;
import java.util.UUID;import net.minecraftforge.items.IItemHandlerModifiable;
/** Implemented only by the optional Wares table mixin. */
public interface WaresAccess { IItemHandlerModifiable htInventory(); UUID htNativeOwner(); }
