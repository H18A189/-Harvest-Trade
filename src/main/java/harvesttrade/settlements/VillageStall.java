package harvesttrade.settlements;

import harvesttrade.block.ScalesRegistry;
import harvesttrade.block.TradingScalesBlock;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.slf4j.Logger;

final class VillageStall {
    private static final int WIDTH = 7;
    private static final int DEPTH = 6;
    private static final int ROOF_HEIGHT = 3;
    private static final int MAX_GRADE = 7;
    private static final int MAX_WATER_DEPTH = 4;
    private static final int VILLAGE_MARGIN = 16;
    private static final int CANDIDATES_PER_SCAN = 256;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private VillageStall() {
    }

    static final class Search {
        private final StructureStart village;
        private final ResourceLocation id;
        private final Map<Rejection, Integer> rejected = new EnumMap<>(Rejection.class);
        private Iterator<Plot> candidates;
        private long retryAt;
        private long lastVisit;
        private long nextDiagnostic;

        Search(StructureStart village, ResourceLocation id) {
            this.village = village;
            this.id = id;
        }

        boolean expired(long time) {
            return time - lastVisit > 1200;
        }

        @Nullable
        BlockPos advance(ServerLevel level) {
            lastVisit = level.getGameTime();
            if (lastVisit < retryAt) return null;
            if (candidates == null) {
                candidates = candidates(village);
                rejected.clear();
            }
            Map<Long, Surface> surfaces = new HashMap<>();
            for (int i = 0; i < CANDIDATES_PER_SCAN && candidates.hasNext(); i++) {
                Plot plot = findPlot(level, village.getPieces(), candidates.next(), surfaces, rejected);
                if (plot == null) continue;
                if (apply(level, plan(plot, Palette.forVillage(id), surfaces))) {
                    return plot.position(2, 0, 2);
                }
                rejected.merge(Rejection.BLOCK_UPDATE, 1, Integer::sum);
            }
            boolean exhausted = !candidates.hasNext();
            if (lastVisit >= nextDiagnostic) {
                LOGGER.info("Village stall search for {} at {}: {}. Rejected plot orientations: {}",
                        id, village.getChunkPos(), exhausted ? "retry in 30 seconds" : "continuing next scan", rejected);
                nextDiagnostic = lastVisit + 1200;
            }
            if (exhausted) {
                candidates = null;
                retryAt = lastVisit + 600;
            }
            return null;
        }
    }

    private enum Rejection {
        UNLOADED_OR_BORDER, UNSUITABLE_SURFACE, DEEP_WATER, GRADE_OR_HEIGHT, VILLAGE_PIECE,
        NO_DRY_ENTRANCE, OBSTRUCTION, BLOCK_UPDATE
    }

    private static Iterator<Plot> candidates(StructureStart village) {
        BlockPos center = village.getPieces().get(0).getBoundingBox().getCenter();
        List<BoundingBox> pieces = village.getPieces().stream().map(StructurePiece::getBoundingBox)
                .sorted(Comparator.comparingDouble(box -> horizontalDistance(center, box.getCenter()))).toList();
        Set<Plot> edges = new LinkedHashSet<>();
        for (int gap : new int[]{2, 5, 10, VILLAGE_MARGIN}) {
            for (BoundingBox box : pieces) {
                BlockPos mid = box.getCenter();
                edges.add(new Plot(new BlockPos(mid.getX(), 0, box.minZ() - gap), Direction.SOUTH));
                edges.add(new Plot(new BlockPos(mid.getX(), 0, box.maxZ() + gap), Direction.NORTH));
                edges.add(new Plot(new BlockPos(box.minX() - gap, 0, mid.getZ()), Direction.EAST));
                edges.add(new Plot(new BlockPos(box.maxX() + gap, 0, mid.getZ()), Direction.WEST));
            }
        }
        BoundingBox bounds = village.getBoundingBox();
        int radius = VILLAGE_MARGIN + Math.max(Math.max(center.getX() - bounds.minX(), bounds.maxX() - center.getX()),
                Math.max(center.getZ() - bounds.minZ(), bounds.maxZ() - center.getZ()));
        Stream<Plot> remainder = StreamSupport.stream(BlockPos.spiralAround(center, radius, Direction.EAST,
                        Direction.SOUTH).spliterator(), false)
                .filter(pos -> pieces.stream().anyMatch(box -> box.intersects(pos.getX() - VILLAGE_MARGIN,
                        pos.getZ() - VILLAGE_MARGIN, pos.getX() + VILLAGE_MARGIN, pos.getZ() + VILLAGE_MARGIN)))
                .flatMap(pos -> {
                    Direction facing = facingCenter(pos.getX() - center.getX(), pos.getZ() - center.getZ());
                    BlockPos origin = pos.atY(0).immutable();
                    return Stream.of(facing, facing.getClockWise(), facing.getCounterClockWise(), facing.getOpposite())
                            .map(front -> new Plot(origin, front));
                }).filter(plot -> !edges.contains(plot));
        return Stream.concat(edges.stream(), remainder).iterator();
    }

    private static double horizontalDistance(BlockPos first, BlockPos second) {
        return Math.hypot(first.getX() - second.getX(), first.getZ() - second.getZ());
    }

    private static Direction facingCenter(int dx, int dz) {
        if (Math.abs(dx) > Math.abs(dz)) {
            return dx > 0 ? Direction.WEST : Direction.EAST;
        }
        return dz > 0 ? Direction.NORTH : Direction.SOUTH;
    }

    @Nullable
    private static Plot findPlot(ServerLevel level, List<StructurePiece> pieces, Plot corners,
                                 Map<Long, Surface> surfaces, Map<Rejection, Integer> rejected) {
        BlockPos a = corners.position(0, 0, 0);
        BlockPos b = corners.position(WIDTH - 1, 0, DEPTH - 1);
        for (StructurePiece piece : pieces) {
            if (piece.getBoundingBox().intersects(Math.min(a.getX(), b.getX()), Math.min(a.getZ(), b.getZ()),
                    Math.max(a.getX(), b.getX()), Math.max(a.getZ(), b.getZ()))) {
                return reject(rejected, Rejection.VILLAGE_PIECE);
            }
        }
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int u = 0; u < WIDTH; u++) {
            for (int v = 0; v < DEPTH; v++) {
                BlockPos column = corners.position(u, 0, v);
                Surface ground = surface(level, column, surfaces);
                if (ground == null) return reject(rejected, Rejection.UNLOADED_OR_BORDER);
                if (!isNaturalGround(ground.blockAt(column, ground.height()))) {
                    return reject(rejected, ground.wet() ? Rejection.DEEP_WATER : Rejection.UNSUITABLE_SURFACE);
                }
                low = Math.min(low, ground.height());
                high = Math.max(high, ground.surfaceHeight());
                if (high - low > MAX_GRADE) {
                    return reject(rejected, Rejection.GRADE_OR_HEIGHT);
                }
            }
        }

        int feet = high + 1;
        if (level.isOutsideBuildHeight(feet + ROOF_HEIGHT)) {
            return reject(rejected, Rejection.GRADE_OR_HEIGHT);
        }
        Plot plot = new Plot(corners.origin().atY(feet), corners.front());
        if (!hasEntrance(level, plot, surfaces)) {
            return reject(rejected, Rejection.NO_DRY_ENTRANCE);
        }
        for (int u = 0; u < WIDTH; u++) {
            for (int v = 0; v < DEPTH; v++) {
                BlockPos column = plot.position(u, 0, v);
                Surface ground = surface(level, column, surfaces);
                for (int y = ground.height() + 1; y <= feet + ROOF_HEIGHT; y++) {
                    BlockState state = ground.blockAt(column, y);
                    if (!isGroundCover(state) && !isGeneratedLeaves(state)
                            && !(state.is(Blocks.WATER) && y <= ground.surfaceHeight())) {
                        return reject(rejected, Rejection.OBSTRUCTION);
                    }
                }
            }
        }
        return plot;
    }

    private static Plot reject(Map<Rejection, Integer> rejected, Rejection reason) {
        rejected.merge(reason, 1, Integer::sum);
        return null;
    }

    private static boolean hasEntrance(ServerLevel level, Plot plot, Map<Long, Surface> surfaces) {
        int previous = plot.origin().getY() - 1;
        for (int depth = -1; depth >= -2; depth--) {
            BlockPos column = plot.position(2, 0, depth);
            Surface ground = surface(level, column, surfaces);
            if (ground == null || ground.wet() || Math.abs(previous - ground.height()) > 1) {
                return false;
            }
            BlockState floor = ground.blockAt(column, ground.height());
            if ((!isNaturalGround(floor) && !floor.is(Blocks.DIRT_PATH))
                    || !isGroundCover(ground.blockAt(column, ground.height() + 1))
                    || !isGroundCover(ground.blockAt(column, ground.height() + 2))) {
                return false;
            }
            previous = ground.height();
        }
        return true;
    }

    @Nullable
    private static Surface surface(ServerLevel level, BlockPos column, Map<Long, Surface> surfaces) {
        long key = ChunkPos.asLong(column.getX(), column.getZ());
        return surfaces.computeIfAbsent(key, unused -> {
            if (!level.getWorldBorder().isWithinBounds(column)) {
                return null;
            }
            ChunkPos chunkPos = new ChunkPos(column);
            LevelChunk chunk = level.getChunkSource().getChunkNow(chunkPos.x, chunkPos.z);
            if (chunk == null) return null;
            int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
            while (top > level.getMinBuildHeight() && isGroundCover(chunk.getBlockState(column.atY(top)))) top--;
            int bed = top;
            while (top - bed < MAX_WATER_DEPTH && bed > level.getMinBuildHeight()
                    && chunk.getBlockState(column.atY(bed)).is(Blocks.WATER)) bed--;
            return new Surface(chunk, bed, top);
        });
    }

    private static boolean isNaturalGround(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT)
                || state.is(Blocks.ROOTED_DIRT) || state.is(Blocks.PODZOL) || state.is(Blocks.MYCELIUM)
                || state.is(Blocks.SAND) || state.is(Blocks.RED_SAND) || state.is(Blocks.GRAVEL)
                || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.CLAY) || state.is(Blocks.STONE)
                || state.is(Blocks.ANDESITE) || state.is(Blocks.DIORITE) || state.is(Blocks.GRANITE);
    }

    private static boolean isGroundCover(BlockState state) {
        return state.isAir() || state.is(Blocks.GRASS) || state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN)
                || state.is(Blocks.LARGE_FERN) || state.is(Blocks.DEAD_BUSH) || state.is(Blocks.SNOW)
                || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(BlockTags.FLOWERS);
    }

    private static boolean isGeneratedLeaves(BlockState state) {
        // World-grown foliage can overhang an open plot even when the trees supporting it lie outside the footprint.
        return state.is(BlockTags.LEAVES) && state.hasProperty(LeavesBlock.PERSISTENT)
                && !state.getValue(LeavesBlock.PERSISTENT);
    }

    private static Map<BlockPos, BlockState> plan(Plot plot, Palette palette, Map<Long, Surface> surfaces) {
        Map<BlockPos, BlockState> changes = new LinkedHashMap<>();
        int floor = plot.origin().getY() - 1;
        for (int u = 0; u < WIDTH; u++) {
            for (int v = 0; v < DEPTH; v++) {
                BlockPos column = plot.position(u, 0, v);
                Surface ground = surfaces.get(ChunkPos.asLong(column.getX(), column.getZ()));
                for (int y = ground.height() + 1; y < floor; y++) {
                    changes.put(column.atY(y), palette.foundation().defaultBlockState());
                }
                changes.put(column.atY(floor), palette.floor().defaultBlockState());
                for (int y = floor + 1; y <= floor + 1 + ROOF_HEIGHT; y++) {
                    if (!ground.blockAt(column, y).isAir()) {
                        changes.put(column.atY(y), Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }

        for (int u = 0; u < WIDTH; u++) {
            Block stripes = (u & 1) == 0 ? Blocks.RED_WOOL : Blocks.WHITE_WOOL;
            for (int v = 0; v < DEPTH; v++) {
                changes.put(plot.position(u, ROOF_HEIGHT, v), (v < 2 ? stripes : palette.roof()).defaultBlockState());
            }
            for (int y = 0; y < ROOF_HEIGHT; y++) {
                changes.put(plot.position(u, y, DEPTH - 1), palette.wall().defaultBlockState());
            }
        }
        for (int u : new int[]{0, WIDTH - 1}) {
            for (int y = 0; y < ROOF_HEIGHT; y++) {
                for (int v : new int[]{0, 3, DEPTH - 1}) {
                    changes.put(plot.position(u, y, v), palette.post().defaultBlockState());
                }
                changes.put(plot.position(u, y, 4), palette.wall().defaultBlockState());
            }
        }

        changes.put(plot.position(1, 0, 2), palette.counter().defaultBlockState());
        changes.put(plot.position(3, 0, 2), palette.counter().defaultBlockState());
        changes.put(plot.position(2, 0, 2), ScalesRegistry.TRADING_SCALES.get().defaultBlockState()
                .setValue(TradingScalesBlock.FACING, plot.front()).setValue(TradingScalesBlock.MARKET, true));
        BlockState crate = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, plot.front());
        changes.put(plot.position(1, 0, 4), crate);
        changes.put(plot.position(3, 0, 4), crate);
        BlockState bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, plot.front().getOpposite());
        changes.put(plot.position(5, 0, 3), bed.setValue(BedBlock.PART, BedPart.FOOT));
        changes.put(plot.position(5, 0, 4), bed.setValue(BedBlock.PART, BedPart.HEAD));
        changes.put(plot.position(1, 2, 1), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        return changes;
    }

    private static boolean apply(ServerLevel level, Map<BlockPos, BlockState> changes) {
        List<Map.Entry<BlockPos, BlockState>> replaced = new ArrayList<>(changes.size());
        for (var change : changes.entrySet()) {
            BlockPos position = change.getKey();
            BlockState before = level.getBlockState(position);
            if (before == change.getValue()) {
                continue;
            }
            if (!level.setBlock(position, change.getValue(), PLACE_FLAGS)) {
                for (int i = replaced.size() - 1; i >= 0; i--) {
                    var restore = replaced.get(i);
                    level.setBlock(restore.getKey(), restore.getValue(), PLACE_FLAGS);
                }
                return false;
            }
            replaced.add(Map.entry(position, before));
        }
        return true;
    }

    private record Plot(BlockPos origin, Direction front) {
        BlockPos position(int across, int height, int depth) {
            return origin.relative(front.getClockWise(), across - WIDTH / 2)
                    .relative(front.getOpposite(), depth).above(height);
        }
    }

    private record Surface(LevelChunk chunk, int height, int surfaceHeight) {
        boolean wet() {
            return surfaceHeight > height;
        }

        BlockState blockAt(BlockPos column, int y) {
            return chunk.getBlockState(column.atY(y));
        }
    }

    private record Palette(Block foundation, Block floor, Block post, Block wall, Block roof, Block counter) {
        static Palette forVillage(ResourceLocation id) {
            return switch (id.getPath()) {
                case "village_desert" -> new Palette(Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE,
                        Blocks.CUT_SANDSTONE, Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.SMOOTH_SANDSTONE_SLAB);
                case "village_savanna" -> new Palette(Blocks.TERRACOTTA, Blocks.ACACIA_PLANKS,
                        Blocks.STRIPPED_ACACIA_LOG, Blocks.ORANGE_TERRACOTTA, Blocks.ACACIA_PLANKS, Blocks.ACACIA_SLAB);
                case "village_taiga" -> new Palette(Blocks.COBBLESTONE, Blocks.SPRUCE_PLANKS,
                        Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_SLAB);
                case "village_snowy" -> new Palette(Blocks.COBBLESTONE, Blocks.SPRUCE_PLANKS,
                        Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_PLANKS, Blocks.SNOW_BLOCK, Blocks.SPRUCE_SLAB);
                default -> new Palette(Blocks.COBBLESTONE, Blocks.OAK_PLANKS, Blocks.STRIPPED_OAK_LOG,
                        Blocks.OAK_PLANKS, Blocks.OAK_PLANKS, Blocks.OAK_SLAB);
            };
        }
    }
}
