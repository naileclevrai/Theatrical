package dev.imabad.theatrical.networks.dmxframe;

import java.util.zip.Deflater;

/**
 * Optional DEFLATE compression for large DMX frames. Uses a thread-local {@link Deflater}.
 */
public final class DmxFrameCompressor {

    private static final ThreadLocal<Deflater> DEFLATER = ThreadLocal.withInitial(
            () -> new Deflater(Deflater.BEST_SPEED));

    private DmxFrameCompressor() {
    }

    public static byte[] maybeCompress(byte[] input, int thresholdBytes) {
        if (thresholdBytes <= 0 || input.length < thresholdBytes) {
            return input;
        }
        Deflater deflater = DEFLATER.get();
        deflater.reset();
        deflater.setInput(input);
        deflater.finish();
        byte[] scratch = DmxFrameBufferPool.scratch(input.length);
        int len = deflater.deflate(scratch);
        if (len <= 0 || len >= input.length) {
            return input;
        }
        byte[] out = new byte[len];
        System.arraycopy(scratch, 0, out, 0, len);
        return out;
    }

    public static byte[] decompress(byte[] compressed, int uncompressedHint) {
        java.util.zip.Inflater inflater = new java.util.zip.Inflater();
        try {
            inflater.setInput(compressed);
            byte[] scratch = DmxFrameBufferPool.scratch(Math.max(uncompressedHint, compressed.length * 4));
            int len = inflater.inflate(scratch);
            byte[] out = new byte[len];
            System.arraycopy(scratch, 0, out, 0, len);
            return out;
        } catch (java.util.zip.DataFormatException ex) {
            return compressed;
        } finally {
            inflater.end();
        }
    }
}
