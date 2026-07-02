package dev.imabad.theatrical.networks.dmxframe;

/**
 * Cross-mod network priority hook. Other mods (e.g. LumaVision video relay) can defer bulk uploads
 * while DMX frames are being flushed so lighting stays real-time.
 */
public final class DmxNetworkBus {

    private static volatile boolean flushing;
    private static volatile long flushEndNanos;

    private DmxNetworkBus() {
    }

    public static void beginFlush() {
        flushing = true;
    }

    public static void endFlush() {
        flushing = false;
        flushEndNanos = System.nanoTime();
    }

    /** True while DMX is flushing or within ~2 ms afterward (yields bandwidth to DMX). */
    public static boolean shouldYieldToDmx() {
        if (flushing) {
            return true;
        }
        return System.nanoTime() - flushEndNanos < 2_000_000L;
    }
}
