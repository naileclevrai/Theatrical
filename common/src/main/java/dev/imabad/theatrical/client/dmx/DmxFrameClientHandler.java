package dev.imabad.theatrical.client.dmx;

import dev.imabad.theatrical.net.dmx.DmxFramePacket;
import dev.imabad.theatrical.networks.dmxframe.DmxFrameCodec;
import dev.imabad.theatrical.networks.dmxframe.DmxFrameCompressor;
import dev.imabad.theatrical.networks.dmxframe.DmxFrameStats;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;

/**
 * Reassembles chunked {@link DmxFramePacket}s and applies fixture state locally.
 * Incomplete frames are dropped in favour of the next frame (real-time DMX stream).
 */
public final class DmxFrameClientHandler {

    private static final Map<Integer, PendingFrame> pending = new HashMap<>();

    private DmxFrameClientHandler() {
    }

    public static void handle(DmxFramePacket packet) {
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        int frameId = packet.getFrameId();
        int chunkCount = packet.getChunkCount();
        if (chunkCount <= 0 || packet.getChunkIndex() >= chunkCount) {
            return;
        }

        PendingFrame frame = pending.computeIfAbsent(frameId, id -> new PendingFrame(chunkCount));
        if (frame.chunkCount != chunkCount || frame.compressed != packet.isCompressed()
                || frame.uncompressedSize != packet.getUncompressedSize()) {
            DmxFrameStats.client().recordDroppedFrame();
            frame.reset(chunkCount, packet.isCompressed(), packet.getUncompressedSize());
        }
        frame.chunks[packet.getChunkIndex()] = packet.getPayload();

        if (pending.size() > 4) {
            int cutoff = frameId - 4;
            pending.keySet().removeIf(id -> {
                if (id < cutoff) {
                    DmxFrameStats.client().recordDroppedFrame();
                    return true;
                }
                return false;
            });
        }

        if (!frame.isComplete()) {
            return;
        }
        pending.remove(frameId);
        byte[] assembled = frame.assemble();
        byte[] payload = frame.compressed
                ? DmxFrameCompressor.decompress(assembled, frame.uncompressedSize)
                : assembled;
        applyFrame(level, payload);
        DmxFrameStats.client().recordFrame(
                countEntries(payload),
                chunkCount,
                assembled.length,
                chunkCount > 1
        );
    }

    private static void applyFrame(Level level, byte[] payload) {
        FriendlyByteBuf buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.wrappedBuffer(payload));
        while (buf.isReadable()) {
            DmxFrameCodec.applyNextEntry(buf, level);
        }
    }

    private static int countEntries(byte[] payload) {
        FriendlyByteBuf buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.wrappedBuffer(payload));
        int count = 0;
        while (buf.isReadable()) {
            buf.readLong();
            byte flags = buf.readByte();
            buf.skipBytes(8);
            if ((flags & dev.imabad.theatrical.networks.dmxframe.DmxFrameFlags.HAS_PAN_TILT_FOCUS) != 0) {
                buf.skipBytes(DmxFrameCodec.PAN_TILT_FOCUS_BYTES);
            }
            if ((flags & dev.imabad.theatrical.networks.dmxframe.DmxFrameFlags.HAS_EXTENDED) != 0) {
                byte type = buf.readByte();
                if (type == dev.imabad.theatrical.api.dmx.DmxFrameExtendedFixture.EXTRA_TYPE_LASER) {
                    buf.skipBytes(12);
                }
            }
            count++;
        }
        return count;
    }

    private static final class PendingFrame {
        int chunkCount;
        boolean compressed;
        int uncompressedSize;
        byte[][] chunks;

        PendingFrame(int chunkCount) {
            reset(chunkCount, false, 0);
        }

        void reset(int count, boolean compressed, int uncompressedSize) {
            chunkCount = count;
            this.compressed = compressed;
            this.uncompressedSize = uncompressedSize;
            chunks = new byte[count][];
        }

        boolean isComplete() {
            for (byte[] chunk : chunks) {
                if (chunk == null) {
                    return false;
                }
            }
            return true;
        }

        byte[] assemble() {
            int total = 0;
            for (byte[] chunk : chunks) {
                total += chunk.length;
            }
            byte[] out = new byte[total];
            int offset = 0;
            for (byte[] chunk : chunks) {
                System.arraycopy(chunk, 0, out, offset, chunk.length);
                offset += chunk.length;
            }
            return out;
        }
    }
}
