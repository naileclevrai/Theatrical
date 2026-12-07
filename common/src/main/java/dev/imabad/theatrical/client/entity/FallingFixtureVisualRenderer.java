package dev.imabad.theatrical.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.imabad.theatrical.TheatricalExpectPlatform;
import dev.imabad.theatrical.api.Fixture;
import dev.imabad.theatrical.blocks.HangableBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Renders theatrical fixture baked models while a falling fixture entity is in flight. */
public final class FallingFixtureVisualRenderer {

    private static final Map<FixtureCacheKey, CachedModels> MODEL_CACHE = new ConcurrentHashMap<>();

    private record FixtureCacheKey(String namespace, String path) {
        static FixtureCacheKey of(ResourceLocation fixtureId) {
            return new FixtureCacheKey(fixtureId.getNamespace(), fixtureId.getPath());
        }
    }

    private record CachedModels(BakedModel staticModel, BakedModel panModel, BakedModel tiltModel) {}

    private FallingFixtureVisualRenderer() {}

    public static void render(
            ResourceLocation fixtureId,
            Fixture fixture,
            BlockState blockState,
            int pan,
            int tilt,
            float tumbleYaw,
            float tumblePitch,
            float tumbleRoll,
            boolean isFlipped,
            PoseStack poseStack,
            VertexConsumer vertexConsumer,
            int packedLight,
            int packedOverlay
    ) {
        CachedModels models = MODEL_CACHE.computeIfAbsent(FixtureCacheKey.of(fixtureId), key -> new CachedModels(
                TheatricalExpectPlatform.getBakedModel(fixture.getStaticModel()),
                fixture.hasPanModel() ? TheatricalExpectPlatform.getBakedModel(fixture.getPanModel()) : null,
                fixture.hasTiltModel() ? TheatricalExpectPlatform.getBakedModel(fixture.getTiltModel()) : null
        ));

        Direction facing = blockState.getValue(HangableBlock.FACING);
        boolean isHanging = blockState.getValue(HangableBlock.HANGING);

        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(tumbleYaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(tumblePitch));
        poseStack.mulPose(Axis.ZP.rotationDegrees(tumbleRoll));
        poseStack.translate(-0.5, 0.0, -0.5);

        poseStack.translate(0.5F, 0.0F, 0.5F);
        if (isHanging) {
            applyHangingPose(blockState, poseStack);
        }
        poseStack.mulPose(Axis.YP.rotationDegrees(facing.toYRot()));
        poseStack.translate(-0.5F, 0.0F, -0.5F);

        if (isHanging) {
            poseStack.translate(0, 0.19, 0);
            poseStack.translate(0, -0.08, 0);
        }

        if (isFlipped) {
            poseStack.translate(0.5F, 0.5F, 0.5F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(180));
            poseStack.translate(-0.5F, -0.5F, -0.5F);
        }

        renderModel(poseStack, vertexConsumer, blockState, models.staticModel(), packedLight, packedOverlay);

        if (models.panModel() != null) {
            float[] pans = fixture.getPanRotationPosition();
            poseStack.pushPose();
            poseStack.translate(pans[0], pans[1], pans[2]);
            poseStack.mulPose(Axis.YP.rotationDegrees(pan));
            poseStack.translate(-pans[0], -pans[1], -pans[2]);
            renderModel(poseStack, vertexConsumer, blockState, models.panModel(), packedLight, packedOverlay);
            poseStack.popPose();
        }

        if (models.tiltModel() != null) {
            float[] tilts = fixture.getTiltRotationPosition();
            poseStack.pushPose();
            poseStack.translate(tilts[0], tilts[1], tilts[2]);
            if (isFlipped) {
                poseStack.mulPose(Axis.XP.rotationDegrees(-180));
            } else {
                poseStack.mulPose(Axis.XP.rotationDegrees(180));
            }
            poseStack.mulPose(Axis.XP.rotationDegrees(tilt));
            poseStack.translate(-tilts[0], -tilts[1], -tilts[2]);
            renderModel(poseStack, vertexConsumer, blockState, models.tiltModel(), packedLight, packedOverlay);
            poseStack.popPose();
        }

        poseStack.popPose();
    }

    private static void applyHangingPose(BlockState blockState, PoseStack poseStack) {
        Direction hangDirection = blockState.getValue(HangableBlock.HANG_DIRECTION);
        poseStack.translate(0, 0.5, 0F);
        if (hangDirection.getAxis() != Direction.Axis.Y) {
            if (hangDirection.getAxis() == Direction.Axis.Z) {
                if (hangDirection == Direction.SOUTH) {
                    poseStack.mulPose(Axis.ZP.rotationDegrees(90));
                    poseStack.mulPose(Axis.XP.rotationDegrees(-90));
                } else {
                    poseStack.mulPose(Axis.ZP.rotationDegrees(90));
                    poseStack.mulPose(Axis.XP.rotationDegrees(90));
                }
            } else if (hangDirection == Direction.EAST) {
                poseStack.mulPose(Axis.ZN.rotationDegrees(-90));
            } else {
                poseStack.mulPose(Axis.ZN.rotationDegrees(90));
            }
        }
        poseStack.translate(0, -0.5, 0F);
    }

    private static void renderModel(
            PoseStack poseStack,
            VertexConsumer vertexConsumer,
            BlockState blockState,
            BakedModel model,
            int packedLight,
            int packedOverlay
    ) {
        if (model == null) {
            return;
        }
        Minecraft.getInstance().getBlockRenderer().getModelRenderer()
                .renderModel(poseStack.last(), vertexConsumer, blockState, model, 1, 1, 1, packedLight, packedOverlay);
    }

    public static VertexConsumer cutoutBuffer(com.mojang.blaze3d.vertex.PoseStack.Pose pose, net.minecraft.client.renderer.MultiBufferSource buffers) {
        return buffers.getBuffer(RenderType.cutout());
    }
}
