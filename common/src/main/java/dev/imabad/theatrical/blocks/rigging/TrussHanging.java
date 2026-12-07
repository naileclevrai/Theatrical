package dev.imabad.theatrical.blocks.rigging;

import dev.imabad.theatrical.blocks.HangableBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Shared "right-click a fixture onto truss" behaviour for straight and circle pieces.
 */
final class TrussHanging {

    private TrussHanging() {
    }

    static InteractionResult tryHang(Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.getItemInHand(hand).isEmpty()) {
            return InteractionResult.PASS;
        }
        Item item = player.getItemInHand(hand).getItem();
        if (!(item instanceof BlockItem blockItem) || !(blockItem.getBlock() instanceof HangableBlock hangableBlock)) {
            return InteractionResult.PASS;
        }
        BlockPos offset;
        if (hit.getDirection().getAxis() == Direction.Axis.Y) {
            offset = pos.relative(player.getDirection().getOpposite());
        } else {
            offset = pos.relative(Direction.DOWN);
        }
        if (!level.getBlockState(offset).isAir()) {
            return InteractionResult.FAIL;
        }
        Direction hangDirection = Direction.UP;
        if (hit.getDirection().getAxis() == Direction.Axis.Y) {
            hangDirection = player.getDirection();
        }
        level.setBlock(offset, hangableBlock.defaultBlockState()
                .setValue(HangableBlock.FACING, player.getDirection())
                .setValue(HangableBlock.HANGING, true)
                .setValue(HangableBlock.HANG_DIRECTION, hangDirection), Block.UPDATE_CLIENTS);
        if (!player.isCreative()) {
            if (player.getItemInHand(hand).getCount() > 1) {
                player.getItemInHand(hand).setCount(player.getItemInHand(hand).getCount() - 1);
            } else {
                player.setItemInHand(hand, new ItemStack(Items.AIR));
            }
        }
        return InteractionResult.CONSUME;
    }
}
