package harvesttrade.mentor;

public final class SupplyMath {
    private SupplyMath() { }
    public static int[] plan(int[] counts, boolean[] compatible, int[] limits, int quantity, int newStackLimit) {
        if (quantity < 1 || quantity > 64 || newStackLimit < 1) return null;
        int[] additions = new int[counts.length];
        int remaining = quantity;
        for (int pass = 0; pass < 2; pass++) {
            for (int slot = 0; slot < counts.length && remaining > 0; slot++) {
                boolean eligible = pass == 0 ? counts[slot] > 0 && compatible[slot] : counts[slot] == 0;
                if (!eligible) continue;
                int room = counts[slot] == 0 ? newStackLimit : Math.max(0, limits[slot] - counts[slot]);
                int take = Math.min(room, remaining);
                additions[slot] = take; remaining -= take;
            }
        }
        return remaining == 0 ? additions : null;
    }
}
