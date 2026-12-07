package dev.imabad.theatrical.entities;

import dev.imabad.theatrical.api.dmx.DMXConsumer;
import dev.imabad.theatrical.blocks.HangableBlock;
import dev.imabad.theatrical.blocks.light.BaseLightBlock;
import dev.architectury.extensions.network.EntitySpawnExtension;
import dev.architectury.networking.NetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Physics proxy for a rigged fixture that lost its {@link dev.imabad.theatrical.api.Support}.
 * Preserves block state and block-entity NBT until the fixture lands.
 */
public class FallingFixtureEntity extends Entity implements EntitySpawnExtension {

    private static final int MIN_FALL_TICKS = 12;
    private static final double GRAVITY = 0.045;

    private static final EntityDataAccessor<BlockState> DATA_BLOCK_STATE =
            SynchedEntityData.defineId(FallingFixtureEntity.class, EntityDataSerializers.BLOCK_STATE);

    private CompoundTag blockEntityData = new CompoundTag();
    private ResourceLocation fixtureId = new ResourceLocation("theatrical", "moving_light");
    private float roll;
    private float rollSpeed;
    private float pitchSpeed;
    private int fallTicks;

    public FallingFixtureEntity(EntityType<? extends FallingFixtureEntity> type, Level level) {
        super(type, level);
        this.noPhysics = false;
        this.blocksBuilding = false;
    }

    public static FallingFixtureEntity spawnFromBlock(ServerLevel level, BlockPos pos, BlockState state, BlockEntity blockEntity) {
        FallingFixtureEntity entity = new FallingFixtureEntity(Entities.FALLING_FIXTURE.get(), level);
        entity.setPos(pos.getX() + 0.5, pos.getY() + 0.35, pos.getZ() + 0.5);
        entity.setBlockState(state);
        if (blockEntity != null) {
            CompoundTag tag = blockEntity.saveWithFullMetadata();
            tag.remove("x");
            tag.remove("y");
            tag.remove("z");
            entity.blockEntityData = tag;
            if (blockEntity instanceof DMXConsumer dmxConsumer) {
                entity.fixtureId = dmxConsumer.getFixtureId();
            }
        }
        entity.setYRot(state.getValue(HangableBlock.FACING).toYRot());
        entity.roll = level.random.nextFloat() * 360f;
        entity.rollSpeed = (level.random.nextFloat() - 0.5f) * 22f;
        entity.pitchSpeed = (level.random.nextFloat() - 0.5f) * 14f;
        entity.setDeltaMovement(
                (level.random.nextDouble() - 0.5) * 0.06,
                -0.02,
                (level.random.nextDouble() - 0.5) * 0.06
        );
        return entity;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_BLOCK_STATE, Blocks.AIR.defaultBlockState());
    }

    public BlockState getBlockState() {
        return this.entityData.get(DATA_BLOCK_STATE);
    }

    public void setBlockState(BlockState state) {
        this.entityData.set(DATA_BLOCK_STATE, state);
    }

    public ResourceLocation getFixtureId() {
        return fixtureId;
    }

    public int getPan() {
        return blockEntityData.getInt("pan");
    }

    public int getTilt() {
        return blockEntityData.getInt("tilt");
    }

    public float getRoll() {
        return roll;
    }

    public float getRoll(float partialTick) {
        return roll + rollSpeed * partialTick;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.getBlockState().isAir()) {
            this.discard();
            return;
        }

        fallTicks++;
        roll += rollSpeed;
        setXRot(getXRot() + pitchSpeed);

        if (!this.level().isClientSide) {
            Vec3 motion = this.getDeltaMovement();
            motion = motion.add(0.0, -GRAVITY, 0.0);
            this.setDeltaMovement(motion.multiply(0.99, 0.99, 0.99));

            this.move(MoverType.SELF, this.getDeltaMovement());

            if (fallTicks >= MIN_FALL_TICKS && this.verticalCollision) {
                landAsBlock();
                return;
            }

            if (fallTicks > 20 * 30) {
                landAsBlock();
            }
        }
    }

    private void landAsBlock() {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            this.discard();
            return;
        }

        BlockState landedState = getBlockState()
                .setValue(HangableBlock.HANGING, false)
                .setValue(HangableBlock.BROKEN, true);

        CompoundTag placementData = blockEntityData.copy();
        applyFallDamageToData(placementData);

        BlockPos tryPos = this.blockPosition();
        for (int i = 0; i < 8 && tryPos.getY() >= serverLevel.getMinBuildHeight(); i++, tryPos = tryPos.below()) {
            if (!serverLevel.isEmptyBlock(tryPos)) {
                continue;
            }
            if (!landedState.canSurvive(serverLevel, tryPos)) {
                continue;
            }
            serverLevel.setBlock(tryPos, landedState, 3);
            BlockEntity placed = serverLevel.getBlockEntity(tryPos);
            if (placed != null && !placementData.isEmpty()) {
                placed.load(placementData);
                placed.setChanged();
            }
            serverLevel.playSound(null, tryPos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.35f, 1.1f);
            this.discard();
            return;
        }

        if (getBlockState().getBlock() instanceof BaseLightBlock lightBlock) {
            net.minecraft.world.level.block.Block.popResource(serverLevel, this.blockPosition(), new net.minecraft.world.item.ItemStack(lightBlock));
        }
        this.discard();
    }

    private void applyFallDamageToData(CompoundTag data) {
        if (data.isEmpty()) {
            return;
        }
        data.putInt("intensity", 0);
        data.putInt("prevIntensity", 0);
        data.putInt("red", 0);
        data.putInt("green", 0);
        data.putInt("blue", 0);
        data.putInt("prevRed", 0);
        data.putInt("prevGreen", 0);
        data.putInt("prevBlue", 0);
        if (data.contains("pan")) {
            data.putInt("pan", data.getInt("pan") + this.level().random.nextInt(40) - 20);
        }
        if (data.contains("tilt")) {
            data.putInt("tilt", Mth.clamp(data.getInt("tilt") + this.level().random.nextInt(60) - 30, -225, 45));
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("BlockState")) {
            setBlockState(NbtUtils.readBlockState(this.level().holderLookup(Registries.BLOCK), tag.getCompound("BlockState")));
        }
        if (tag.contains("BlockEntity")) {
            blockEntityData = tag.getCompound("BlockEntity");
        }
        if (tag.contains("FixtureId")) {
            fixtureId = new ResourceLocation(tag.getString("FixtureId"));
        }
        roll = tag.getFloat("Roll");
        rollSpeed = tag.getFloat("RollSpeed");
        pitchSpeed = tag.getFloat("PitchSpeed");
        fallTicks = tag.getInt("FallTicks");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("BlockState", NbtUtils.writeBlockState(getBlockState()));
        if (!blockEntityData.isEmpty()) {
            tag.put("BlockEntity", blockEntityData.copy());
        }
        tag.putString("FixtureId", fixtureId.toString());
        tag.putFloat("Roll", roll);
        tag.putFloat("RollSpeed", rollSpeed);
        tag.putFloat("PitchSpeed", pitchSpeed);
        tag.putInt("FallTicks", fallTicks);
    }

    @Override
    public void saveAdditionalSpawnData(FriendlyByteBuf buf) {
        buf.writeNbt(NbtUtils.writeBlockState(getBlockState()));
        buf.writeResourceLocation(fixtureId);
        buf.writeNbt(blockEntityData.isEmpty() ? new CompoundTag() : blockEntityData);
    }

    @Override
    public void loadAdditionalSpawnData(FriendlyByteBuf buf) {
        CompoundTag stateTag = buf.readNbt();
        if (stateTag != null) {
            setBlockState(NbtUtils.readBlockState(this.level().holderLookup(Registries.BLOCK), stateTag));
        }
        fixtureId = buf.readResourceLocation();
        CompoundTag entityTag = buf.readNbt();
        if (entityTag != null) {
            blockEntityData = entityTag;
        }
        roll = this.level().random.nextFloat() * 360f;
        rollSpeed = (this.level().random.nextFloat() - 0.5f) * 22f;
        pitchSpeed = (this.level().random.nextFloat() - 0.5f) * 14f;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkManager.createAddEntityPacket(this);
    }
}
