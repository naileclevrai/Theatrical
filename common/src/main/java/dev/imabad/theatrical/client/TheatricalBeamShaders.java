package dev.imabad.theatrical.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.imabad.theatrical.compat.ModCompat;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

public final class TheatricalBeamShaders {

    public static ShaderInstance beamRaymarchShader;

    public static final ResourceLocation OPEN_BEAM_TEXTURE =
            new ResourceLocation("theatrical", "textures/beam/open.png");

    private static final Map<ResourceLocation, RenderType> RAYMARCH_TYPE_CACHE = new HashMap<>();

    public static final RenderStateShard.ShaderStateShard RAYMARCH_SHADER_STATE =
            new RenderStateShard.ShaderStateShard(() -> beamRaymarchShader);

    public static final RenderStateShard.TransparencyStateShard ADDITIVE_TRANSPARENCY =
            new RenderStateShard.TransparencyStateShard("theatrical_additive", () -> {
                RenderSystem.enableBlend();
                RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            }, () -> {
                RenderSystem.disableBlend();
                RenderSystem.defaultBlendFunc();
            });

    /** ONE/ONE: the raymarch shader outputs final light energy, alpha is ignored. */
    public static final RenderStateShard.TransparencyStateShard PURE_ADDITIVE_TRANSPARENCY =
            new RenderStateShard.TransparencyStateShard("theatrical_pure_additive", () -> {
                RenderSystem.enableBlend();
                RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
            }, () -> {
                RenderSystem.disableBlend();
                RenderSystem.defaultBlendFunc();
            });

    private TheatricalBeamShaders() {
    }

    public static boolean canUseRaymarch() {
        return beamRaymarchShader != null && !IrisCompat.isShadersActive();
    }

    public static RenderType getRaymarchRenderType(ResourceLocation texture) {
        return RAYMARCH_TYPE_CACHE.computeIfAbsent(texture, tex -> {
            // Proxy quads are wound inward + culling enabled: exactly one face per
            // ray (the exit face), so the volume is marched once, even with the
            // camera inside the beam.
            RenderType.CompositeState state = RenderType.CompositeState.builder()
                    .setShaderState(RAYMARCH_SHADER_STATE)
                    .setTextureState(new RenderStateShard.TextureStateShard(tex, false, false))
                    .setTransparencyState(PURE_ADDITIVE_TRANSPARENCY)
                    .setDepthTestState(RenderStateShard.NO_DEPTH_TEST)
                    .setCullState(RenderStateShard.CULL)
                    .setLightmapState(RenderStateShard.NO_LIGHTMAP)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .createCompositeState(false);

            return RenderType.create("theatrical_beam_raymarch", DefaultVertexFormat.POSITION_COLOR_TEX,
                    VertexFormat.Mode.QUADS, 256, false, true, state);
        });
    }
}
