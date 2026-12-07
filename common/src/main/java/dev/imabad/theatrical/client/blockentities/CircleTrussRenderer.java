package dev.imabad.theatrical.client.blockentities;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.imabad.theatrical.blockentities.rigging.CircleTrussBlockEntity;
import dev.imabad.theatrical.blocks.rigging.CircleTrussBlock;
import dev.imabad.theatrical.blocks.rigging.CircleTrussGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

public class CircleTrussRenderer implements BlockEntityRenderer<CircleTrussBlockEntity> {

    private static final ResourceLocation TRUSS_TEXTURE = new ResourceLocation("theatrical", "block/truss");

    public CircleTrussRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(CircleTrussBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        TextureAtlasSprite sprite = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(TRUSS_TEXTURE);
        VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS));

        int radius = be.radius();
        int count = be.count();
        double slice = (Math.PI * 2.0) / count;
        double angle0 = slice * be.index();
        double angle1 = slice * (be.index() + 1);

        float cx = be.centerOffX() + 0.5f;
        float cy = 0.5f;
        float cz = be.centerOffZ() + 0.5f;
        if (!be.bound()) {
            int segment = 0;
            if (be.getBlockState().hasProperty(CircleTrussBlock.SEGMENT)) {
                segment = be.getBlockState().getValue(CircleTrussBlock.SEGMENT);
            }
            // Unbound piece: treat this cell as sitting on a default ring, centre inward.
            double radial = (segment * Math.PI / 4.0) + Math.PI;
            count = CircleTrussGeometry.pieceCount(radius);
            slice = (Math.PI * 2.0) / count;
            int index = Math.floorMod(segment * (count / CircleTrussGeometry.SEGMENTS), count);
            angle0 = slice * index;
            angle1 = slice * (index + 1);
            cx = (float) (0.5 + radius * Math.cos(radial));
            cz = (float) (0.5 + radius * Math.sin(radial));
        }

        CircleTrussMesh.render(poseStack, consumer, sprite, cx, cy, cz, radius, angle0, angle1,
                packedLight, packedOverlay);
    }

    @Override
    public boolean shouldRenderOffScreen(CircleTrussBlockEntity blockEntity) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
