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
        if (count < amount) return false;
        var before=harvesttrade.trading.PlayerTradeTransaction.snapshot(player);var after=before.stream().map(net.minecraft.world.item.ItemStack::copy).toList();
        int remaining = amount;
        for (int slot = 0; slot < player.getInventory().items.size() && remaining > 0; slot++) {
            var stack = after.get(slot);
            if (!stack.is(item)) continue;
            int take = Math.min(remaining, stack.getCount());
            stack.shrink(take); remaining -= take;
        }
        return remaining==0 && harvesttrade.trading.PlayerTradeTransaction.commit(player,before,after,()->currency.tryCreditMicrocoins(player,payment));
    }
}
