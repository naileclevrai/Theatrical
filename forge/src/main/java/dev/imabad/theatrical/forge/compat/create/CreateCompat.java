package dev.imabad.theatrical.forge.compat.create;

import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.ContraptionHandler;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import dev.imabad.theatrical.api.Hangable;
import dev.imabad.theatrical.api.Support;
import dev.imabad.theatrical.blockentities.light.BaseDMXConsumerLightBlockEntity;
import dev.imabad.theatrical.blocks.light.BaseLightBlock;
import dev.imabad.theatrical.net.compat.create.SendBEDataToContraption;
import dev.imabad.theatrical.networks.TheatricalNetworkData;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.apache.commons.lang3.tuple.MutablePair;

import java.lang.ref.WeakReference;
import java.util.Map;

public class CreateCompat {

    public static void init(){
        MinecraftForge.EVENT_BUS.register(CreateCompat.class);
        MovementBehaviour.REGISTRY.registerProvider(blockType -> {
            if(blockType instanceof BaseLightBlock){
                return new DXMConsumerMovementBehaviour();
            }
            return null;
        });
        BlockMovementChecks.registerAttachedCheck((offsetState, world, offsetPos, oppositeDirection) -> {
            if(offsetState.getBlock() instanceof Hangable ){
                return BlockMovementChecks.CheckResult.SUCCESS;
            }
            BlockPos potentialSupportPos = offsetPos.relative(oppositeDirection);
            BlockState potentialSupport = world.getBlockState(potentialSupportPos);
            if(potentialSupport.getBlock() instanceof Support support){
                return BlockMovementChecks.CheckResult.of(support.isAttachedTo(world, potentialSupportPos,
                        potentialSupport, oppositeDirection.getOpposite()));
            }
            return BlockMovementChecks.CheckResult.PASS;
        });
        BlockMovementChecks.registerBrittleCheck(state -> {
            if(state.getBlock() instanceof BaseLightBlock){
                return BlockMovementChecks.CheckResult.FAIL;
            }
            return BlockMovementChecks.CheckResult.PASS;
        });
    }

    @SubscribeEvent
    public static void onContraptionEntityLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        if (!(event.getEntity() instanceof AbstractContraptionEntity contraptionEntity)) {
            return;
        }
        if (contraptionEntity.getContraption() == null) {
            return;
        }
        for (MutablePair<?, MovementContext> pair : contraptionEntity.getContraption().getActors()) {
            if (pair.getRight().temporaryData instanceof DMXConsumerInContraption consumer) {
                var network = TheatricalNetworkData.getInstance().getNetwork(consumer.getNetworkId());
                if (network != null) {
                    network.dmx().removeConsumer(consumer);
                }
                pair.getRight().temporaryData = null;
            }
        }
    }

    public static void handleBEDataForContraption(SendBEDataToContraption packet) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        Map<Integer, WeakReference<AbstractContraptionEntity>> integerWeakReferenceMap = ContraptionHandler.loadedContraptions.get(level);
        if(integerWeakReferenceMap == null || !integerWeakReferenceMap.containsKey(packet.getEntityId())) return;
        AbstractContraptionEntity abstractContraptionEntity = integerWeakReferenceMap.get(packet.getEntityId()).get();
        if(abstractContraptionEntity != null) {
            BlockEntity blockEntityClientSide = abstractContraptionEntity
                    .getContraption().getBlockEntityClientSide(packet.getPosInContraption());
            if(blockEntityClientSide instanceof BaseDMXConsumerLightBlockEntity be){
                be.consume(packet.getDmxData(), true);
            }
        }
    }

}
