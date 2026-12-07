package dev.imabad.theatrical.neoforge;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import dev.imabad.theatrical.Theatrical;
import dev.imabad.theatrical.TheatricalClient;
import dev.imabad.theatrical.api.Fixture;
import dev.imabad.theatrical.client.TheatricalBeamShaders;
import dev.imabad.theatrical.compat.ModCompat;
import dev.imabad.theatrical.fixtures.Fixtures;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.javafmlmod.FMLJavaModLoadingContext;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.io.IOException;

@Mod(Theatrical.MOD_ID)
public class TheatricalNeoForge {

    public TheatricalNeoForge() {
        Theatrical.init();
        FMLJavaModLoadingContext.get().getModEventBus().addListener(DataEvent::onData);
    }
    @Mod.EventBusSubscriber(value = Dist.CLIENT, modid = Theatrical.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class ClientModEvents {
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
        public static void setupClient(FMLClientSetupEvent event) {
            TheatricalClient.init();
            FMLJavaModLoadingContext.get().getModEventBus().addListener((ModelEvent.RegisterAdditional additionalEvent) -> {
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
            });
            NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent renderLevelStageEvent) -> {
                if (renderLevelStageEvent.getStage() == RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS) {
                    TheatricalClient.renderWorldLastAfterTripwire(renderLevelStageEvent.getLevelRenderer());
                }
                // Capture depth after block entities but BEFORE translucent
                // blocks and particles: otherwise every particle quad punches
                // a square hole through the raymarched beams.
                if (renderLevelStageEvent.getStage() == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES
                        && dev.imabad.theatrical.config.TheatricalConfig.INSTANCE.CLIENT.volumetricRaymarch
                        && dev.imabad.theatrical.client.TheatricalBeamShaders.canUseRaymarch()) {
                    net.minecraft.client.Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
                    dev.imabad.theatrical.client.render.raymarch.SceneDepthCopy.capture();
                }
//                if(Platform.isDevelopmentEnvironment()) {
                if(renderLevelStageEvent.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES){
                    TheatricalClient.renderWorldLast(renderLevelStageEvent.getPoseStack(), renderLevelStageEvent.getProjectionMatrix(), renderLevelStageEvent.getCamera(), renderLevelStageEvent.getPartialTick());
                }
//                }
            });
        }
    }
}
