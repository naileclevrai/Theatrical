package dev.imabad.theatrical.blockentities.light;

import dev.imabad.theatrical.api.Fixture;
import dev.imabad.theatrical.blockentities.BlockEntities;
import dev.imabad.theatrical.fixtures.Fixtures;
import dev.imabad.theatrical.util.DmxChannels;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

public class LEDPanelBlockEntity extends BaseDMXConsumerLightBlockEntity {
    public LEDPanelBlockEntity(BlockPos blockPos, BlockState blockState) {
        super(BlockEntities.LED_PANEL.get(), blockPos, blockState);
        setChannelCount(4);
    }

    @Override
    public Fixture getFixture() {
        return Fixtures.LED_PANEL.get();
    }

    @Override
    public void consume(byte[] dmxValues) {
        if (!DmxChannels.hasChannels(dmxValues, getChannelStart(), 4)) {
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
        finishDmxUpdate(hasUpdated, prevAdvanced);
    }

    @Override
    public int getDeviceTypeId() {
        return 0x03;
    }

    @Override
    public String getModelName() {
        return "LED Panel";
    }

    @Override
    public ResourceLocation getFixtureId() {
        return Fixtures.LED_PANEL.getId();
    }

    @Override
    public int getActivePersonality() {
        return 0;
    }

    public int convertByteToInt(byte val) {
        return Byte.toUnsignedInt(val);
    }

    @Override
    public float getMaxLightDistance() {
        return 1;
    }

    @Override
    public String getTranslationKey() {
        return "block.theatrical.led_panel";
    }
}
