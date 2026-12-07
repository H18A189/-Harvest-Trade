package harvesttrade.settlements;

import com.mojang.logging.LogUtils;
import harvesttrade.block.ScalesRegistry;
import harvesttrade.block.TradingScalesBlock;
import harvesttrade.core.HarvestTrade;
import harvesttrade.economy.VillageMarketData;
import harvesttrade.trading.Buyer;
import harvesttrade.trading.TradingRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = HarvestTrade.MOD_ID)
public final class VillageBuyerSpawner {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int SCAN_INTERVAL = 40;
    private static final int SCAN_RADIUS_CHUNKS = 4;
    private static final Map<ServerLevel, Map<UUID, VillageStall.Search>> PENDING = new WeakHashMap<>();

    private VillageBuyerSpawner() {
    }

    @SubscribeEvent
    public static void onLegacyBuyerLoad(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && Level.OVERWORLD.equals(level.dimension())
                && event.getEntity() instanceof Buyer buyer && buyer.villageId() != null
                && VillageBuyerData.get(level).marketSite(buyer.villageId()) != null) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
                || !Level.OVERWORLD.equals(level.dimension()) || level.getGameTime() % SCAN_INTERVAL != 0
                || level.players().isEmpty()) {
            return;
        }

        Registry<Structure> structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Set<Long> checked = new HashSet<>();
        Set<Long> checkedStarts = new HashSet<>();
        Map<UUID, VillageStall.Search> pending = PENDING.computeIfAbsent(level, unused -> new HashMap<>());
        pending.values().removeIf(search -> search.expired(level.getGameTime()));
        for (ServerPlayer player : level.players()) {
            ChunkPos playerChunk = player.chunkPosition();
            for (int x = playerChunk.x - SCAN_RADIUS_CHUNKS; x <= playerChunk.x + SCAN_RADIUS_CHUNKS; x++) {
                for (int z = playerChunk.z - SCAN_RADIUS_CHUNKS; z <= playerChunk.z + SCAN_RADIUS_CHUNKS; z++) {
                    if (checked.add(ChunkPos.asLong(x, z))) {
                        checkChunk(level, structures, x, z, checkedStarts, pending);
                    }
                }
            }
        }
    }

    private static void checkChunk(ServerLevel level, Registry<Structure> structures, int x, int z,
                                   Set<Long> checkedStarts, Map<UUID, VillageStall.Search> pending) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
        if (chunk == null) {
            return;
        }
        if (checkedStarts.add(chunk.getPos().toLong())) checkStarts(level, structures, chunk, pending);
        chunk.getAllReferences().forEach((structure, references) -> {
            if (!structures.wrapAsHolder(structure).is(StructureTags.VILLAGE)) return;
            for (long reference : references) {
                if (!checkedStarts.add(reference)) continue;
                LevelChunk startChunk = level.getChunkSource().getChunkNow(ChunkPos.getX(reference), ChunkPos.getZ(reference));
                if (startChunk != null) checkStarts(level, structures, startChunk, pending);
            }
        });
    }

    private static void checkStarts(ServerLevel level, Registry<Structure> structures, LevelChunk chunk,
                                    Map<UUID, VillageStall.Search> pending) {
        for (StructureStart start : chunk.getAllStarts().values()) {
            if (!start.isValid()) {
                continue;
            }
            Structure structure = start.getStructure();
            ResourceLocation structureId = structures.getKey(structure);
            if (structureId != null && ResourceLocation.DEFAULT_NAMESPACE.equals(structureId.getNamespace())
                    && structures.wrapAsHolder(structure).is(StructureTags.VILLAGE)) {
                ensureStall(level, start, structureId, pending);
            }
        }
    }

    public static boolean isRegisteredMarketPosition(ServerLevel level, BlockPos position) {
        return Level.OVERWORLD.equals(level.dimension()) && VillageBuyerData.get(level).hasMarketSite(position);
    }

    public static UUID villageAt(ServerLevel level, BlockPos position) {
        return Level.OVERWORLD.equals(level.dimension()) ? VillageBuyerData.get(level).villageAt(position) : null;
    }

    public static BlockPos deskForVillage(ServerLevel level, UUID village) {
        VillageBuyerData.MarketSite site = VillageBuyerData.get(level).marketSite(village);
        return site == null ? null : site.position();
    }

    public static boolean isMarketSite(ServerLevel level, BlockPos position) {
        if (!isRegisteredMarketPosition(level, position)) {
            return false;
        }
        ChunkPos chunkPos = new ChunkPos(position);
        LevelChunk chunk = level.getChunkSource().getChunkNow(chunkPos.x, chunkPos.z);
        return chunk != null && chunk.getBlockState(position).is(ScalesRegistry.TRADING_SCALES.get())
                && chunk.getBlockState(position).getValue(TradingScalesBlock.MARKET);
    }

    /** Existing official village only; never creates a market for an extra workstation. */
    public static BlockPos marketNear(ServerLevel level,BlockPos position,int radius) {
        if(!Level.OVERWORLD.equals(level.dimension()))return null;
        var site=VillageBuyerData.get(level).nearestSite(position,radius);
        return site!=null&&isMarketSite(level,site)?site:null;
    }

    private static void ensureStall(ServerLevel level, StructureStart start, ResourceLocation structureId,
                                    Map<UUID, VillageStall.Search> pending) {
        ChunkPos startChunk = start.getChunkPos();
        String villageKey = level.dimension().location() + "/" + structureId + "/" + startChunk.x + "/" + startChunk.z;
        UUID villageId = stableId(villageKey);
        VillageBuyerData data = VillageBuyerData.get(level);
        VillageBuyerData.MarketSite site = data.marketSite(villageId);
        if (site == null) {
            VillageStall.Search search = pending.computeIfAbsent(villageId, unused -> new VillageStall.Search(start, structureId));
            BlockPos desk = search.advance(level);
            if (desk == null) {
                return;
            }
            site = data.rememberMarket(villageId, desk);
            pending.remove(villageId);
            LOGGER.info("Village crop stall at {} for {}", desk.toShortString(), structureId);
        }
        VillageMarketData.get(level).market(level, site.position());
        if (!site.residentReady() && initializeResident(level, site.position())) {
            data.completeResidentSetup(villageId, site);
        }
        Entity legacy = level.getEntity(stableId("harvesttrade:buyer/" + villageId));
        if (legacy instanceof Buyer buyer && villageId.equals(buyer.villageId())) {
            buyer.discard();
        }
    }

    private static boolean initializeResident(ServerLevel level, BlockPos desk) {
        if (!isMarketSite(level, desk)) {
            return false;
        }
        PoiManager points = level.getPoiManager();
        if (points.getType(desk).filter(poi -> poi.value() == TradingRegistry.TRADING_SCALES_POI.get()).isEmpty()) {
            return false;
        }
        if (points.getFreeTickets(desk) == 0) {
            return true; // A local villager already reserved the job through its own AI.
        }

        BlockPos position = desk.relative(level.getBlockState(desk).getValue(TradingScalesBlock.FACING));
        if (!level.isPositionEntityTicking(position) || !level.areEntitiesLoaded(ChunkPos.asLong(position))) {
            return false;
        }
        Villager villager = EntityType.VILLAGER.create(level);
        if (villager == null) {
            return false;
        }
        villager.moveTo(position.getX() + 0.5, position.getY(), position.getZ() + 0.5, 0.0F, 0.0F);
        if (!level.noCollision(villager)) {
            return false;
        }
        ForgeEventFactory.onFinalizeSpawn(villager, level, level.getCurrentDifficultyAt(position),
                MobSpawnType.STRUCTURE, null, null);
        if (villager.isSpawnCancelled() || points.take(poi -> poi.value() == TradingRegistry.TRADING_SCALES_POI.get(),
                (poi, candidate) -> desk.equals(candidate), desk, 1).isEmpty()) {
            return false;
        }
        villager.setVillagerData(villager.getVillagerData().setType(VillagerType.byBiome(level.getBiome(position))));
        // Vanilla turns the reserved potential job into a profession and owns its lifecycle after this point.
        villager.getBrain().setMemory(MemoryModuleType.POTENTIAL_JOB_SITE, GlobalPos.of(level.dimension(), desk));
        if (!level.addFreshEntity(villager)) {
            points.release(desk);
            return false;
        }
        LOGGER.info("Village crop stall received its first resident at {}", position.toShortString());
        return true;
    }

    private static UUID stableId(String key) {
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
    }
}
