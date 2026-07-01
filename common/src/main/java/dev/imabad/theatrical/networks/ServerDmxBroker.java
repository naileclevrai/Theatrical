package dev.imabad.theatrical.networks;

import dev.imabad.theatrical.api.dmx.DMXConsumer;
import dev.imabad.theatrical.util.DmxChannels;
import net.minecraft.server.MinecraftServer;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Batches Art-Net / console DMX into one server-tick apply pass per universe.
 * Keeps solo and multiplayer behaviour aligned and avoids main-thread stalls.
 */
public final class ServerDmxBroker {

    private record UniverseKey(UUID networkId, int universe) {}

    private static final Object pendingLock = new Object();
    private static final Map<UniverseKey, byte[]> pending = new HashMap<>();
    private static final Map<UniverseKey, byte[]> lastApplied = new HashMap<>();

    private ServerDmxBroker() {
    }

    public static void queue(UUID networkId, int universe, byte[] data) {
        if (networkId == null || universe < 0 || data == null || data.length == 0) {
            return;
        }
        int length = Math.min(data.length, DmxChannels.UNIVERSE_SIZE);
        UniverseKey key = new UniverseKey(networkId, universe);
        synchronized (pendingLock) {
            pending.put(key, Arrays.copyOf(data, length));
        }
    }

    /** Called at server tick start so fixtures see fresh DMX before their own tick. */
    public static void flush(MinecraftServer server) {
        if (server == null) {
            return;
        }
        Map<UniverseKey, byte[]> snapshot;
        synchronized (pendingLock) {
            if (pending.isEmpty()) {
                return;
            }
            snapshot = new HashMap<>(pending);
            pending.clear();
        }

        TheatricalNetworkData networkData = TheatricalNetworkData.getInstance(server.overworld());
        for (Map.Entry<UniverseKey, byte[]> entry : snapshot.entrySet()) {
            UniverseKey key = entry.getKey();
            TheatricalNetwork network = networkData.getNetwork(key.networkId());
            if (network == null) {
                continue;
            }
            byte[] normalized = DmxChannels.normalize(entry.getValue());
            byte[] previous = lastApplied.get(key);
            if (previous != null && Arrays.equals(previous, normalized)) {
                continue;
            }
            lastApplied.put(key, normalized);

            Collection<DMXConsumer> consumers = network.dmx().getConsumers(key.universe());
            if (consumers == null || consumers.isEmpty()) {
                continue;
            }
            for (DMXConsumer consumer : consumers) {
                consumer.consume(normalized);
            }
        }
    }

    public static void clearNetwork(UUID networkId) {
        synchronized (pendingLock) {
            pending.keySet().removeIf(key -> key.networkId().equals(networkId));
        }
        lastApplied.keySet().removeIf(key -> key.networkId().equals(networkId));
    }
}
