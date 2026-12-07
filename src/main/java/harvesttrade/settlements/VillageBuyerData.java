package harvesttrade.settlements;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class VillageBuyerData extends SavedData {
    private static final String FILE_NAME = "harvesttrade_village_buyers";
    private final Map<UUID, MarketSite> marketSites = new HashMap<>();
    private final Map<BlockPos, UUID> villagesByPosition = new HashMap<>();
    private final Map<ChunkPos, Set<BlockPos>> sitesByChunk = new HashMap<>();
    private final Set<BlockPos> legacyScales = new HashSet<>();

    static VillageBuyerData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(VillageBuyerData::load, VillageBuyerData::new, FILE_NAME);
    }

    private static VillageBuyerData load(CompoundTag tag) {
        VillageBuyerData data = new VillageBuyerData();
        ListTag entries = tag.getList("MarketSites", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag entry = entries.getCompound(i);
            if (entry.hasUUID("Village") && entry.contains("Position", Tag.TAG_LONG)) {
                BlockPos position = BlockPos.of(entry.getLong("Position"));
                data.marketSites.put(entry.getUUID("Village"), new MarketSite(position, entry.getBoolean("ResidentReady")));
                data.villagesByPosition.put(position, entry.getUUID("Village"));
                data.indexSite(position);
                if (!entry.getBoolean("OfficialScalesUpgraded")) {
                    data.legacyScales.add(position);
                }
            }
        }
        return data;
    }

    @Nullable
    MarketSite marketSite(UUID village) {
        return marketSites.get(village);
    }

    boolean hasMarketSite(BlockPos position) {
        return sitesInChunk(new ChunkPos(position)).contains(position);
    }

    @Nullable
    BlockPos nearestSite(BlockPos position,int radius) {
        return marketSites.values().stream().map(MarketSite::position)
                .filter(p->p.distSqr(position)<=(double)radius*radius)
                .min(java.util.Comparator.<BlockPos>comparingDouble(p->p.distSqr(position)).thenComparingLong(BlockPos::asLong)).orElse(null);
    }

    @Nullable
    UUID villageAt(BlockPos position) {
        return villagesByPosition.get(position);
    }

    Set<BlockPos> sitesInChunk(ChunkPos chunk) {
        return sitesByChunk.getOrDefault(chunk, Set.of());
    }

    boolean needsScalesUpgrade(BlockPos position) {
        return legacyScales.contains(position);
    }

    void completeScalesUpgrade(BlockPos position) {
        if (legacyScales.remove(position)) {
            setDirty();
        }
    }

    private void indexSite(BlockPos position) {
        sitesByChunk.computeIfAbsent(new ChunkPos(position), ignored -> new HashSet<>()).add(position);
    }

    MarketSite rememberMarket(UUID village, BlockPos position) {
        MarketSite site = new MarketSite(position.immutable(), false);
        marketSites.put(village, site);
        villagesByPosition.put(site.position(), village);
        indexSite(site.position());
        setDirty();
        return site;
    }

    void completeResidentSetup(UUID village, MarketSite site) {
        marketSites.put(village, new MarketSite(site.position(), true));
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag entries = new ListTag();
        marketSites.forEach((village, site) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Village", village);
            entry.putLong("Position", site.position().asLong());
            entry.putBoolean("ResidentReady", site.residentReady());
            entry.putBoolean("OfficialScalesUpgraded", !needsScalesUpgrade(site.position()));
            entries.add(entry);
        });
        tag.put("MarketSites", entries);
        return tag;
    }

    record MarketSite(BlockPos position, boolean residentReady) {
    }
}
