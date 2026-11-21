package harvesttrade.currency;

import net.minecraft.server.level.ServerPlayer;

public interface CurrencyAdapter {
    long balance(ServerPlayer player);

    default boolean tryDebitMicrocoins(ServerPlayer player, long amount) { return false; }

    /**
     * Credits the full positive amount on the server thread. A rejected credit leaves the balance unchanged.
     * Implementations must leave the player's inventory untouched.
     */
    boolean tryCredit(ServerPlayer player, long amount);

    default boolean tryCreditMicrocoins(ServerPlayer player, long amount) {
        return amount > 0 && amount % MicroMoney.SCALE == 0 && tryCredit(player, amount / MicroMoney.SCALE);
    }
}
