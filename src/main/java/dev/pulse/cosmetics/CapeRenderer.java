package dev.pulse.cosmetics;

import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

/**
 * Renders a real 10x16x1-pixel cape prism rather than a camera-sensitive paper quad.
 * The outer/back face keeps a stable UV orientation, so text/logos do not mirror
 * when the camera crosses around the player.
 */
public final class CapeRenderer {
    private record Uv(float u0, float v0, float u1, float v1) {}

    public static void render(CosmeticEntry entry,
                              MatrixStack matrices,
                              VertexConsumerProvider providers,
                              int light,
                              float timeSeconds) {
        if (entry == null || entry.textureId() == null) return;

        matrices.push();

        // Vanilla-like attachment: close to the shoulders, slightly tilted back.
        matrices.translate(0.0, 0.02, 0.135);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(6.0f));

        final float halfW = 5.0f / 16.0f;
        final float height = 16.0f / 16.0f;
        final float thickness = 1.0f / 16.0f;
        final float zInner = 0.0f;
        final float zOuter = thickness;

        Uv uv = frameUv(entry, timeSeconds);
        VertexConsumer vc = providers.getBuffer(RenderLayer.getEntityCutoutNoCull(entry.textureId()));
        Matrix4f m = matrices.peek().getPositionMatrix();

        // OUTER face (visible from behind). U is intentionally reversed compared
        // with the old implementation: this fixes mirrored PulseVisuals text/logo.
        quad(vc, m,
                -halfW, 0.0f, zOuter,
                 halfW, 0.0f, zOuter,
                 halfW, height, zOuter,
                -halfW, height, zOuter,
                uv.u1, uv.v0, uv.u0, uv.v1,
                0, 0, 1, light);

        // INNER face. Separate surface instead of rendering the same paper face
        // backwards, which used to change the apparent mirroring with the camera.
        quad(vc, m,
                 halfW, 0.0f, zInner,
                -halfW, 0.0f, zInner,
                -halfW, height, zInner,
                 halfW, height, zInner,
                uv.u1, uv.v0, uv.u0, uv.v1,
                0, 0, -1, light);

        // 1-pixel-thick vanilla-style edges. Edge UVs sample the border of the
        // selected frame; the important part is real depth instead of a zero-thickness quad.
        edgeQuad(vc, m, -halfW, 0, zInner, -halfW, 0, zOuter,
                -halfW, height, zOuter, -halfW, height, zInner,
                uv.u0, uv.v0, uv.u0, uv.v1, -1, 0, 0, light);
        edgeQuad(vc, m, halfW, 0, zOuter, halfW, 0, zInner,
                halfW, height, zInner, halfW, height, zOuter,
                uv.u1, uv.v0, uv.u1, uv.v1, 1, 0, 0, light);
        // TOP/BOTTOM are real end caps. Do NOT sample a zero-height UV line:
        // many cape textures have transparent border pixels there, which made the
        // prism look open when viewed from above/below. Map a small interior strip
        // of the current cape frame across each end face instead.
        capQuad(vc, m,
                -halfW, 0, zInner,
                 halfW, 0, zInner,
                 halfW, 0, zOuter,
                -halfW, 0, zOuter,
                uv, true, 0, -1, 0, light);

        capQuad(vc, m,
                -halfW, height, zOuter,
                 halfW, height, zOuter,
                 halfW, height, zInner,
                -halfW, height, zInner,
                uv, false, 0, 1, 0, light);

        matrices.pop();
    }

    private static Uv frameUv(CosmeticEntry entry, float timeSeconds) {
        float u0, v0, u1, v1;

        if (entry.frameCount() > 1 && entry.frameHeight() > 0 && entry.textureHeight() > 0) {
            float secondsPerFrame = Math.max(1, entry.frameTime()) / 20.0f;
            int frame = (int) (timeSeconds / secondsPerFrame) % entry.frameCount();
            u0 = 0f;
            u1 = Math.min(1f, entry.frameWidth() / (float) Math.max(1, entry.textureWidth()));
            v0 = frame * entry.frameHeight() / (float) entry.textureHeight();
            v1 = (frame + 1) * entry.frameHeight() / (float) entry.textureHeight();
        } else if (entry.textureWidth() > 0 && entry.textureHeight() > 0
                && Math.abs(entry.textureWidth() / (float) entry.textureHeight() - 2.0f) < 0.25f) {
            // Standard Minecraft 64x32 cape-atlas coordinates, expressed normalized
            // so 1024x512 / 2048x1024 Pulse textures work identically.
            u0 = 1f / 64f;
            v0 = 1f / 32f;
            u1 = 11f / 64f;
            v1 = 17f / 32f;
        } else {
            u0 = 0f;
            v0 = 0f;
            u1 = 1f;
            v1 = 1f;
        }

        return new Uv(u0, v0, u1, v1);
    }

    private static void quad(VertexConsumer vc, Matrix4f m,
                             float ax, float ay, float az,
                             float bx, float by, float bz,
                             float cx, float cy, float cz,
                             float dx, float dy, float dz,
                             float uLeft, float vTop, float uRight, float vBottom,
                             float nx, float ny, float nz, int light) {
        vert(vc, m, ax, ay, az, uLeft,  vTop,    nx, ny, nz, light);
        vert(vc, m, bx, by, bz, uRight, vTop,    nx, ny, nz, light);
        vert(vc, m, cx, cy, cz, uRight, vBottom, nx, ny, nz, light);
        vert(vc, m, dx, dy, dz, uLeft,  vBottom, nx, ny, nz, light);
    }

    private static void capQuad(VertexConsumer vc, Matrix4f m,
                                float ax, float ay, float az,
                                float bx, float by, float bz,
                                float cx, float cy, float cz,
                                float dx, float dy, float dz,
                                Uv uv, boolean top,
                                float nx, float ny, float nz, int light) {
        float du = uv.u1 - uv.u0;
        float dv = uv.v1 - uv.v0;

        // Use an actual 2D interior strip (not a degenerate line) so alpha-tested
        // textures still produce a visible top/bottom surface.
        float u0 = uv.u0 + du * 0.10f;
        float u1 = uv.u1 - du * 0.10f;
        float v0;
        float v1;
        if (top) {
            v0 = uv.v0 + dv * 0.04f;
            v1 = uv.v0 + dv * 0.12f;
        } else {
            v0 = uv.v1 - dv * 0.12f;
            v1 = uv.v1 - dv * 0.04f;
        }

        quad(vc, m,
                ax, ay, az,
                bx, by, bz,
                cx, cy, cz,
                dx, dy, dz,
                u0, v0, u1, v1,
                nx, ny, nz, light);
    }

    private static void edgeQuad(VertexConsumer vc, Matrix4f m,
                                 float ax, float ay, float az,
                                 float bx, float by, float bz,
                                 float cx, float cy, float cz,
                                 float dx, float dy, float dz,
                                 float u0, float v0, float u1, float v1,
                                 float nx, float ny, float nz, int light) {
        // Use a very thin sample strip from the frame border.
        float du = Math.max(1.0f / 2048.0f, Math.abs(u1 - u0));
        float dv = Math.max(1.0f / 2048.0f, Math.abs(v1 - v0));
        float uu1 = u0 == u1 ? u0 + du : u1;
        float vv1 = v0 == v1 ? v0 + dv : v1;
        quad(vc, m, ax, ay, az, bx, by, bz, cx, cy, cz, dx, dy, dz,
                u0, v0, uu1, vv1, nx, ny, nz, light);
    }

    private static void vert(VertexConsumer vc, Matrix4f m,
                             float x, float y, float z, float u, float v,
                             float nx, float ny, float nz, int light) {
        vc.vertex(m, x, y, z)
                .color(255, 255, 255, 255)
                .texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(light)
                .normal(nx, ny, nz);
    }

    private CapeRenderer() {}
}
