package dev.imabad.theatrical.fabric;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import dev.imabad.theatrical.TheatricalClient;
import dev.imabad.theatrical.api.Fixture;
import dev.imabad.theatrical.client.TheatricalBeamShaders;
import dev.imabad.theatrical.compat.ModCompat;
import dev.imabad.theatrical.fixtures.Fixtures;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.resources.ResourceLocation;

public class TheatricalClientFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        TheatricalClient.init();
        ModelLoadingPlugin.register(pluginContext -> {
            for(Fixture fixture : Fixtures.FIXTURES){
                if(fixture.getStaticModel() != null) {
                    pluginContext.addModels(fixture.getStaticModel());
                }
                if(fixture.hasPanModel() && fixture.getPanModel() != null) {
                    pluginContext.addModels(fixture.getPanModel());
                }
                if(fixture.hasTiltModel() && fixture.getTiltModel() != null) {
                    pluginContext.addModels(fixture.getTiltModel());
                }
            }
        });
        WorldRenderEvents.START.register(this::renderWorldStartFabric);
//        if(Platform.isDevelopmentEnvironment()) {
            WorldRenderEvents.AFTER_TRANSLUCENT.register(this::renderWorldLastFabric);
//        }

        // Capture depth after block entities but BEFORE translucent blocks and
        // particles, so neither particles nor glass punch holes in the beams.
        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, hitResult) -> {
            if (dev.imabad.theatrical.config.TheatricalConfig.INSTANCE.CLIENT.volumetricRaymarch
                    && dev.imabad.theatrical.client.TheatricalBeamShaders.canUseRaymarch()) {
                net.minecraft.client.Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
                dev.imabad.theatrical.client.render.raymarch.SceneDepthCopy.capture();
            }
            return true;
        });

        if (!ModCompat.SHIMMER) {
            CoreShaderRegistrationCallback.EVENT.register(context ->
                    context.register(
                            new ResourceLocation("theatrical", "beam_raymarch"),
                            DefaultVertexFormat.POSITION_COLOR_TEX,
                            shader -> TheatricalBeamShaders.beamRaymarchShader = shader
                    )
            );
        }
    }


    private void renderWorldStartFabric(WorldRenderContext context) {
        TheatricalClient.renderWorldLastAfterTripwire(context.worldRenderer());
    }

    private void renderWorldLastFabric(WorldRenderContext context){
        TheatricalClient.renderWorldLast(context.matrixStack(), context.projectionMatrix(), context.camera(), context.tickDelta());
    }

}
