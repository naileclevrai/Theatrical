package dev.imabad.theatrical.forge;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import dev.imabad.theatrical.TheatricalClient;
import dev.imabad.theatrical.api.Fixture;
import dev.imabad.theatrical.client.TheatricalBeamShaders;
import dev.imabad.theatrical.compat.ModCompat;
import dev.imabad.theatrical.fixtures.Fixtures;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import java.io.IOException;

@Mod.EventBusSubscriber(bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class TheatricalForgeClient {

    @SubscribeEvent
    public static void registerModels(ModelEvent.RegisterAdditional additionalEvent) {
        for(Fixture fixture : Fixtures.FIXTURES){
            if(fixture.getStaticModel() != null) {
                additionalEvent.register(fixture.getStaticModel());
            }
            if(fixture.hasPanModel() && fixture.getPanModel() != null) {
                additionalEvent.register(fixture.getPanModel());
            }
            if(fixture.hasTiltModel() && fixture.getTiltModel() != null) {
                additionalEvent.register(fixture.getTiltModel());
            }
        }
    }

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) {
        if (ModCompat.SHIMMER) {
            return;
        }
        try {
            event.registerShader(
                    new ShaderInstance(
                            event.getResourceProvider(),
                            new ResourceLocation("theatrical", "beam_raymarch"),
                            DefaultVertexFormat.POSITION_COLOR_TEX
                    ),
                    shader -> TheatricalBeamShaders.beamRaymarchShader = shader
            );
        } catch (IOException e) {
            throw new RuntimeException("Failed to load Theatrical beam_raymarch shader", e);
        }
    }

    @SubscribeEvent
    public static void onClient(FMLClientSetupEvent event){
        TheatricalClient.init();
        MinecraftForge.EVENT_BUS.addListener((RenderLevelStageEvent renderLevelStageEvent) -> {
            if (renderLevelStageEvent.getStage() == RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS) {
                TheatricalClient.renderWorldLastAfterTripwire(renderLevelStageEvent.getLevelRenderer());
            }
            // Capture depth after block entities but BEFORE translucent blocks
            // and particles: otherwise every particle quad punches a square
            // hole through the raymarched beams, and glass cuts them off.
            if (renderLevelStageEvent.getStage() == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES
                    && dev.imabad.theatrical.config.TheatricalConfig.INSTANCE.CLIENT.volumetricRaymarch
                    && TheatricalBeamShaders.canUseRaymarch()) {
                net.minecraft.client.Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
                dev.imabad.theatrical.client.render.raymarch.SceneDepthCopy.capture();
            }
//            if(Platform.isDevelopmentEnvironment()) {
            if (renderLevelStageEvent.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
                TheatricalClient.renderWorldLast(renderLevelStageEvent.getPoseStack(), renderLevelStageEvent.getProjectionMatrix(), renderLevelStageEvent.getCamera(), renderLevelStageEvent.getPartialTick());
            }
//            }
        });
    }
}
