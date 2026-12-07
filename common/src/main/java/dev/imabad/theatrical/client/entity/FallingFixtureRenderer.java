package dev.imabad.theatrical.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.imabad.theatrical.api.Fixture;
import dev.imabad.theatrical.blocks.HangableBlock;
import dev.imabad.theatrical.client.LazyRenderers;
import dev.imabad.theatrical.entities.FallingFixtureEntity;
import dev.imabad.theatrical.util.FixtureResolve;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class FallingFixtureRenderer extends EntityRenderer<FallingFixtureEntity> {

    public FallingFixtureRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(FallingFixtureEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        BlockState state = entity.getBlockState();
        if (state.isAir()) {
            return;
        }

        Fixture fixture = FixtureResolve.fromId(entity.level(), entity.getFixtureId());
        if (fixture == null) {
            return;
        }

        boolean isFlipped = state.getValue(HangableBlock.HANGING)
                && state.getValue(HangableBlock.HANG_DIRECTION) == Direction.UP;

        LazyRenderers.addLazyRender(new LazyRenderers.LazyRenderer() {
            @Override
            public void render(MultiBufferSource.BufferSource buffers, PoseStack stack, Camera camera, float pt) {
                double x = Mth.lerp(pt, entity.xOld, entity.getX());
                double y = Mth.lerp(pt, entity.yOld, entity.getY());
                double z = Mth.lerp(pt, entity.zOld, entity.getZ());
                Vec3 cam = camera.getPosition();

                stack.pushPose();
                stack.translate(x - cam.x, y - cam.y, z - cam.z);
                stack.translate(0.0, 0.125, 0.0);
                stack.mulPose(Axis.YP.rotationDegrees(-entity.getYRot()));
                stack.mulPose(Axis.XP.rotationDegrees(entity.getXRot()));
                stack.mulPose(Axis.ZP.rotationDegrees(entity.getRoll(pt)));

                BlockPos lightPos = BlockPos.containing(x, y, z);
                int light = LevelRenderer.getLightColor(entity.level(), state, lightPos);
                VertexConsumer vertexConsumer = buffers.getBuffer(RenderType.cutout());
                FallingFixtureVisualRenderer.render(
                        entity.getFixtureId(),
                        fixture,
                        state,
                        entity.getPan(),
                        entity.getTilt(),
                        0f,
                        0f,
                        0f,
                        isFlipped,
                        stack,
                        vertexConsumer,
                        light,
                        OverlayTexture.NO_OVERLAY
                );
                stack.popPose();
            }

            @Override
            public Vec3 getPos(float pt) {
                return new Vec3(
                        Mth.lerp(pt, entity.xOld, entity.getX()),
                        Mth.lerp(pt, entity.yOld, entity.getY()),
                        Mth.lerp(pt, entity.zOld, entity.getZ())
                );
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(FallingFixtureEntity entity) {
        return new ResourceLocation("minecraft", "textures/misc/white.png");
    }
}
