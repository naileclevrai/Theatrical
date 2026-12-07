package dev.imabad.theatrical.items;

import dev.imabad.theatrical.blockentities.rigging.CircleTrussBlockEntity;
import dev.imabad.theatrical.blocks.rigging.CircleTrussBlock;
import dev.imabad.theatrical.blocks.rigging.CircleTrussGeometry;import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * One circle-truss module, or a whole ring when sneak-placed.
 *
 * <p>Sneak + use in the air cycles the radius. Sneak + place on a block stamps a
 * 4-connected ring centred on that cell so a hoist can pick the hang up as one piece.
 */
public class CircleTrussItem extends BlockItem {

    public static final String RADIUS_TAG = "Radius";

    public CircleTrussItem(Block block, Properties properties) {
        super(block, properties);
    }

    public static int getRadius(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(RADIUS_TAG)) {
            return CircleTrussGeometry.DEFAULT_RADIUS;
        }
        return CircleTrussGeometry.clampRadius(tag.getInt(RADIUS_TAG));
    }

    public static void setRadius(ItemStack stack, int radius) {
        stack.getOrCreateTag().putInt(RADIUS_TAG, CircleTrussGeometry.clampRadius(radius));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand usedHand) {
        ItemStack stack = player.getItemInHand(usedHand);
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                int next = CircleTrussGeometry.nextRadius(getRadius(stack));
                setRadius(stack, next);
                player.displayClientMessage(Component.translatable("item.theatrical.truss_circle.radius", next), true);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return super.use(level, player, usedHand);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        Player player = context.getPlayer();
        if (player != null && player.isShiftKeyDown()) {
            return placeRing(context);
        }
        return super.place(context);
    }

    private InteractionResult placeRing(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos center = context.getClickedPos();
        if (!context.replacingClickedOnBlock()) {
            center = center.relative(context.getClickedFace());
        }
        List<CircleTrussGeometry.Cell> cells = CircleTrussGeometry.ring(center, getRadius(context.getItemInHand()));
        if (cells.isEmpty()) {
            return InteractionResult.FAIL;
        }
        for (CircleTrussGeometry.Cell cell : cells) {
            BlockState existing = level.getBlockState(cell.pos());
            if (!existing.canBeReplaced()) {
                if (!level.isClientSide && context.getPlayer() != null) {
                    context.getPlayer().displayClientMessage(
                            Component.translatable("item.theatrical.truss_circle.blocked"), true);
                }
                return InteractionResult.FAIL;
            }
        }
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        if (player != null && !player.isCreative() && stack.getCount() < cells.size()) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable(
                        "item.theatrical.truss_circle.need_pieces", cells.size(), stack.getCount()), true);
            }
            return InteractionResult.FAIL;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        BlockState waterlogged = this.getBlock().defaultBlockState()
                .setValue(BlockStateProperties.WATERLOGGED, false);
        for (CircleTrussGeometry.Cell cell : cells) {
            boolean water = level.getFluidState(cell.pos()).getType() == Fluids.WATER;
            BlockState placed = waterlogged
                    .setValue(CircleTrussBlock.SEGMENT, cell.segment())
                    .setValue(BlockStateProperties.WATERLOGGED, water);
            level.setBlock(cell.pos(), placed, Block.UPDATE_ALL);
            if (level.getBlockEntity(cell.pos()) instanceof CircleTrussBlockEntity be) {
                be.bind(center, getRadius(stack), cell.index(), cell.count());
            }
        }        SoundType sound = this.getBlock().defaultBlockState().getSoundType();
        level.playSound(null, center, sound.getPlaceSound(), SoundSource.BLOCKS,
                (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
        if (player == null || !player.isCreative()) {
            stack.shrink(cells.size());
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        int radius = getRadius(stack);
        tooltip.add(Component.translatable("item.theatrical.truss_circle.radius", radius)
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.theatrical.truss_circle.pieces",
                CircleTrussGeometry.pieceCount(radius)).withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("item.theatrical.truss_circle.hint.place").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("item.theatrical.truss_circle.hint.ring").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("item.theatrical.truss_circle.hint.radius").withStyle(ChatFormatting.DARK_GRAY));
    }
}
