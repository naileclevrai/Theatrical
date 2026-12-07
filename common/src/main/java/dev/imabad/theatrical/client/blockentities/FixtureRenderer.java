package dev.imabad.theatrical.client.blockentities;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.imabad.theatrical.blockentities.light.BaseLightBlockEntity;
import dev.imabad.theatrical.blocks.HangableBlock;
import dev.imabad.theatrical.blocks.light.MovingLightBlock;
import dev.imabad.theatrical.client.LazyRenderers;
import dev.imabad.theatrical.client.TheatricalBeamShaders;
import dev.imabad.theatrical.client.TheatricalRenderTypes;
import dev.imabad.theatrical.client.render.BeamRenderData;
import dev.imabad.theatrical.client.render.raymarch.RaymarchBeamRenderer;
import dev.imabad.theatrical.config.TheatricalConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

public abstract class FixtureRenderer<T extends BaseLightBlockEntity> implements BlockEntityRenderer<T> {
    private final Double beamOpacity = TheatricalConfig.INSTANCE.CLIENT.beamOpacity;

    public FixtureRenderer(BlockEntityRendererProvider.Context context) {
    }
    @Override
    public void render(T blockEntity, float partialTick, PoseStack poseStack, MultiBufferSource multiBufferSource, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        VertexConsumer vertexConsumer = multiBufferSource.getBuffer(RenderType.cutout());
        BlockState blockState = blockEntity.getBlockState();
        boolean isFlipped = blockEntity.isUpsideDown();
        boolean isHanging = ((HangableBlock) blockState.getBlock()).isHanging(blockEntity.getLevel(), blockEntity.getBlockPos());
        Direction facing = blockState.getValue(MovingLightBlock.FACING);
        renderModel(blockEntity, poseStack, vertexConsumer, facing, partialTick, isFlipped, blockState, isHanging, packedLight, packedOverlay);
        beforeRenderBeam(blockEntity, poseStack, vertexConsumer, multiBufferSource, facing, partialTick, isFlipped, blockState, isHanging, packedLight, packedOverlay);
        if(shouldRenderBeam(blockEntity)){
            float intensity = blockEntity.getIntensity();
            int color = blockEntity.getColour();
            if (color != 0 && TheatricalConfig.INSTANCE.CLIENT.volumetricRaymarch
                    && TheatricalBeamShaders.canUseRaymarch()) {
                submitRaymarchBeam(blockEntity, facing, partialTick, isFlipped, blockState, isHanging, color, intensity);
            } else if (color != 0) {
                LazyRenderers.addLazyRender(new LazyRenderers.LazyRenderer() {
                    @Override
                    public void render(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, Camera camera, float partialTick) {
                        poseStack.pushPose();
                        Vec3 offset = Vec3.atLowerCornerOf(blockEntity.getBlockPos()).subtract(camera.getPosition());
                        poseStack.translate(offset.x, offset.y, offset.z);
                        preparePoseStack(blockEntity, poseStack, facing, partialTick, isFlipped, blockState, isHanging);
                        VertexConsumer beamConsumer = bufferSource.getBuffer(TheatricalRenderTypes.BEAM);
                        poseStack.translate(blockEntity.getFixture().getBeamStartPosition()[0], blockEntity.getFixture().getBeamStartPosition()[1], blockEntity.getFixture().getBeamStartPosition()[2]);
                        renderLightBeam(beamConsumer, poseStack, blockEntity, partialTick, (float) ((intensity * beamOpacity) / 255f), blockEntity.getFixture().getBeamWidth(), (float) blockEntity.getDistance(), color);
                        poseStack.popPose();
                    }

                    @Override
                    public Vec3 getPos(float partialTick) {
                        return blockEntity.getBlockPos().getCenter();
                    }
                });
            }
        }
        poseStack.popPose();
    }

    private void submitRaymarchBeam(T blockEntity, Direction facing, float partialTick, boolean isFlipped,
                                    BlockState blockState, boolean isHanging, int color, float intensity) {
        PoseStack localStack = new PoseStack();
        preparePoseStack(blockEntity, localStack, facing, partialTick, isFlipped, blockState, isHanging);
        float[] beamStart = blockEntity.getFixture().getBeamStartPosition();
        localStack.translate(beamStart[0], beamStart[1], beamStart[2]);

        Matrix4f headMatrix = localStack.last().pose();
        Vec3 origin = new Vec3(headMatrix.m30(), headMatrix.m31(), headMatrix.m32());
        Vec3 axisU = new Vec3(headMatrix.m00(), headMatrix.m01(), headMatrix.m02()).normalize();
        Vec3 axisV = new Vec3(headMatrix.m10(), headMatrix.m11(), headMatrix.m12()).normalize();
        Vec3 beamDir = new Vec3(-headMatrix.m20(), -headMatrix.m21(), -headMatrix.m22()).normalize();

        float beamWidth = Math.max(0.01f, blockEntity.getFixture().getBeamWidth());
        float length = (float) blockEntity.getDistance() + 0.5f;
        float endMultiplier = 1f + blockEntity.getFocus() * length * 0.03f;
        float endRadius = beamWidth * endMultiplier;
        float tanHalfAngle = length > 0.001f ? (endRadius - beamWidth) / length : 0.05f;
        tanHalfAngle = Math.max(0.01f, tanHalfAngle);

        float intensity01 = Math.min(1f, (intensity * beamOpacity.floatValue()) / 255f);

        RaymarchBeamRenderer.submit(new BeamRenderData(
                blockEntity.getBlockPos(),
                origin,
                beamDir,
                axisU,
                axisV,
                length,
                tanHalfAngle,
                color,
                intensity01,
                TheatricalBeamShaders.OPEN_BEAM_TEXTURE,
                beamWidth
        ));
    }

    public abstract void renderModel(T blockEntity, PoseStack poseStack, VertexConsumer vertexConsumer, Direction facing, float partialTicks, boolean isFlipped, BlockState blockState, boolean isHanging, int packedLight, int packedOverlay);

    public abstract void preparePoseStack(T blockEntity, PoseStack poseStack, Direction facing, float partialTicks, boolean isFlipped, BlockState blockState, boolean isHanging);

    public void beforeRenderBeam(T blockEntity, PoseStack poseStack, VertexConsumer vertexConsumer,
                                 MultiBufferSource multiBufferSource, Direction facing, float partialTicks,
                                 boolean isFlipped, BlockState blockstate, boolean isHanging, int packedLight,
                                 int packedOverlay) {}

    public boolean shouldRenderBeam(T blockEntity){
        return blockEntity.getIntensity() > 0 && blockEntity.getFixture().hasBeam();
    }

    protected void minecraftRenderModel(PoseStack poseStack, VertexConsumer vertexConsumer, BlockState blockState, BakedModel model, int packedLight, int packedOverlay){
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(poseStack.last(), vertexConsumer, blockState, model, 1, 1, 1, packedLight, packedOverlay);
    }

    protected void renderLightBeam(VertexConsumer builder, PoseStack stack, T tileEntityFixture, float partialTicks, float alpha, float beamSize, float length, int color) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        int a = (int) (alpha * 255);
        Matrix4f m = stack.last().pose();
        Matrix3f normal = stack.last().normal();
        length += 0.5f;
        float endMultiplier = 1 + tileEntityFixture.getFocus()*length*0.03f;


        addVertex(builder, m, normal, r, g, b, 0, beamSize * endMultiplier, beamSize * endMultiplier, -length);
        addVertex(builder, m, normal, r, g, b, a,  beamSize, beamSize, 0);
        addVertex(builder, m, normal, r, g, b, a, beamSize, -beamSize, 0);
        addVertex(builder, m, normal, r, g, b, 0,beamSize * endMultiplier, -beamSize * endMultiplier, -length);

        addVertex(builder, m, normal, r, g, b, 0, -beamSize * endMultiplier, -beamSize * endMultiplier, -length);
        addVertex(builder, m, normal, r, g, b, a, -beamSize, -beamSize, 0);
        addVertex(builder, m, normal, r, g, b, a, -beamSize, beamSize, 0);
        addVertex(builder, m, normal, r, g, b, 0, -beamSize * endMultiplier, beamSize * endMultiplier, -length);

        addVertex(builder, m, normal, r, g, b, 0, -beamSize * endMultiplier, beamSize * endMultiplier, -length);
        addVertex(builder, m, normal, r, g, b, a, -beamSize, beamSize, 0);
        addVertex(builder, m, normal, r, g, b, a, beamSize, beamSize, 0);
        addVertex(builder, m, normal, r, g, b, 0, beamSize * endMultiplier, beamSize * endMultiplier, -length);

        addVertex(builder, m, normal, r, g, b, 0, beamSize * endMultiplier, -beamSize * endMultiplier, -length);
        addVertex(builder, m, normal, r, g, b, a, beamSize, -beamSize, 0);
        addVertex(builder, m, normal, r, g, b, a, -beamSize, -beamSize, 0);
        addVertex(builder, m, normal, r, g, b, 0, -beamSize * endMultiplier, -beamSize * endMultiplier, -length);



    }

    protected void addVertex(VertexConsumer builder, Matrix4f matrix4f, Matrix3f matrix3f, int r, int g, int b, int a, float x, float y, float z) {
        builder.vertex(matrix4f, x, y, z).color(r, g, b, a).endVertex();
    }

    @Override
    public boolean shouldRenderOffScreen(T blockEntity) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return TheatricalConfig.INSTANCE.CLIENT.renderDistance;
    }

    @Override
    public boolean shouldRender(T blockEntity, Vec3 cameraPos) {
        return true;
    }
}
