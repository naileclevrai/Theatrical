package dev.imabad.theatrical.net.dmx;

import dev.architectury.networking.NetworkManager;
import dev.architectury.networking.simple.BaseS2CMessage;
import dev.architectury.networking.simple.MessageType;
import dev.imabad.theatrical.TheatricalClient;
import dev.imabad.theatrical.net.TheatricalNet;
import dev.imabad.theatrical.networks.dmxframe.DmxFramePacketFlags;
import net.fabricmc.api.EnvType;
import net.minecraft.network.FriendlyByteBuf;

/**
 * One chunk of a batched DMX fixture frame. Clients reassemble all chunks sharing the same
 * {@link #frameId} before applying fixture updates locally.
 */
public class DmxFramePacket extends BaseS2CMessage {

    private final int frameId;
    private final int chunkIndex;
    private final int chunkCount;
    private final boolean compressed;
    private final int uncompressedSize;
    private final byte[] payload;

    public DmxFramePacket(int frameId, int chunkIndex, int chunkCount, boolean compressed,
                          int uncompressedSize, byte[] payload) {
        this.frameId = frameId;
        this.chunkIndex = chunkIndex;
        this.chunkCount = chunkCount;
        this.compressed = compressed;
        this.uncompressedSize = uncompressedSize;
        this.payload = payload == null ? new byte[0] : payload;
    }

    public DmxFramePacket(FriendlyByteBuf buf) {
        frameId = buf.readInt();
        chunkIndex = buf.readUnsignedByte();
        chunkCount = buf.readUnsignedByte();
        byte flags = buf.readByte();
        compressed = (flags & DmxFramePacketFlags.COMPRESSED) != 0;
        uncompressedSize = buf.readVarInt();
        payload = buf.readByteArray();
    }

    @Override
    public MessageType getType() {
        return TheatricalNet.DMX_FRAME;
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeInt(frameId);
        buf.writeByte(chunkIndex);
        buf.writeByte(chunkCount);
        buf.writeByte(compressed ? DmxFramePacketFlags.COMPRESSED : 0);
        buf.writeVarInt(uncompressedSize);
        buf.writeByteArray(payload);
    }

    @Override
    public void handle(NetworkManager.PacketContext context) {
        if (context.getEnv() == EnvType.CLIENT) {
            TheatricalClient.handleDmxFrame(this);
        }
    }

    public int getFrameId() {
        return frameId;
    }

    public int getChunkIndex() {
        return chunkIndex;
    }

    public int getChunkCount() {
        return chunkCount;
    }

    public boolean isCompressed() {
        return compressed;
    }

    public int getUncompressedSize() {
        return uncompressedSize;
    }

    public byte[] getPayload() {
        return payload;
    }
}
