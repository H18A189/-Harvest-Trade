package harvesttrade.trading;

import harvesttrade.mentor.SupplyMath;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** One server-thread exchange of a complete main-inventory plan and wallet payment. */
public final class PlayerTradeTransaction {
    private static final String COINS="harvesttrade_test_wallet", FRACTION="harvesttrade_wallet_remainder";
    public static List<ItemStack> snapshot(ServerPlayer player){return player.getInventory().items.stream().map(ItemStack::copy).toList();}
    public static List<ItemStack> insert(ServerPlayer player,List<ItemStack> before,ItemStack product,int quantity){
        if(before.size()!=36 || product.isEmpty())return null;
        int[] counts=new int[36],limits=new int[36];boolean[] compatible=new boolean[36];
        int newLimit=Math.min(product.getMaxStackSize(),player.getInventory().getMaxStackSize());
        for(int slot=0;slot<36;slot++){
            var stack=before.get(slot);counts[slot]=stack.getCount();
            limits[slot]=Math.min(newLimit,stack.getMaxStackSize());compatible[slot]=ItemStack.isSameItemSameTags(stack,product);
        }
        int[] plan=SupplyMath.plan(counts,compatible,limits,quantity,newLimit);if(plan==null)return null;
        var after=new ArrayList<ItemStack>();
        for(int slot=0;slot<36;slot++){
            var stack=before.get(slot).copy();
            if(plan[slot]>0){if(stack.isEmpty())stack=product.copyWithCount(plan[slot]);else stack.grow(plan[slot]);}
            after.add(stack);
        }
        return after;
    }
    public static boolean commit(ServerPlayer player,List<ItemStack> before,List<ItemStack> after,BooleanSupplier payment){
        if(!player.server.isSameThread())throw new IllegalStateException("Trade requires the server thread");
        if(before==null || after==null || before.size()!=36 || after.size()!=36 || !player.isAlive() || player.isSpectator() || player.hasDisconnected())return false;
        var inventory=player.getInventory();
        for(int slot=0;slot<36;slot++)if(!ItemStack.matches(inventory.getItem(slot),before.get(slot)))return false;
        var persisted=player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        var coins=persisted.get(COINS);var fraction=persisted.get(FRACTION);
        coins=coins==null?null:coins.copy();fraction=fraction==null?null:fraction.copy();
        boolean success=false;
        try {
            if(payment.getAsBoolean()){
                // Every destination is prepared before the debit. Never use drop-capable give helpers.
                for(int slot=0;slot<36;slot++)inventory.setItem(slot,after.get(slot).copy());
                success=true;
            }
        }catch(RuntimeException failure){com.mojang.logging.LogUtils.getLogger().error("Trade rolled back before completion",failure);}
        if(!success){
            for(int slot=0;slot<36;slot++)inventory.setItem(slot,before.get(slot).copy());
            persisted=player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
            if(coins==null)persisted.remove(COINS);else persisted.put(COINS,coins);
            if(fraction==null)persisted.remove(FRACTION);else persisted.put(FRACTION,fraction);
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG,persisted);
        }
        inventory.setChanged();
        // Network notification failure must not undo the committed server outcome.
        try{sync(player);}catch(RuntimeException failure){com.mojang.logging.LogUtils.getLogger().warn("Trade committed; inventory notification failed",failure);}
        return success;
    }
    /** -2 addresses the player inventory directly, even while a slotless merchant menu is open. */
    public static void sync(ServerPlayer player){
        if(player.hasDisconnected())return;
        for(int slot=0;slot<36;slot++)player.connection.send(new ClientboundContainerSetSlotPacket(-2,0,slot,player.getInventory().getItem(slot).copy()));
        player.inventoryMenu.broadcastChanges();
    }
    private PlayerTradeTransaction() { }
}
