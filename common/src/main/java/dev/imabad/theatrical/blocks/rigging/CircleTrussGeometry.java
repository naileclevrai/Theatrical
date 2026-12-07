package dev.imabad.theatrical.blocks.rigging;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Discrete horizontal circle of square truss.
 *
 * <p>Minecraft cannot store a true curve, so each cell is still one block. The pieces
 * are 4-connected (they share faces, never only a corner) so an NDI Displays hoist
 * sees one island and can fly the ring. {@code segment} is the tangent in 45° steps
 * so the baked model follows the circle instead of stair-stepping axis-aligned boxes.
 */
public final class CircleTrussGeometry {

    public static final int MIN_RADIUS = 2;
    public static final int MAX_RADIUS = 12;
    public static final int DEFAULT_RADIUS = 4;
    public static final int SEGMENTS = 8;

    private CircleTrussGeometry() {
    }

    public static int clampRadius(int radius) {
        return Mth.clamp(radius, MIN_RADIUS, MAX_RADIUS);
    }

    public static int nextRadius(int radius) {
        int next = clampRadius(radius) + 1;
        return next > MAX_RADIUS ? MIN_RADIUS : next;
    }

    /** Closed 4-connected ring size for this radius. */
    public static int pieceCount(int radius) {
        return clampRadius(radius) * 8;
    }

    /**
     * Maps Minecraft yaw (0 = south) to a tangent segment so a placed piece runs
     * across the player, ready to continue a ring.
     */
    public static int segmentFromMinecraftYaw(float yawDegrees) {
        return Math.floorMod(Math.round(Mth.wrapDegrees(yawDegrees) / 45f), SEGMENTS);
    }

    public static int segmentFromOffset(int dx, int dz) {
        return segmentFromRadians(Math.atan2(dz, dx) + Math.PI / 2.0);
    }

    public static int segmentFromRadians(double radians) {
        return Math.floorMod((int) Math.round(radians / (Math.PI / 4.0)), SEGMENTS);
    }

    public static List<Cell> ring(BlockPos center, int radius) {
        int r = clampRadius(radius);
        int steps = Math.max(32, r * 16);
        List<BlockPos> samples = new ArrayList<>();
        for (int i = 0; i < steps; i++) {
            double angle = (Math.PI * 2.0 * i) / steps;
            BlockPos sample = center.offset(
                    (int) Math.round(r * Math.cos(angle)),
                    0,
                    (int) Math.round(r * Math.sin(angle)));
            if (samples.isEmpty() || !samples.get(samples.size() - 1).equals(sample)) {
                samples.add(sample);
            }
        }
        if (!samples.isEmpty() && !samples.get(0).equals(samples.get(samples.size() - 1))) {
            samples.add(samples.get(0));
        }

        List<BlockPos> path = new ArrayList<>();
        path.add(samples.get(0));
        for (int i = 0; i < samples.size() - 1; i++) {
            walk4(samples.get(i), samples.get(i + 1), center, r, path);
        }

        Map<BlockPos, Integer> unique = new LinkedHashMap<>();
        for (BlockPos pos : path) {
            unique.putIfAbsent(pos.immutable(), segmentFromOffset(pos.getX() - center.getX(), pos.getZ() - center.getZ()));
        }

        List<Map.Entry<BlockPos, Integer>> ordered = new ArrayList<>(unique.entrySet());
        ordered.sort((a, b) -> Double.compare(
                Math.atan2(a.getKey().getZ() - center.getZ(), a.getKey().getX() - center.getX()),
                Math.atan2(b.getKey().getZ() - center.getZ(), b.getKey().getX() - center.getX())));
        int count = ordered.size();
        List<Cell> cells = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            Map.Entry<BlockPos, Integer> entry = ordered.get(i);
            cells.add(new Cell(entry.getKey(), entry.getValue(), i, count));
        }
        return cells;
    }

    private static void walk4(BlockPos from, BlockPos to, BlockPos center, int radius, List<BlockPos> path) {
        int x = from.getX();
        int y = from.getY();
        int z = from.getZ();
        int tx = to.getX();
        int tz = to.getZ();
        double cx = center.getX();
        double cz = center.getZ();
        while (x != tx || z != tz) {
            int dx = Integer.signum(tx - x);
            int dz = Integer.signum(tz - z);
            if (dx != 0 && dz != 0) {
                double alongX = Math.hypot((x + dx) - cx, z - cz);
                double alongZ = Math.hypot(x - cx, (z + dz) - cz);
                if (Math.abs(alongX - radius) <= Math.abs(alongZ - radius)) {
                    x += dx;
                } else {
                    z += dz;
                }
            } else if (dx != 0) {
                x += dx;
            } else {
                z += dz;
            }
            path.add(new BlockPos(x, y, z));
        }
    }

    public record Cell(BlockPos pos, int segment, int index, int count) {
    }
}
