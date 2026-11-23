package harvesttrade.economy.food;

import harvesttrade.cooking.FoodProvenance;
import harvesttrade.currency.TestWalletCurrency;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;

/** Server-only inventory adapter for the P1 market; no public trade UI or packet is enabled. */
final class VerifiedFoodAccount implements FoodMarket.Account {
    private final ServerPlayer player;
    VerifiedFoodAccount(ServerPlayer player){this.player=player;}
    @Override public boolean exchange(FoodMarket.Product product,FoodMarket.Quality quality,int amount,long payment){
        if(!player.server.isSameThread())throw new IllegalStateException("Food transactions require server thread");
        if(!player.isAlive() || player.isSpectator() || amount<=0 || amount>FoodMarket.CAPACITY)return false;
        var proof=FoodProvenance.get(player.serverLevel());var inventory=player.getInventory();int remaining=amount;
        Map<Integer,Integer> plan=new LinkedHashMap<>();
        for(int slot=0;slot<inventory.items.size() && remaining>0;slot++){
            var stack=inventory.getItem(slot);
            if(FoodProvenance.product(stack).orElse(null)!=product || proof.tradeQuality(stack).orElse(null)!=quality)continue;
            int take=Math.min(remaining,stack.getCount());plan.put(slot,take);remaining-=take;
        }
        if(remaining>0)return false;
        var before=harvesttrade.trading.PlayerTradeTransaction.snapshot(player);var after=before.stream().map(net.minecraft.world.item.ItemStack::copy).toList();
        plan.forEach((slot,count)->after.get(slot).shrink(count));
        return harvesttrade.trading.PlayerTradeTransaction.commit(player,before,after,()->new TestWalletCurrency().tryCreditMicrocoins(player,payment));
    }
}
