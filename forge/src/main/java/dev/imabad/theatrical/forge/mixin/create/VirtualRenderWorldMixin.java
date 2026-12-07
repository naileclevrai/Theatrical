package dev.imabad.theatrical.forge.mixin.create;

import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Map;

@Mixin(value = VirtualRenderWorld.class, remap = false)
public class VirtualRenderWorldMixin {

    @Redirect(
            method = "m_46747_(Lnet/minecraft/core/BlockPos;)V",
            at = @At(value = "INVOKE", target = "Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;"),
            remap = false
    )
    private Object theatrical$removeBlockEntityWithCleanup(Map<?, ?> map, Object key) {
        Object removed = map.remove(key);
        if (removed instanceof BlockEntity be) {
            be.setRemoved();
        }
        return removed;
    }
}
