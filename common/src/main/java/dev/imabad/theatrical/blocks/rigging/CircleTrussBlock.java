package dev.imabad.theatrical.blocks.rigging;

import dev.imabad.theatrical.api.Support;
import dev.imabad.theatrical.blockentities.rigging.CircleTrussBlockEntity;
import dev.imabad.theatrical.blocks.Blocks;
import dev.imabad.theatrical.items.CircleTrussItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * One 45° module of a circular MT100 hang.
 *
 * <p>Collision is a full cube so neighbouring segments share faces: an NDI Displays
 * chain hoist can capture the whole ring as one flown structure. Fixtures hang the
 * same way they do on straight {@link TrussBlock}.
 */
public class CircleTrussBlock extends Block implements SimpleWaterloggedBlock, Support, EntityBlock {
    public static final IntegerProperty SEGMENT = IntegerProperty.create("segment", 0, 7);

    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 16, 16);

    public CircleTrussBlock() {
        super(Properties.of()
                .requiresCorrectToolForDrops()
                .strength(3, 3)
                .noOcclusion()
                .isValidSpawn(Blocks::neverAllowSpawn)
                .mapColor(MapColor.METAL)
                .sound(SoundType.METAL));
        this.registerDefaultState(this.getStateDefinition().any()
                .setValue(SEGMENT, 0)
                .setValue(BlockStateProperties.WATERLOGGED, false));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        FluidState fluid = context.getLevel().getFluidState(context.getClickedPos());
        return this.defaultBlockState()
                .setValue(SEGMENT, CircleTrussGeometry.segmentFromMinecraftYaw(context.getRotation()))
                .setValue(BlockStateProperties.WATERLOGGED, fluid.getType() == Fluids.WATER);
    }

    @Override
    public FluidState getFluidState(BlockState state) {
        return state.getValue(BlockStateProperties.WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SEGMENT, BlockStateProperties.WATERLOGGED);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CircleTrussBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (level.getBlockEntity(pos) instanceof CircleTrussBlockEntity be && !be.bound()) {
            int radius = CircleTrussItem.getRadius(stack);
            float yaw = placer != null ? placer.getYRot() : 0.0f;
            double yawRad = Math.toRadians(yaw);
            int ox = (int) Math.round(radius * -Mth.sin((float) yawRad));
            int oz = (int) Math.round(radius * Mth.cos((float) yawRad));
            BlockPos center = pos.offset(ox, 0, oz);
            int count = CircleTrussGeometry.pieceCount(radius);
            int index = Math.floorMod(
                    CircleTrussGeometry.segmentFromOffset(pos.getX() - center.getX(), pos.getZ() - center.getZ())
                            * (count / CircleTrussGeometry.SEGMENTS), count);
            be.bind(center, radius, index, count);
        }
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(BlockStateProperties.WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(SEGMENT, (state.getValue(SEGMENT) + rotation.ordinal() * 2) & 7);
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return switch (mirror) {
            case LEFT_RIGHT -> state.setValue(SEGMENT, (8 - state.getValue(SEGMENT)) & 7);
            case FRONT_BACK -> state.setValue(SEGMENT, (4 - state.getValue(SEGMENT)) & 7);
            case NONE -> state;
        };
    }

    @Override
    public float[] getHookTransforms(LevelReader levelReader, BlockPos pos, Direction facing) {
        return new float[]{0, 0F, 0};
    }

    @Override
    public float getShadeBrightness(BlockState blockState, BlockGetter blockGetter, BlockPos blockPos) {
        return 1.0F;
    }

    @Override
    public boolean propagatesSkylightDown(BlockState blockState, BlockGetter blockGetter, BlockPos blockPos) {
        return true;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        InteractionResult hung = TrussHanging.tryHang(level, pos, player, hand, hit);
        return hung == InteractionResult.PASS ? super.use(state, level, pos, player, hand, hit) : hung;
    }
}
