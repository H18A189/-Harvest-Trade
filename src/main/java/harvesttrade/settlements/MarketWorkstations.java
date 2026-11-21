package harvesttrade.settlements;

import com.mojang.logging.LogUtils;
import harvesttrade.block.ScalesRegistry;
import harvesttrade.block.TradingScalesBlock;
import harvesttrade.core.HarvestTrade;
import harvesttrade.trading.TradingRegistry;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

@Mod.EventBusSubscriber(modid = HarvestTrade.MOD_ID)
public final class MarketWorkstations {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Set<LevelChunk> PENDING =
            Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    private MarketWorkstations() {
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!event.isNewChunk() && event.getLevel() instanceof ServerLevel && event.getChunk() instanceof LevelChunk chunk) {
            PENDING.add(chunk);
        }
    }

    @SubscribeEvent
    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel && event.getChunk() instanceof LevelChunk chunk) {
            PENDING.remove(chunk);
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level) || PENDING.isEmpty()) {
            return;
        }
        for (LevelChunk chunk : PENDING.toArray(LevelChunk[]::new)) {
            ChunkPos position = chunk.getPos();
            if (chunk.getLevel() == level && level.getChunkSource().getChunkNow(position.x, position.z) == chunk
                    && checkLoadedChunk(level, chunk)) {
                PENDING.remove(chunk);
            }
        }
    }

    private static boolean checkLoadedChunk(ServerLevel level, LevelChunk chunk) {
        VillageBuyerData data = VillageBuyerData.get(level);
        Set<BlockPos> sites = Level.OVERWORLD.equals(level.dimension()) ? data.sitesInChunk(chunk.getPos()) : Set.of();
        for (BlockPos position : sites) {
            BlockState state = chunk.getBlockState(position);
            if (state.isAir() && data.needsScalesUpgrade(position)) {
                state = ScalesRegistry.TRADING_SCALES.get().defaultBlockState()
                        .setValue(TradingScalesBlock.FACING, legacyFacing(level, position));
                LOGGER.info("Restoring missing legacy market scales at {}", position.toShortString());
            }
            if (state.is(ScalesRegistry.TRADING_SCALES.get()) && !state.getValue(TradingScalesBlock.MARKET)
                    && !level.setBlockAndUpdate(position, state.setValue(TradingScalesBlock.MARKET, true))) {
                return false;
            }
            data.completeScalesUpgrade(position);
        }
        if (!sites.isEmpty() || containsScales(chunk)) {
            PoiManager points = level.getPoiManager();
            var stale = points.getInChunk(poi -> poi.is(TradingRegistry.TRADING_SCALES_POI.getKey()),
                            chunk.getPos(), PoiManager.Occupancy.ANY).map(PoiRecord::getPos)
                    .filter(position -> !VillageBuyerSpawner.isMarketSite(level, position)).toList();
            stale.forEach(points::remove);
            if (!stale.isEmpty()) {
                LOGGER.info("Removed {} obsolete crop buyer job site(s) in chunk {}", stale.size(), chunk.getPos());
            }
        }
        return true;
    }

    private static boolean containsScales(LevelChunk chunk) {
        for (LevelChunkSection section : chunk.getSections()) {
            if (!section.hasOnlyAir() && section.maybeHas(state -> state.is(ScalesRegistry.TRADING_SCALES.get()))) {
                return true;
            }
        }
        return false;
    }

    private static Direction legacyFacing(ServerLevel level, BlockPos desk) {
        for (Direction front : Direction.Plane.HORIZONTAL) {
            BlockPos crate = desk.relative(front.getOpposite(), 2).relative(front.getClockWise());
            ChunkPos crateChunk = new ChunkPos(crate);
            LevelChunk loaded = level.getChunkSource().getChunkNow(crateChunk.x, crateChunk.z);
            if (loaded != null) {
                BlockState state = loaded.getBlockState(crate);
                if (state.is(Blocks.CHEST) && state.getValue(ChestBlock.FACING) == front) {
                    return front;
                }
            }
        }
        return Direction.NORTH;
    }

    @SubscribeEvent
    public static void onVillagerLoad(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level)
                || !(event.getEntity() instanceof Villager villager)) {
            return;
        }
        if (villager.getVillagerData().getProfession() == TradingRegistry.CROP_BUYER.get()) {
            villager.getBrain().getMemory(MemoryModuleType.JOB_SITE)
                    .filter(site -> site.dimension().equals(level.dimension())
                            && !VillageBuyerSpawner.isRegisteredMarketPosition(level, site.pos()))
                    .ifPresent(site -> villager.getBrain().eraseMemory(MemoryModuleType.JOB_SITE));
        }
        villager.getBrain().getMemory(MemoryModuleType.POTENTIAL_JOB_SITE)
                .filter(site -> site.dimension().equals(level.dimension()))
                .ifPresent(site -> {
                    BlockPos position = site.pos();
                    ChunkPos chunkPos = new ChunkPos(position);
                    LevelChunk chunk = level.getChunkSource().getChunkNow(chunkPos.x, chunkPos.z);
                    if (chunk != null && chunk.getBlockState(position).is(ScalesRegistry.TRADING_SCALES.get())
                            && !VillageBuyerSpawner.isRegisteredMarketPosition(level, position)) {
                        villager.getBrain().eraseMemory(MemoryModuleType.POTENTIAL_JOB_SITE);
                    }
                });
    }
}
