package dev.imabad.theatrical.client.blockentities;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Square-section circular truss: four chords plus periodic frames and lattice.
 *
 * Drawn in the block's local space. The ring centre and radius are in blocks relative
 * to this cell's min corner, so the same mesh stays correct when a hoist flies the hang.
 */
final class CircleTrussMesh {

    private static final float SECTION = 7.0f / 16.0f;
    private static final float CHORD = 1.4f / 16.0f;
    private static final int STEPS = 6;

    private CircleTrussMesh() {
    }

    static void render(PoseStack poseStack, VertexConsumer consumer, TextureAtlasSprite sprite,
                       float centerX, float centerY, float centerZ, float radius,
                       double angle0, double angle1, int packedLight, int packedOverlay) {
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();

        Vector3f[][] rings = new Vector3f[STEPS + 1][4];
        for (int step = 0; step <= STEPS; step++) {
            double t = step / (double) STEPS;
            double angle = angle0 + (angle1 - angle0) * t;
            station(centerX, centerY, centerZ, radius, angle, rings[step]);
        }

        for (int i = 0; i < 4; i++) {
            for (int step = 0; step < STEPS; step++) {
                tube(consumer, pose, normal, sprite, rings[step][i], rings[step + 1][i], packedLight, packedOverlay);
            }
        }

        frame(consumer, pose, normal, sprite, rings[0], packedLight, packedOverlay);
        frame(consumer, pose, normal, sprite, rings[STEPS / 2], packedLight, packedOverlay);
        lattice(consumer, pose, normal, sprite, rings[STEPS / 3], rings[(STEPS * 2) / 3], packedLight, packedOverlay);
    }

    private static void station(float cx, float cy, float cz, float radius, double angle, Vector3f[] out) {
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        float mx = cx + radius * cos;
        float mz = cz + radius * sin;
        // Square in the plane perpendicular to the tangent: radial × up.
        out[0] = new Vector3f(mx + SECTION * cos, cy + SECTION, mz + SECTION * sin);
        out[1] = new Vector3f(mx - SECTION * cos, cy + SECTION, mz - SECTION * sin);
        out[2] = new Vector3f(mx - SECTION * cos, cy - SECTION, mz - SECTION * sin);
        out[3] = new Vector3f(mx + SECTION * cos, cy - SECTION, mz + SECTION * sin);
    }

    private static void frame(VertexConsumer consumer, Matrix4f pose, Matrix3f normal, TextureAtlasSprite sprite,
                              Vector3f[] corners, int light, int overlay) {
        for (int i = 0; i < 4; i++) {
            tube(consumer, pose, normal, sprite, corners[i], corners[(i + 1) & 3], light, overlay);
        }
    }

    private static void lattice(VertexConsumer consumer, Matrix4f pose, Matrix3f normal, TextureAtlasSprite sprite,
                                Vector3f[] a, Vector3f[] b, int light, int overlay) {
        tube(consumer, pose, normal, sprite, a[0], b[1], light, overlay);
        tube(consumer, pose, normal, sprite, a[1], b[2], light, overlay);
        tube(consumer, pose, normal, sprite, a[2], b[3], light, overlay);
        tube(consumer, pose, normal, sprite, a[3], b[0], light, overlay);
    }

    private static void tube(VertexConsumer consumer, Matrix4f pose, Matrix3f normal, TextureAtlasSprite sprite,
                             Vector3f from, Vector3f to, int light, int overlay) {
        float dx = to.x - from.x;
        float dy = to.y - from.y;
        float dz = to.z - from.z;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1.0e-4f) {
            return;
        }
        dx /= len;
        dy /= len;
        dz /= len;
        float sx = -dz;
        float sy = 0.0f;
        float sz = dx;
        float sl = (float) Math.sqrt(sx * sx + sz * sz);
        if (sl < 1.0e-4f) {
            sx = 1.0f;
            sz = 0.0f;
            sl = 1.0f;
        }
        sx = sx / sl * CHORD;
        sz = sz / sl * CHORD;
        float ux = dy * sz - dz * sy;
        float uy = dz * sx - dx * sz;
        float uz = dx * sy - dy * sx;
        float ul = (float) Math.sqrt(ux * ux + uy * uy + uz * uz);
        if (ul < 1.0e-4f) {
            return;
        }
        ux = ux / ul * CHORD;
        uy = uy / ul * CHORD;
        uz = uz / ul * CHORD;

        Vector3f a0 = new Vector3f(from.x + sx + ux, from.y + sy + uy, from.z + sz + uz);
        Vector3f a1 = new Vector3f(from.x - sx + ux, from.y - sy + uy, from.z - sz + uz);
        Vector3f a2 = new Vector3f(from.x - sx - ux, from.y - sy - uy, from.z - sz - uz);
        Vector3f a3 = new Vector3f(from.x + sx - ux, from.y + sy - uy, from.z + sz - uz);
        Vector3f b0 = new Vector3f(to.x + sx + ux, to.y + sy + uy, to.z + sz + uz);
        Vector3f b1 = new Vector3f(to.x - sx + ux, to.y - sy + uy, to.z - sz + uz);
        Vector3f b2 = new Vector3f(to.x - sx - ux, to.y - sy - uy, to.z - sz - uz);
        Vector3f b3 = new Vector3f(to.x + sx - ux, to.y + sy - uy, to.z + sz - uz);

        quad(consumer, pose, normal, sprite, a0, a1, b1, b0, light, overlay);
        quad(consumer, pose, normal, sprite, a1, a2, b2, b1, light, overlay);
        quad(consumer, pose, normal, sprite, a2, a3, b3, b2, light, overlay);
        quad(consumer, pose, normal, sprite, a3, a0, b0, b3, light, overlay);
    }

    private static void quad(VertexConsumer consumer, Matrix4f pose, Matrix3f normalMat, TextureAtlasSprite sprite,
                             Vector3f a, Vector3f b, Vector3f c, Vector3f d, int light, int overlay) {
        float ux = b.x - a.x, uy = b.y - a.y, uz = b.z - a.z;
        float vx = d.x - a.x, vy = d.y - a.y, vz = d.z - a.z;
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        float nl = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (nl < 1.0e-5f) {
            nx = 0;
            ny = 1;
            nz = 0;
        } else {
            nx /= nl;
            ny /= nl;
            nz /= nl;
        }
        float u0 = sprite.getU0();
        float v0 = sprite.getV0();
        float u1 = sprite.getU1();
        float v1 = sprite.getV1();
        vert(consumer, pose, normalMat, a, u0, v0, nx, ny, nz, light, overlay);
        vert(consumer, pose, normalMat, b, u1, v0, nx, ny, nz, light, overlay);
        vert(consumer, pose, normalMat, c, u1, v1, nx, ny, nz, light, overlay);
        vert(consumer, pose, normalMat, d, u0, v1, nx, ny, nz, light, overlay);
    }

    private static void vert(VertexConsumer consumer, Matrix4f pose, Matrix3f normalMat, Vector3f p,
                             float u, float v, float nx, float ny, float nz, int light, int overlay) {
        Vector3f n = new Vector3f(nx, ny, nz);
        n.mul(normalMat);
        consumer.vertex(pose, p.x, p.y, p.z)
                .color(255, 255, 255, 255)
                .uv(u, v)
                .overlayCoords(overlay)
                .uv2(light)
                .normal(n.x, n.y, n.z)
                .endVertex();
    }
}
