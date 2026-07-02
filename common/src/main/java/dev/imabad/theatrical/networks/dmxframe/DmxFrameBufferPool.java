package dev.imabad.theatrical.networks.dmxframe;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Thread-local {@link FriendlyByteBuf} reuse for DMX frame encoding (avoids per-tick allocations).
 */
public final class DmxFrameBufferPool {

    private static final ThreadLocal<FriendlyByteBuf> ENCODE = ThreadLocal.withInitial(
            () -> new FriendlyByteBuf(Unpooled.buffer(8192)));

    private static final ThreadLocal<FriendlyByteBuf> CHUNK = ThreadLocal.withInitial(
            () -> new FriendlyByteBuf(Unpooled.buffer(4096)));

    private static final ThreadLocal<byte[]> SCRATCH = ThreadLocal.withInitial(() -> new byte[65536]);

    private DmxFrameBufferPool() {
    }

    public static FriendlyByteBuf encodeBuffer() {
        FriendlyByteBuf buf = ENCODE.get();
        buf.clear();
        return buf;
    }

    public static FriendlyByteBuf chunkBuffer() {
        FriendlyByteBuf buf = CHUNK.get();
        buf.clear();
        return buf;
    }

    /** Returns a scratch array at least {@code minSize} bytes (may grow, reused per thread). */
    public static byte[] scratch(int minSize) {
        byte[] current = SCRATCH.get();
        if (current.length < minSize) {
            current = new byte[Integer.highestOneBit(minSize - 1) << 1];
            SCRATCH.set(current);
        }
        return current;
    }

    public static byte[] copyReadable(FriendlyByteBuf buf) {
        int len = buf.readableBytes();
        byte[] out = new byte[len];
        buf.getBytes(buf.readerIndex(), out);
        return out;
    }

    public static void release() {
        ENCODE.remove();
        CHUNK.remove();
        SCRATCH.remove();
    }
}
