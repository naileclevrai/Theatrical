package dev.imabad.theatrical.forge.compat.create;

import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.ContraptionHandlerClient;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import dev.imabad.theatrical.blockentities.light.BaseDMXConsumerLightBlockEntity;
import dev.imabad.theatrical.blockentities.light.BaseLightBlockEntity;
import dev.imabad.theatrical.blockentities.light.LightCollisionContext;
import dev.imabad.theatrical.mixin.ClipContextAccessor;
import dev.imabad.theatrical.networks.TheatricalNetworkData;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class DXMConsumerMovementBehaviour implements MovementBehaviour {

    @Override
    public boolean isActive(MovementContext context) {
        return true;
    }

    @Override
    public boolean mustTickWhileDisabled() {
        return true;
    }

    @Override
    public void startMoving(MovementContext context) {
        setupConsumer(context);
    }

    private void setupConsumer(MovementContext context) {
        if (context.world.isClientSide()) {
            return;
        }
        if (context.temporaryData instanceof DMXConsumerInContraption existing) {
            existing.updateContraption(context.contraption);
            ensureConsumerRegistered(existing);
            return;
        }
        DMXConsumerInContraption dmxConsumerInContraption = new DMXConsumerInContraption(
                context.blockEntityData,
                context.localPos,
                context.contraption
        );
        if (ensureConsumerRegistered(dmxConsumerInContraption)) {
            context.temporaryData = dmxConsumerInContraption;
        }
    }

    private boolean ensureConsumerRegistered(DMXConsumerInContraption consumer) {
        var network = TheatricalNetworkData.getInstance().getNetwork(consumer.getNetworkId());
        if (network == null) {
            return false;
        }
        if (!network.dmx().hasConsumer(consumer)) {
            network.dmx().addConsumer(consumer);
        }
        return true;
    }

    private void removeConsumerFromNetwork(DMXConsumerInContraption consumer) {
        var network = TheatricalNetworkData.getInstance().getNetwork(consumer.getNetworkId());
        if (network != null) {
            network.dmx().removeConsumer(consumer);
        }
    }

    private void persistConsumerData(MovementContext context, DMXConsumerInContraption consumer) {
        consumer.syncToBlockEntityData(context.blockEntityData);
        if (consumer.getLastData() != null) {
            context.blockEntityData.putByteArray("last_data", consumer.getLastData());
        }
    }

    private boolean isContraptionStillAssembled(MovementContext context) {
        return context.contraption != null
                && context.contraption.entity != null
                && context.contraption.entity.isAlive()
                && !context.contraption.entity.isRemoved();
    }

    @Override
    public void stopMoving(MovementContext context) {
        MovementBehaviour.super.stopMoving(context);
        if (context.world.isClientSide()) {
            return;
        }
        if (context.temporaryData instanceof DMXConsumerInContraption dmxConsumerInContraption) {
            persistConsumerData(context, dmxConsumerInContraption);
            if (isContraptionStillAssembled(context)) {
                return;
            }
            removeConsumerFromNetwork(dmxConsumerInContraption);
            context.temporaryData = null;
        }
    }

    @Override
    public void tick(MovementContext context) {
        MovementBehaviour.super.tick(context);
        if (!context.world.isClientSide()) {
            setupConsumer(context);
            if (context.temporaryData instanceof DMXConsumerInContraption consumer
                    && consumer.getLastData() != null) {
                context.blockEntityData.putByteArray("last_data", consumer.getLastData());
            }
            return;
        }
        tickClient(context);
    }

    private void tickClient(MovementContext context) {
        Vec3 traceOrigin = resolveTraceOrigin(context);
        if (traceOrigin == null) {
            return;
        }

        BlockEntity blockEntityClientSide = context.contraption.getBlockEntityClientSide(context.localPos);
        if (blockEntityClientSide instanceof BaseDMXConsumerLightBlockEntity dmxBe
                && context.blockEntityData.contains("last_data")) {
            dmxBe.consume(context.blockEntityData.getByteArray("last_data"), true);
        }
        if (blockEntityClientSide instanceof BaseLightBlockEntity lightBlockEntity) {
            BaseLightBlockEntity.tickInContraption(
                    context.contraption.getContraptionWorld(),
                    lightBlockEntity,
                    traceOrigin,
                    (from, to, level, be) -> rayTraceLight(context, be, from, to));
        }
    }

    private static Vec3 resolveTraceOrigin(MovementContext context) {
        if (context.position != null) {
            return context.position;
        }
        if (context.contraption.entity != null) {
            return context.contraption.entity.toGlobalVector(VecHelper.getCenterOf(context.localPos), 1);
        }
        return null;
    }

    private static BlockHitResult rayTraceLight(MovementContext context, BaseLightBlockEntity be, Vec3 from, Vec3 to) {
        AbstractContraptionEntity entity = context.contraption.entity;
        Level worldLevel = entity != null ? entity.level() : null;

        if (worldLevel != null) {
            ClipContext clipContext = new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null);
            ((ClipContextAccessor) clipContext).setCollisionContext(new LightCollisionContext(be.getBlockPos()));
            BlockHitResult worldHit = worldLevel.clip(clipContext);
            if (worldHit.getType() != HitResult.Type.MISS) {
                return worldHit;
            }
        }

        if (entity instanceof CarriageContraptionEntity carriageContraption
                && carriageContraption.getCarriage() != null
                && carriageContraption.getCarriage().train != null) {
            for (Carriage carriage : carriageContraption.getCarriage().train.carriages) {
                CarriageContraptionEntity contraptionEntity = carriage.anyAvailableEntity();
                if (contraptionEntity == null) {
                    continue;
                }
                BlockHitResult hit = traceContraptionBlocks(from, to, contraptionEntity);
                if (hit != null) {
                    return hit;
                }
            }
        } else if (entity != null) {
            BlockHitResult hit = traceContraptionBlocks(from, to, entity);
            if (hit != null) {
                return hit;
            }
        }

        return BlockHitResult.miss(to, Direction.UP, BlockPos.containing(to));
    }

    private static BlockHitResult traceContraptionBlocks(Vec3 from, Vec3 to, AbstractContraptionEntity entity) {
        BlockHitResult contraptionHit = ContraptionHandlerClient.rayTraceContraption(from, to, entity);
        if (contraptionHit == null) {
            return null;
        }
        Vec3 globalVector = entity.toGlobalVector(contraptionHit.getLocation(), 1);
        BlockPos globalBlockPos = BlockPos.containing(
                entity.toGlobalVector(VecHelper.getCenterOf(contraptionHit.getBlockPos()), 1));
        return new BlockHitResult(globalVector, contraptionHit.getDirection(), globalBlockPos, contraptionHit.isInside());
    }
}
