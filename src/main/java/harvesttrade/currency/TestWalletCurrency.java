package harvesttrade.currency;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class TestWalletCurrency implements CurrencyAdapter {
    private static final String BALANCE_TAG = "harvesttrade_test_wallet";

    @Override
    public boolean tryDebitMicrocoins(ServerPlayer player, long amount) {
        if (!player.server.isSameThread()) throw new IllegalStateException("Currency requires server thread");
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        long[] next = harvesttrade.mentor.MentorRules.debit(persisted.getLong(BALANCE_TAG),
                persisted.getInt("harvesttrade_wallet_remainder"), amount);
        if (next == null) return false;
        persisted.putLong(BALANCE_TAG, next[0]);
        persisted.putInt("harvesttrade_wallet_remainder", (int) next[1]);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        return true;
    }

    @Override
    public long balance(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getLong(BALANCE_TAG);
    }

    @Override
    public boolean tryCreditMicrocoins(ServerPlayer player, long amount) {
        if (!player.server.isSameThread()) throw new IllegalStateException("Currency requires server thread");
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        try {
            MicroMoney.Balance next = MicroMoney.credit(persisted.getLong(BALANCE_TAG),
                    persisted.getInt("harvesttrade_wallet_remainder"), amount);
            persisted.putLong(BALANCE_TAG, next.coins());
            persisted.putInt("harvesttrade_wallet_remainder", next.remainder());
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
            return true;
        } catch (IllegalArgumentException | ArithmeticException invalid) {
            return false;
        }
    }

    @Override
    public boolean tryCredit(ServerPlayer player, long amount) {
        CompoundTag forgeData = player.getPersistentData();
        CompoundTag persisted = forgeData.getCompound(Player.PERSISTED_NBT_TAG);
        long currentBalance = persisted.getLong(BALANCE_TAG);
        if (amount <= 0 || currentBalance < 0 || currentBalance > Long.MAX_VALUE - amount) {
            return false;
        }

        persisted.putLong(BALANCE_TAG, currentBalance + amount);
        // Forge saves this tag alongside the inventory and carries it across respawn.
        forgeData.put(Player.PERSISTED_NBT_TAG, persisted);
        return true;
    }
}
