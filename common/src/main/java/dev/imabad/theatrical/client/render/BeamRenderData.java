package dev.imabad.theatrical.client.render;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public record BeamRenderData(
        BlockPos fixturePos,
        Vec3 origin,
        Vec3 beamDir,
        Vec3 axisU,
        Vec3 axisV,
        float scanLen,
        float tanHalfAngle,
        int color,
        float intensity,
        ResourceLocation goboTexture,
        float baseRadius
) {
}
