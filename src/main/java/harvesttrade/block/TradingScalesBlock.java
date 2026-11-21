package harvesttrade.block;

import harvesttrade.settlements.VillageBuyerSpawner;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class TradingScalesBlock extends HorizontalDirectionalBlock {
    public static final BooleanProperty MARKET = BooleanProperty.create("market");
    private static final Map<Direction, VoxelShape> SHAPES = buildShapes();

    public TradingScalesBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(MARKET, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MARKET);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        boolean market = context.getLevel() instanceof ServerLevel level
                && VillageBuyerSpawner.isRegisteredMarketPosition(level, context.getClickedPos());
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(MARKET, market);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos position, BlockState previous, boolean moving) {
        super.onPlace(state, level, position, previous, moving);
        if (!previous.is(this) && level instanceof ServerLevel) {
            level.scheduleTick(position, this, 1);
        }
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos position, RandomSource random) {
        boolean market = VillageBuyerSpawner.isRegisteredMarketPosition(level, position);
        if (state.getValue(MARKET) != market) {
            level.setBlockAndUpdate(position, state.setValue(MARKET, market));
        }
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    private static Map<Direction, VoxelShape> buildShapes() {
        VoxelShape north = Shapes.or(
                box(0.65, 6, 1, 15.35, 7.65, 15),
                box(1, 0, 2, 3, 6, 4), box(13, 0, 2, 15, 6, 4),
                box(1, 0, 12, 3, 6, 14), box(13, 0, 12, 15, 6, 14),
                box(3, 0, 2, 10.3, 4.55, 8.6), box(10.65, 0, 2, 13.15, 3.6, 5.8),
                box(6, 7.65, 4.6, 10, 8.4, 7), box(7.4, 8.4, 5, 8.6, 15.9, 6.7),
                box(2.1, 14, 5, 13.9, 15.25, 6.6),
                box(2.1, 10.25, 3.7, 5.5, 11, 7.5), box(10.5, 10.25, 3.7, 13.9, 11, 7.5));
        VoxelShape east = turn(north);
        VoxelShape south = turn(east);
        return Map.of(Direction.NORTH, north, Direction.EAST, east, Direction.SOUTH, south, Direction.WEST, turn(south));
    }

    private static VoxelShape turn(VoxelShape shape) {
        VoxelShape[] result = {Shapes.empty()};
        shape.forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) -> result[0] = Shapes.joinUnoptimized(
                result[0], Shapes.box(1 - maxZ, minY, minX, 1 - minZ, maxY, maxX), BooleanOp.OR));
        return result[0].optimize();
    }
}
