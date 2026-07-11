package dev.imabad.theatrical.util;

import dev.imabad.theatrical.blocks.HangableBlock;
import dev.imabad.theatrical.blocks.light.BaseLightBlock;
import dev.imabad.theatrical.entities.FallingFixtureEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class FallingFixtureHelper {

    private FallingFixtureHelper() {}

    /**
     * Detaches a hanging fixture from its support and spawns a physics entity.
     * Returns false if the block is not eligible for a fall animation.
     */
    public static boolean startFall(ServerLevel level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof BaseLightBlock) || !state.getValue(HangableBlock.HANGING)) {
            return false;
        }
        if (state.getValue(HangableBlock.BROKEN)) {
            return false;
        }

        BlockEntity blockEntity = level.getBlockEntity(pos);
        level.removeBlock(pos, false);

        FallingFixtureEntity entity = FallingFixtureEntity.spawnFromBlock(level, pos, state, blockEntity);
        level.addFreshEntity(entity);
        return true;
    }
}
