package dev.imabad.theatrical.client.render.raymarch;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.imabad.theatrical.client.LazyRenderers;
import dev.imabad.theatrical.client.TheatricalBeamShaders;
import dev.imabad.theatrical.client.render.BeamRenderData;
import dev.imabad.theatrical.config.TheatricalConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

public class RaymarchBeamRenderer extends LazyRenderers.LazyRenderer {

    private static final int MAX_BEAMS = 64;
    private static final RaymarchBeamRenderer INSTANCE = new RaymarchBeamRenderer();

    private static int globalBeamsThisFrame = 0;
    private static int pendingRenderers = 0;

    private final BeamSlot[] slots = new BeamSlot[MAX_BEAMS];
    private int activeBeamCount = 0;
    private BlockPos currentPos;

    private final Vector4f tmpVec = new Vector4f();
    private final Matrix4f invProj = new Matrix4f();

    private RaymarchBeamRenderer() {
        for (int i = 0; i < MAX_BEAMS; i++) {
            slots[i] = new BeamSlot();
        }
    }

    public static void submit(BeamRenderData data) {
        INSTANCE.enqueue(data);
    }

    private void enqueue(BeamRenderData data) {
        if (data.intensity() <= 0.0f || !TheatricalBeamShaders.canUseRaymarch()) {
            return;
        }
        if (!TheatricalConfig.INSTANCE.CLIENT.volumetricRaymarch) {
            return;
        }

        if (this.activeBeamCount == 0) {
            if (pendingRenderers == 0) {
                globalBeamsThisFrame = 0;
                SceneDepthCopy.beginFrame();
            }
            pendingRenderers++;
            this.currentPos = data.fixturePos();
            LazyRenderers.addLazyRender(this);
        }

        int maxBeams = Math.max(1, TheatricalConfig.INSTANCE.CLIENT.raymarchMaxBeamsPerFrame);
        if (globalBeamsThisFrame >= maxBeams || activeBeamCount >= MAX_BEAMS) {
            return;
        }

        if (data.scanLen() <= 0.0f) {
            return;
        }

        BeamSlot s = slots[activeBeamCount];
        s.originX = (float) (data.fixturePos().getX() + data.origin().x);
        s.originY = (float) (data.fixturePos().getY() + data.origin().y);
        s.originZ = (float) (data.fixturePos().getZ() + data.origin().z);
        s.dirX = (float) data.beamDir().x;
        s.dirY = (float) data.beamDir().y;
        s.dirZ = (float) data.beamDir().z;
        s.uX = (float) data.axisU().x;
        s.uY = (float) data.axisU().y;
        s.uZ = (float) data.axisU().z;
        s.vX = (float) data.axisV().x;
        s.vY = (float) data.axisV().y;
        s.vZ = (float) data.axisV().z;
        s.tanHalfAngle = data.tanHalfAngle();
        s.scanLen = data.scanLen();
        s.baseRadius = data.baseRadius();
        s.color = data.color();
        s.intensity = data.intensity();
        s.goboTexture = data.goboTexture() != null ? data.goboTexture() : TheatricalBeamShaders.OPEN_BEAM_TEXTURE;

        activeBeamCount++;
        globalBeamsThisFrame++;
    }

    @Override
    public void render(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, Camera camera, float partialTick) {
        try {
            if (activeBeamCount == 0) {
                return;
            }

            SceneDepthCopy.capture();
            if (!SceneDepthCopy.hasDepth() || TheatricalBeamShaders.beamRaymarchShader == null) {
                return;
            }

            Minecraft mc = Minecraft.getInstance();
            invProj.set(RenderSystem.getProjectionMatrix());
            invProj.invert();

            float time = (mc.level != null ? mc.level.getGameTime() : 0) + partialTick;
            // getSkyDarken(): 0 = full daylight, 11 = darkest night.
            float daylight = mc.level != null
                    ? 1.0f - Math.min(1.0f, mc.level.getSkyDarken() / 11.0f)
                    : 0.0f;
            int steps = raymarchSteps();
            float anisotropy = (float) TheatricalConfig.INSTANCE.CLIENT.raymarchAnisotropy;
            float dust = (float) TheatricalConfig.INSTANCE.CLIENT.raymarchDustAmount;
            float brightness = (float) TheatricalConfig.INSTANCE.CLIENT.beamOpacity;
            float screenW = mc.getWindow().getWidth();
            float screenH = mc.getWindow().getHeight();

            Vec3 camPos = camera.getPosition();
            Vector3f look = camera.getLookVector();

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f viewMat = new Matrix4f(poseStack.last().pose());

            for (int i = 0; i < activeBeamCount; i++) {
                BeamSlot s = slots[i];

                double midX = s.originX + s.dirX * s.scanLen * 0.5;
                double midY = s.originY + s.dirY * s.scanLen * 0.5;
                double midZ = s.originZ + s.dirZ * s.scanLen * 0.5;
                double dx = midX - camPos.x;
                double dy = midY - camPos.y;
                double dz = midZ - camPos.z;
                if (dx * look.x() + dy * look.y() + dz * look.z() < -s.scanLen) {
                    continue;
                }

                double distSq = dx * dx + dy * dy + dz * dz;
                int beamSteps = steps;
                if (distSq > 96.0 * 96.0) {
                    beamSteps = Math.max(6, steps / 3);
                } else if (distSq > 48.0 * 48.0) {
                    beamSteps = Math.max(8, steps / 2);
                }

                RenderType renderType = TheatricalBeamShaders.getRaymarchRenderType(s.goboTexture);
                ShaderInstance shader = TheatricalBeamShaders.beamRaymarchShader;
                if (shader == null) {
                    continue;
                }

                Vector3f originVS = transformPoint(viewMat, s.originX, s.originY, s.originZ);
                Vector3f dirVS = transformDir(viewMat, s.dirX, s.dirY, s.dirZ);
                Vector3f uVS = transformDir(viewMat, s.uX, s.uY, s.uZ);
                Vector3f vVS = transformDir(viewMat, s.vX, s.vY, s.vZ);

                float endRadius = Math.max(s.baseRadius, s.scanLen * Math.max(s.tanHalfAngle, 1.0e-4f));

                shader.safeGetUniform("InvProjMat").set(invProj);
                shader.safeGetUniform("BeamOrigin").set(originVS.x, originVS.y, originVS.z);
                shader.safeGetUniform("BeamDir").set(dirVS.x, dirVS.y, dirVS.z);
                shader.safeGetUniform("AxisU").set(uVS.x, uVS.y, uVS.z);
                shader.safeGetUniform("AxisV").set(vVS.x, vVS.y, vVS.z);
                shader.safeGetUniform("TanHalfAngle").set(s.tanHalfAngle);
                shader.safeGetUniform("BeamLength").set(s.scanLen);
                shader.safeGetUniform("BaseRadius").set(s.baseRadius);
                shader.safeGetUniform("WidthScale").set(1.0f);
                shader.safeGetUniform("HeightScale").set(1.0f);
                float cr = ((s.color >> 16) & 0xFF) / 255f;
                float cg = ((s.color >> 8) & 0xFF) / 255f;
                float cb = (s.color & 0xFF) / 255f;
                shader.safeGetUniform("BeamColor").set(cr, cg, cb);
                shader.safeGetUniform("Intensity").set(s.intensity);
                shader.safeGetUniform("Density").set(0.2f);
                shader.safeGetUniform("MaxAlpha").set(0.35f);
                shader.safeGetUniform("Brightness").set(Math.max(0.05f, brightness));
                shader.safeGetUniform("Anisotropy").set(anisotropy);
                shader.safeGetUniform("FadeLength").set(8.0f);
                shader.safeGetUniform("DustAmount").set(dust);
                shader.safeGetUniform("GoboRotation").set(0.0f);
                shader.safeGetUniform("Time").set(time);
                shader.safeGetUniform("Ambient").set(daylight);
                shader.safeGetUniform("ScreenSize").set(screenW, screenH);
                shader.safeGetUniform("StepCount").set(beamSteps);

                int depthTex = SceneDepthCopy.getDepthTextureId();
                RenderSystem.setShaderTexture(1, depthTex);
                shader.setSampler("Sampler1", depthTex);

                VertexConsumer vc = bufferSource.getBuffer(renderType);
                drawConeProxy(vc, viewMat, s, endRadius);
                bufferSource.endBatch(renderType);
            }

            poseStack.popPose();
        } finally {
            this.activeBeamCount = 0;
            pendingRenderers = Math.max(0, pendingRenderers - 1);
        }
    }

    private static int raymarchSteps() {
        String q = TheatricalConfig.INSTANCE.CLIENT.raymarchQuality;
        if (q == null) {
            return 24;
        }
        return switch (q.trim().toUpperCase()) {
            case "LOW" -> 8;
            case "MEDIUM" -> 16;
            case "ULTRA" -> 32;
            default -> 24;
        };
    }

    private Vector3f transformPoint(Matrix4f mat, float x, float y, float z) {
        tmpVec.set(x, y, z, 1f);
        mat.transform(tmpVec);
        return new Vector3f(tmpVec.x, tmpVec.y, tmpVec.z);
    }

    private Vector3f transformDir(Matrix4f mat, float x, float y, float z) {
        tmpVec.set(x, y, z, 0f);
        mat.transform(tmpVec);
        Vector3f out = new Vector3f(tmpVec.x, tmpVec.y, tmpVec.z);
        if (out.lengthSquared() > 1.0e-12f) {
            out.normalize();
        }
        return out;
    }

    private static void drawConeProxy(VertexConsumer vc, Matrix4f mat, BeamSlot s, float endRadius) {
        float startR = Math.max(s.baseRadius, 0.05f);
        float pad = Math.max(startR, endRadius) * 1.15f + 0.25f;

        float ox = s.originX;
        float oy = s.originY;
        float oz = s.originZ;
        float ex = ox + s.dirX * s.scanLen;
        float ey = oy + s.dirY * s.scanLen;
        float ez = oz + s.dirZ * s.scanLen;

        float minX = Math.min(ox, ex) - pad;
        float minY = Math.min(oy, ey) - pad;
        float minZ = Math.min(oz, ez) - pad;
        float maxX = Math.max(ox, ex) + pad;
        float maxY = Math.max(oy, ey) + pad;
        float maxZ = Math.max(oz, ez) + pad;

        // Faces wound inward (CCW seen from inside the box) so that with GL
        // back-face culling only the exit face of each ray survives — one
        // raymarch per pixel, no doubling, works with the camera inside.
        emitQuad(vc, mat, minX, maxY, maxZ, maxX, maxY, maxZ, maxX, minY, maxZ, minX, minY, maxZ); // +Z
        emitQuad(vc, mat, maxX, maxY, minZ, minX, maxY, minZ, minX, minY, minZ, maxX, minY, minZ); // -Z
        emitQuad(vc, mat, maxX, maxY, maxZ, maxX, maxY, minZ, maxX, minY, minZ, maxX, minY, maxZ); // +X
        emitQuad(vc, mat, minX, maxY, minZ, minX, maxY, maxZ, minX, minY, maxZ, minX, minY, minZ); // -X
        emitQuad(vc, mat, minX, maxY, minZ, maxX, maxY, minZ, maxX, maxY, maxZ, minX, maxY, maxZ); // +Y
        emitQuad(vc, mat, minX, minY, maxZ, maxX, minY, maxZ, maxX, minY, minZ, minX, minY, minZ); // -Y
    }

    private static void emitQuad(VertexConsumer vc, Matrix4f mat,
                                 float x0, float y0, float z0,
                                 float x1, float y1, float z1,
                                 float x2, float y2, float z2,
                                 float x3, float y3, float z3) {
        vc.vertex(mat, x0, y0, z0).color(255, 255, 255, 255).uv(0f, 0f).endVertex();
        vc.vertex(mat, x1, y1, z1).color(255, 255, 255, 255).uv(1f, 0f).endVertex();
        vc.vertex(mat, x2, y2, z2).color(255, 255, 255, 255).uv(1f, 1f).endVertex();
        vc.vertex(mat, x3, y3, z3).color(255, 255, 255, 255).uv(0f, 1f).endVertex();
    }

    @Override
    public Vec3 getPos(float partialTick) {
        return currentPos != null ? Vec3.atCenterOf(currentPos) : Vec3.ZERO;
    }

    private static final class BeamSlot {
        float originX, originY, originZ;
        float dirX, dirY, dirZ;
        float uX, uY, uZ;
        float vX, vY, vZ;
        float tanHalfAngle;
        float scanLen;
        float baseRadius;
        int color;
        float intensity;
        ResourceLocation goboTexture;
    }
}
