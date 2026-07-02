package dev.imabad.theatrical.networks.dmxframe;

import dev.imabad.theatrical.api.dmx.DmxFrameExtendedFixture;
import dev.imabad.theatrical.blockentities.light.BaseDMXConsumerLightBlockEntity;
import dev.imabad.theatrical.blockentities.light.BaseLightBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Compact binary codec for DMX fixture entries (primitives only, {@link BlockPos#asLong()}).
 */
public final class DmxFrameCodec {

    /** pos long (8) + flags (1) + intensity/rgb (4) + prev intensity/rgb (4). */
    public static final int BASE_ENTRY_BYTES = 17;
    /** pan/tilt/focus + prev as shorts. */
    public static final int PAN_TILT_FOCUS_BYTES = 12;

    private DmxFrameCodec() {
    }

    public static int encodedSize(BlockEntity be) {
        if (!(be instanceof BaseLightBlockEntity light)) {
            return 0;
        }
        int size = BASE_ENTRY_BYTES;
        if (includePanTiltFocus(light)) {
            size += PAN_TILT_FOCUS_BYTES;
        }
        if (be instanceof DmxFrameExtendedFixture extended) {
            size += 1 + extendedPayloadBytes(extended);
        }
        return size;
    }

    public static void writeEntry(FriendlyByteBuf buf, BlockEntity be) {
        if (!(be instanceof BaseLightBlockEntity light)) {
            return;
        }
        buf.writeLong(be.getBlockPos().asLong());
        byte flags = 0;
        boolean panTilt = includePanTiltFocus(light);
        if (panTilt) {
            flags |= DmxFrameFlags.HAS_PAN_TILT_FOCUS;
        }
        if (be instanceof DmxFrameExtendedFixture extended) {
            flags |= DmxFrameFlags.HAS_EXTENDED;
            buf.writeByte(flags);
            writeBase(buf, light);
            if (panTilt) {
                writePanTiltFocus(buf, light);
            }
            buf.writeByte(extended.dmxFrameExtraType());
            extended.writeDmxFrameExtras(buf);
            return;
        }
        buf.writeByte(flags);
        writeBase(buf, light);
        if (panTilt) {
            writePanTiltFocus(buf, light);
        }
    }

    public static void applyNextEntry(FriendlyByteBuf buf, Level level) {
        if (!buf.isReadable()) {
            return;
        }
        BlockPos pos = BlockPos.of(buf.readLong());
        BlockEntity be = level.getBlockEntity(pos);
        byte flags = buf.readByte();
        if (!(be instanceof BaseLightBlockEntity light)) {
            skipRemainder(buf, flags);
            return;
        }
        readBase(buf, light);
        if ((flags & DmxFrameFlags.HAS_PAN_TILT_FOCUS) != 0) {
            readPanTiltFocus(buf, light);
        } else {
            light.syncPrevAnglesToCurrent();
        }
        if ((flags & DmxFrameFlags.HAS_EXTENDED) != 0) {
            byte extraType = buf.readByte();
            if (be instanceof DmxFrameExtendedFixture extended && extended.dmxFrameExtraType() == extraType) {
                extended.applyDmxFrameExtras(buf);
            } else {
                skipExtendedPayload(buf, extraType);
            }
        }
    }

    private static void skipRemainder(FriendlyByteBuf buf, byte flags) {
        buf.skipBytes(8);
        if ((flags & DmxFrameFlags.HAS_PAN_TILT_FOCUS) != 0) {
            buf.skipBytes(PAN_TILT_FOCUS_BYTES);
        }
        if ((flags & DmxFrameFlags.HAS_EXTENDED) != 0) {
            skipExtendedPayload(buf, buf.readByte());
        }
    }

    private static void skipExtendedPayload(FriendlyByteBuf buf, byte extraType) {
        if (extraType == DmxFrameExtendedFixture.EXTRA_TYPE_LASER) {
            buf.skipBytes(12);
        }
    }

    private static int extendedPayloadBytes(DmxFrameExtendedFixture extended) {
        return switch (extended.dmxFrameExtraType()) {
            case DmxFrameExtendedFixture.EXTRA_TYPE_LASER -> 12;
            default -> 0;
        };
    }

    private static boolean includePanTiltFocus(BaseLightBlockEntity light) {
        if (light instanceof BaseDMXConsumerLightBlockEntity dmx) {
            return dmx.getChannelCount() >= 7;
        }
        return false;
    }

    private static void writeBase(FriendlyByteBuf buf, BaseLightBlockEntity light) {
        buf.writeByte(light.getIntensityChannel());
        buf.writeByte(light.getRed());
        buf.writeByte(light.getGreen());
        buf.writeByte(light.getBlue());
        buf.writeByte(light.getPrevIntensity());
        buf.writeByte(light.getPrevRed());
        buf.writeByte(light.getPrevGreen());
        buf.writeByte(light.getPrevBlue());
    }

    private static void readBase(FriendlyByteBuf buf, BaseLightBlockEntity light) {
        light.applyDmxFrameBase(
                buf.readUnsignedByte(),
                buf.readUnsignedByte(),
                buf.readUnsignedByte(),
                buf.readUnsignedByte(),
                buf.readUnsignedByte(),
                buf.readUnsignedByte(),
                buf.readUnsignedByte(),
                buf.readUnsignedByte()
        );
    }

    private static void writePanTiltFocus(FriendlyByteBuf buf, BaseLightBlockEntity light) {
        buf.writeShort(light.getPan());
        buf.writeShort(light.getTilt());
        buf.writeShort(light.getFocus());
        buf.writeShort(light.getPrevPan());
        buf.writeShort(light.getPrevTilt());
        buf.writeShort(light.getPrevFocus());
    }

    private static void readPanTiltFocus(FriendlyByteBuf buf, BaseLightBlockEntity light) {
        light.applyDmxFramePanTiltFocus(
                buf.readShort(),
                buf.readShort(),
                buf.readShort(),
                buf.readShort(),
                buf.readShort(),
                buf.readShort()
        );
    }
}
