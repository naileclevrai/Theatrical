package dev.imabad.theatrical.util;

/**
 * Zero-copy DMX channel reads from a shared universe buffer.
 */
public final class DmxChannels {

    public static final int UNIVERSE_SIZE = 512;

    private DmxChannels() {
    }

    public static int startOffset(int channelStart) {
        return channelStart > 0 ? channelStart - 1 : 0;
    }

    public static int read(byte[] buffer, int channelStart, int index) {
        int pos = startOffset(channelStart) + index;
        if (buffer == null || pos < 0 || pos >= buffer.length) {
            return 0;
        }
        return Byte.toUnsignedInt(buffer[pos]);
    }

    public static boolean hasChannels(byte[] buffer, int channelStart, int channelCount) {
        if (buffer == null || channelCount <= 0) {
            return false;
        }
        return startOffset(channelStart) + channelCount <= buffer.length;
    }

    public static byte[] normalize(byte[] data) {
        if (data == null) {
            return new byte[0];
        }
        if (data.length <= UNIVERSE_SIZE) {
            return data;
        }
        return java.util.Arrays.copyOf(data, UNIVERSE_SIZE);
    }
}
