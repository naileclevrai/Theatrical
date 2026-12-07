package dev.imabad.theatrical.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;

public class TheatricalRenderTypes {

    public static final RenderType FADER = RenderType.create("TheatricalFader",
            DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 256, false, true,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer::getPositionColorShader))
                    .createCompositeState(false));

    /**
     * Lightning blend + color-only write. LEQUAL depth so a single billboard
     * does not stack as multiple visible shards under Iris/Oculus.
     */
    public static final RenderType BEAM = RenderType.create(
            "TheatricalBeam",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            256,
            false,
            true,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer::getPositionColorShader))
                    .setTransparencyState(RenderStateShard.LIGHTNING_TRANSPARENCY)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .createCompositeState(false)
    );

    public static boolean isShaderPackActive() {
        try {
            Class<?> irisApi = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object instance = irisApi.getMethod("getInstance").invoke(null);
            return (Boolean) irisApi.getMethod("isShaderPackInUse").invoke(instance);
        } catch (Exception ignored) {
        }
        try {
            Class<?> irisApi = Class.forName("net.coderbot.iris.api.v0.IrisApi");
            Object instance = irisApi.getMethod("getInstance").invoke(null);
            return (Boolean) irisApi.getMethod("isShaderPackInUse").invoke(instance);
        } catch (Exception ignored) {
            return false;
        }
    }
}
