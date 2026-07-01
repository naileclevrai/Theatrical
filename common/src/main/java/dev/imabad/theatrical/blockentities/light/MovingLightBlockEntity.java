package dev.imabad.theatrical.blockentities.light;

import dev.imabad.theatrical.api.Fixture;
import dev.imabad.theatrical.blockentities.BlockEntities;
import dev.imabad.theatrical.blocks.light.MovingLightBlock;
import dev.imabad.theatrical.fixtures.Fixtures;
import dev.imabad.theatrical.util.DmxChannels;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class MovingLightBlockEntity extends BaseDMXConsumerLightBlockEntity {
    public MovingLightBlockEntity(BlockEntityType<?> blockEntityType, BlockPos blockPos, BlockState blockState) {
        super(blockEntityType, blockPos, blockState);
        setChannelCount(7);
    }

    public MovingLightBlockEntity(BlockPos pos, BlockState state) {
        this(BlockEntities.MOVING_LIGHT.get(), pos, state);
    }
    @Override
    public Fixture getFixture() {
        return Fixtures.MOVING_LIGHT.get();
    }

    @Override
    public void consume(byte[] dmxValues) {
        if (!DmxChannels.hasChannels(dmxValues, getChannelStart(), 7)) {
            return;
        }
        boolean prevAdvanced = beginDmxUpdate();
        boolean hasUpdated = false;
        int newIntensity = DmxChannels.read(dmxValues, getChannelStart(), 0);
        if(intensity != newIntensity){
            intensity = newIntensity;
            hasUpdated = true;
        }
        int newRed = DmxChannels.read(dmxValues, getChannelStart(), 1);
        if(red != newRed) {
            red = newRed;
            hasUpdated = true;
        }
        int newGreen = DmxChannels.read(dmxValues, getChannelStart(), 2);
        if(green != newGreen){
            green = newGreen;
            hasUpdated = true;
        }
        int newBlue = DmxChannels.read(dmxValues, getChannelStart(), 3);
        if(blue != newBlue){
            blue = newBlue;
            hasUpdated = true;
        }
        int newFocus = DmxChannels.read(dmxValues, getChannelStart(), 4);
        if(focus != newFocus){
            focus = newFocus;
            hasUpdated = true;
        }
        int newPan = (int) ((DmxChannels.read(dmxValues, getChannelStart(), 5) * 360) / 255f) - 180;
        if(pan != newPan){
            pan = newPan;
            hasUpdated = true;
        }
        int newTilt = (int) ((DmxChannels.read(dmxValues, getChannelStart(), 6) * 270) / 255F) - 225;
        if(tilt != newTilt){
            tilt = newTilt;
            hasUpdated = true;
        }
        finishDmxUpdate(hasUpdated, prevAdvanced);
    }

    @Override
    public int getDeviceTypeId() {
        return 0x01;
    }

    @Override
    public String getModelName() {
        return "Moving Head";
    }

    @Override
    public ResourceLocation getFixtureId() {
        return Fixtures.MOVING_LIGHT.getId();
    }

    @Override
    public int getActivePersonality() {
        return 0;
    }

    public int convertByteToInt(byte val) {
        return Byte.toUnsignedInt(val);
    }
    @Override
    public boolean isUpsideDown() {
        return getBlockState().getValue(MovingLightBlock.HANGING) && getBlockState().getValue(MovingLightBlock.HANG_DIRECTION) == Direction.UP;
    }

    @Override
    public int getBasePan() {
        return 0;
    }

    @Override
    public String getTranslationKey() {
        return "block.theatrical.moving_light";
    }
}
