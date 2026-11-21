package harvesttrade.economy.food;

import harvesttrade.currency.CurrencyAdapter;
import harvesttrade.currency.TestWalletCurrency;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.ForgeRegistries;

final class PlayerFoodFixture implements FoodMarket.Account {
    private final ServerPlayer player;
    private final CurrencyAdapter currency = new TestWalletCurrency();
    PlayerFoodFixture(ServerPlayer player) { this.player = player; }

    @Override
    public boolean exchange(FoodMarket.Product product, FoodMarket.Quality quality, int amount, long payment) {
        if (!player.server.isSameThread()) throw new IllegalStateException("Fixture requires server thread");
        Item item = ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(product.id));
        if (item == null || amount <= 0 || amount > FoodMarket.CAPACITY) return false;
        int count = player.getInventory().items.stream().filter(stack -> stack.is(item)).mapToInt(stack -> stack.getCount()).sum();
        if (count < amount || !currency.tryCreditMicrocoins(player, payment)) return false;
        int remaining = amount;
        for (int slot = 0; slot < player.getInventory().items.size() && remaining > 0; slot++) {
            var stack = player.getInventory().getItem(slot);
            if (!stack.is(item)) continue;
            int take = Math.min(remaining, stack.getCount());
            player.getInventory().removeItem(slot, take); remaining -= take;
        }
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        return true;
    }
}
