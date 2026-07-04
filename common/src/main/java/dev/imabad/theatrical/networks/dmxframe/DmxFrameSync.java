package dev.imabad.theatrical.networks.dmxframe;

import dev.imabad.theatrical.config.TheatricalConfig;
import dev.imabad.theatrical.net.dmx.DmxFramePacket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Batches fixture updates into {@link DmxFramePacket}s with fixture-aligned chunking, optional
 * compression, per-player chunk visibility, and reusable encode buffers.
 */
public final class DmxFrameSync {

    private static final Object lock = new Object();
    private static final Set<BlockPos> dirty = new HashSet<>();
    private static int frameIdCounter;

    private DmxFrameSync() {
    }

    public static void markDirty(BlockPos pos) {
        if (pos == null) {
            return;
        }
        synchronized (lock) {
            dirty.add(pos.immutable());
        }
    }

    public static void flush(MinecraftServer server) {
        if (server == null || !TheatricalConfig.INSTANCE.COMMON.batchDmxFrameSync) {
            return;
        }
        Set<BlockPos> snapshot;
        synchronized (lock) {
            if (dirty.isEmpty()) {
                return;
            }
            snapshot = new HashSet<>(dirty);
            dirty.clear();
        }

        DmxNetworkBus.beginFlush();
        try {
            List<ServerPlayer> players = server.getPlayerList().getPlayers();
            if (players.isEmpty()) {
                return;
            }

            boolean perPlayer = TheatricalConfig.INSTANCE.COMMON.dmxFramePerPlayerSync;
            int maxChunkBytes = Math.max(4096, TheatricalConfig.INSTANCE.COMMON.dmxFrameMaxChunkBytes);
            int compressThreshold = TheatricalConfig.INSTANCE.COMMON.dmxFrameCompressThreshold;

            if (perPlayer) {
                for (ServerPlayer player : players) {
                    List<byte[]> entries = collectEntries(server, snapshot, player);
                    if (!entries.isEmpty()) {
                        sendFrame(List.of(player), entries, maxChunkBytes, compressThreshold);
                    }
                }
            } else {
                List<byte[]> entries = collectEntries(server, snapshot, null);
                if (!entries.isEmpty()) {
                    sendFrame(players, entries, maxChunkBytes, compressThreshold);
                }
            }
        } finally {
            DmxNetworkBus.endFlush();
        }
    }

    private static List<byte[]> collectEntries(MinecraftServer server, Set<BlockPos> snapshot, ServerPlayer viewer) {
        List<byte[]> entries = new ArrayList<>(snapshot.size());
        FriendlyByteBuf scratch = DmxFrameBufferPool.chunkBuffer();
        for (BlockPos pos : snapshot) {
            BlockEntity be = findBlockEntity(server, pos);
            if (be == null) {
                continue;
            }
            if (viewer != null && !isChunkVisibleTo(viewer, pos)) {
                continue;
            }
            if (DmxFrameCodec.encodedSize(be) <= 0) {
                continue;
            }
            scratch.clear();
            DmxFrameCodec.writeEntry(scratch, be);
            entries.add(DmxFrameBufferPool.copyReadable(scratch));
        }
        return entries;
    }

    private static BlockEntity findBlockEntity(MinecraftServer server, BlockPos pos) {
        for (ServerLevel level : server.getAllLevels()) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be != null) {
                return be;
            }
        }
        return null;
    }

    private static void sendFrame(List<ServerPlayer> recipients, List<byte[]> entries,
                                  int maxChunkBytes, int compressThreshold) {
        int fixtureCount = entries.size();
        int uncompressedSize = 0;
        for (byte[] entry : entries) {
            uncompressedSize += entry.length;
        }

        byte[] uncompressed = concatEntries(entries);
        boolean compressed = false;
        byte[] wirePayload = uncompressed;
        List<byte[]> chunks;

        if (compressThreshold > 0 && uncompressedSize >= compressThreshold) {
            byte[] deflated = DmxFrameCompressor.maybeCompress(uncompressed, compressThreshold);
            if (deflated != uncompressed) {
                compressed = true;
                wirePayload = deflated;
                chunks = packBinary(wirePayload, maxChunkBytes);
            } else {
                chunks = packFixtureEntries(entries, maxChunkBytes);
            }
        } else {
            chunks = packFixtureEntries(entries, maxChunkBytes);
        }

        int frameId = ++frameIdCounter;
        int chunkCount = chunks.size();
        boolean chunked = chunkCount > 1;
        DmxFrameStats.server().recordFrame(fixtureCount, chunkCount * recipients.size(), wirePayload.length, chunked);

        for (ServerPlayer player : recipients) {
            for (int i = 0; i < chunkCount; i++) {
                new DmxFramePacket(frameId, i, chunkCount, compressed, uncompressedSize, chunks.get(i))
                        .sendTo(player);
            }
        }
    }

    private static byte[] concatEntries(List<byte[]> entries) {
        int total = 0;
        for (byte[] entry : entries) {
            total += entry.length;
        }
        byte[] out = new byte[total];
        int offset = 0;
        for (byte[] entry : entries) {
            System.arraycopy(entry, 0, out, offset, entry.length);
            offset += entry.length;
        }
        return out;
    }

    /** Splits arbitrary payload (used for compressed frames). */
    static List<byte[]> packBinary(byte[] payload, int maxChunkBytes) {
        List<byte[]> chunks = new ArrayList<>();
        if (payload.length <= maxChunkBytes) {
            chunks.add(payload);
            return chunks;
        }
        for (int offset = 0; offset < payload.length; offset += maxChunkBytes) {
            int len = Math.min(maxChunkBytes, payload.length - offset);
            byte[] slice = new byte[len];
            System.arraycopy(payload, offset, slice, 0, len);
            chunks.add(slice);
        }
        return chunks;
    }

    /** Never splits a fixture entry mid-payload. */
    static List<byte[]> packFixtureEntries(List<byte[]> entries, int maxChunkBytes) {
        List<byte[]> chunks = new ArrayList<>();
        FriendlyByteBuf current = DmxFrameBufferPool.chunkBuffer();
        for (byte[] entry : entries) {
            if (entry.length > maxChunkBytes) {
                if (current.isReadable()) {
                    chunks.add(DmxFrameBufferPool.copyReadable(current));
                    current.clear();
                }
                chunks.add(entry);
                continue;
            }
            if (current.readableBytes() > 0 && current.readableBytes() + entry.length > maxChunkBytes) {
                chunks.add(DmxFrameBufferPool.copyReadable(current));
                current.clear();
            }
            current.writeBytes(entry);
        }
        if (current.isReadable()) {
            chunks.add(DmxFrameBufferPool.copyReadable(current));
        }
        return chunks;
    }

    private static boolean isChunkVisibleTo(ServerPlayer player, BlockPos pos) {
        ChunkPos chunk = new ChunkPos(pos);
        int view = player.server.getPlayerList().getViewDistance();
        ChunkPos playerChunk = player.chunkPosition();
        return Math.abs(chunk.x - playerChunk.x) <= view && Math.abs(chunk.z - playerChunk.z) <= view;
    }

    public static void sendImmediateBlockEntitySync(BlockEntity be) {
        if (be == null || be.getLevel() == null || be.getLevel().isClientSide()) {
            return;
        }
        BlockState state = be.getBlockState();
        be.getLevel().sendBlockUpdated(be.getBlockPos(), state, state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
    }
}
