package dev.imabad.theatrical.util;

import dev.imabad.theatrical.Theatrical;
import dev.imabad.theatrical.blocks.HangableBlock;
import dev.imabad.theatrical.blocks.light.BaseLightBlock;
import dev.imabad.theatrical.entities.FallingFixtureEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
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
        CompoundTag savedData = null;
        if (blockEntity != null) {
            savedData = blockEntity.saveWithFullMetadata();
            savedData.remove("x");
            savedData.remove("y");
            savedData.remove("z");
        }

        level.removeBlock(pos, false);

        FallingFixtureEntity entity = FallingFixtureEntity.spawnFromBlock(level, pos, state, blockEntity);
        if (!level.addFreshEntity(entity)) {
            Theatrical.LOGGER.warn("Failed to spawn falling fixture at {} — is theatrical:falling_fixture registered?", pos);
            level.setBlock(pos, state, 3);
            BlockEntity restored = level.getBlockEntity(pos);
            if (restored != null && savedData != null) {
                restored.load(savedData);
                restored.setChanged();
            }
            return false;
        }
        Theatrical.LOGGER.debug("Fixture falling at {} after support removed", pos);
        return true;
    }
}
