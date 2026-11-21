package harvesttrade.economy;

import javax.annotation.Nullable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public enum TradeOffer {
    WHEAT(0, Items.WHEAT, 2),
    CARROT(1, Items.CARROT, 3),
    POTATO(2, Items.POTATO, 2);

    private final int id;
    private final Item item;
    private final int basePrice;
    TradeOffer(int id, Item item, int basePrice) {
        this.id = id;
        this.item = item;
        this.basePrice = basePrice;
    }

    public int id() {
        return id;
    }

    public Item item() {
        return item;
    }

    public int basePrice() {
        return basePrice;
    }

    @Nullable
    public static TradeOffer byId(int id) {
        for (TradeOffer offer : values()) {
            if (offer.id == id) {
                return offer;
            }
        }
        return null;
    }
}
