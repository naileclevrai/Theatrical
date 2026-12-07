package dev.imabad.theatrical.blockentities.rigging;

import dev.imabad.theatrical.blockentities.BlockEntities;
import dev.imabad.theatrical.blockentities.ClientSyncBlockEntity;
import dev.imabad.theatrical.blocks.rigging.CircleTrussGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Remembers which slice of which ring this cell belongs to, so the renderer can draw a
 * real circular tube instead of a straight box, and so a flown hoist snapshot still
 * knows the curve.
 */
public class CircleTrussBlockEntity extends ClientSyncBlockEntity {

    private int radius = CircleTrussGeometry.DEFAULT_RADIUS;
    private int centerOffX;
    private int centerOffZ;
    private int index;
    private int count = CircleTrussGeometry.pieceCount(CircleTrussGeometry.DEFAULT_RADIUS);

    public CircleTrussBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntities.TRUSS_CIRCLE.get(), pos, state);
    }

    public void bind(BlockPos center, int radius, int index, int count) {
        this.radius = CircleTrussGeometry.clampRadius(radius);
        this.centerOffX = center.getX() - getBlockPos().getX();
        this.centerOffZ = center.getZ() - getBlockPos().getZ();
        this.index = Math.max(0, index);
        this.count = Math.max(1, count);
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public int radius() {
        return CircleTrussGeometry.clampRadius(radius);
    }

    public int centerOffX() {
        return centerOffX;
    }

    public int centerOffZ() {
        return centerOffZ;
    }

    public int index() {
        return index;
    }

    public int count() {
        return Math.max(1, count);
    }

    public boolean bound() {
        return centerOffX != 0 || centerOffZ != 0 || count > 1;
    }

    /** Forge uses this so the overhanging curve is not culled. */
    public AABB getRenderBoundingBox() {
        return new AABB(getBlockPos()).inflate(2.0);
    }

    @Override
    public void write(CompoundTag tag) {
        tag.putInt("Radius", radius);
        tag.putInt("CenterOffX", centerOffX);
        tag.putInt("CenterOffZ", centerOffZ);
        tag.putInt("Index", index);
        tag.putInt("Count", count);
    }

    @Override
    public void read(CompoundTag tag) {
        radius = tag.getInt("Radius");
        centerOffX = tag.getInt("CenterOffX");
        centerOffZ = tag.getInt("CenterOffZ");
        index = tag.getInt("Index");
        count = tag.getInt("Count");
    }
}
