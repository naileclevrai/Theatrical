package dev.imabad.theatrical.networks.dmxframe;

import dev.imabad.theatrical.Theatrical;
import dev.imabad.theatrical.config.TheatricalConfig;

/**
 * Optional debug counters for DMX frame sync (logged once per second when enabled).
 */
public final class DmxFrameStats {

    private static final DmxFrameStats SERVER = new DmxFrameStats();
    private static final DmxFrameStats CLIENT = new DmxFrameStats();

    private long windowStartMs = System.currentTimeMillis();
    private int fixturesThisWindow;
    private int framesThisWindow;
    private int packetsThisWindow;
    private long bytesThisWindow;
    private int chunkedFramesThisWindow;
    private long frameSizeSum;
    private int largestFrame;
    private int droppedFrames;

    private DmxFrameStats() {
    }

    public static DmxFrameStats server() {
        return SERVER;
    }

    public static DmxFrameStats client() {
        return CLIENT;
    }

    public void recordFrame(int fixtureCount, int packetCount, int frameBytes, boolean chunked) {
        fixturesThisWindow += fixtureCount;
        framesThisWindow++;
        packetsThisWindow += packetCount;
        bytesThisWindow += frameBytes;
        if (chunked) {
            chunkedFramesThisWindow++;
        }
        frameSizeSum += frameBytes;
        if (frameBytes > largestFrame) {
            largestFrame = frameBytes;
        }
        maybeLog();
    }

    public void recordDroppedFrame() {
        droppedFrames++;
        maybeLog();
    }

    private void maybeLog() {
        if (!TheatricalConfig.INSTANCE.COMMON.dmxFrameDebugStats) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - windowStartMs < 1000L) {
            return;
        }
        double seconds = (now - windowStartMs) / 1000.0;
        double avgKb = framesThisWindow > 0 ? (frameSizeSum / (double) framesThisWindow) / 1024.0 : 0.0;
        Theatrical.LOGGER.info(
                "DMX Sync\n---------\nFixtures   : {}\nFrames/s   : {}\nPackets/s  : {}\nBytes/s    : {} KB\n"
                        + "Chunked frames : {}\nAverage frame  : {} KB\nLargest frame  : {} KB\nDropped frames : {}",
                fixturesThisWindow,
                Math.round(framesThisWindow / seconds),
                Math.round(packetsThisWindow / seconds),
                Math.round(bytesThisWindow / seconds / 1024),
                chunkedFramesThisWindow,
                String.format("%.1f", avgKb),
                String.format("%.1f", largestFrame / 1024.0),
                droppedFrames
        );
        resetWindow(now);
    }

    private void resetWindow(long now) {
        windowStartMs = now;
        fixturesThisWindow = 0;
        framesThisWindow = 0;
        packetsThisWindow = 0;
        bytesThisWindow = 0;
        chunkedFramesThisWindow = 0;
        frameSizeSum = 0;
        largestFrame = 0;
        droppedFrames = 0;
    }
}
