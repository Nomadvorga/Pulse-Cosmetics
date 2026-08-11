package dev.pulse.cosmetics;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

/** Command-queue cape prism renderer for Minecraft 1.21.11. */
public final class PulseCommandCapeRenderer {
    private record Uv(float u0, float v0, float u1, float v1) { }

    public static void render(CosmeticEntry cosmetic, MatrixStack matrices,
                              OrderedRenderCommandQueue queue, int light, float timeSeconds) {
        if (cosmetic == null || cosmetic.textureId() == null) return;
        matrices.push();
        matrices.translate(0.0, 0.02, 0.135);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(6.0f));
        Uv uv = frameUv(cosmetic, timeSeconds);
        queue.submitCustom(matrices, VersionCompat.entityCutoutNoCull(cosmetic.textureId()),
                (entry, consumer) -> emit(consumer, entry.getPositionMatrix(), uv, light));
        matrices.pop();
    }

    private static void emit(VertexConsumer vc, Matrix4f m, Uv uv, int light) {
        float halfW = 5.0f / 16.0f, height = 1.0f, inner = 0.0f, outer = 1.0f / 16.0f;
        quad(vc, m, -halfW,0,outer, halfW,0,outer, halfW,height,outer, -halfW,height,outer,
                uv.u1,uv.v0,uv.u0,uv.v1, 0,0,1,light);
        quad(vc, m, halfW,0,inner, -halfW,0,inner, -halfW,height,inner, halfW,height,inner,
                uv.u1,uv.v0,uv.u0,uv.v1, 0,0,-1,light);
        quad(vc, m, -halfW,0,inner, -halfW,0,outer, -halfW,height,outer, -halfW,height,inner,
                uv.u0,uv.v0,uv.u0 + 1f/2048f,uv.v1, -1,0,0,light);
        quad(vc, m, halfW,0,outer, halfW,0,inner, halfW,height,inner, halfW,height,outer,
                uv.u1,uv.v0,uv.u1 - 1f/2048f,uv.v1, 1,0,0,light);
        float du = uv.u1-uv.u0, dv = uv.v1-uv.v0;
        quad(vc, m, -halfW,0,inner, halfW,0,inner, halfW,0,outer, -halfW,0,outer,
                uv.u0+du*.1f,uv.v0+dv*.04f,uv.u1-du*.1f,uv.v0+dv*.12f, 0,-1,0,light);
        quad(vc, m, -halfW,height,outer, halfW,height,outer, halfW,height,inner, -halfW,height,inner,
                uv.u0+du*.1f,uv.v1-dv*.12f,uv.u1-du*.1f,uv.v1-dv*.04f, 0,1,0,light);
    }

    private static Uv frameUv(CosmeticEntry entry, float time) {
        if (entry.frameCount() > 1 && entry.frameHeight() > 0 && entry.textureHeight() > 0) {
            float frameSeconds = Math.max(1, entry.frameTime()) / 20.0f;
            int frame = (int) (time / frameSeconds) % entry.frameCount();
            return new Uv(0f, frame * entry.frameHeight() / (float) entry.textureHeight(),
                    Math.min(1f, entry.frameWidth() / (float) Math.max(1, entry.textureWidth())),
                    (frame + 1) * entry.frameHeight() / (float) entry.textureHeight());
        }
        if (entry.textureWidth() > 0 && entry.textureHeight() > 0
                && Math.abs(entry.textureWidth() / (float) entry.textureHeight() - 2f) < .25f) {
            return new Uv(1f/64f, 1f/32f, 11f/64f, 17f/32f);
        }
        return new Uv(0,0,1,1);
    }

    private static void quad(VertexConsumer vc, Matrix4f m,
                             float ax,float ay,float az,float bx,float by,float bz,
                             float cx,float cy,float cz,float dx,float dy,float dz,
                             float u0,float v0,float u1,float v1,
                             float nx,float ny,float nz,int light) {
        vertex(vc,m,ax,ay,az,u0,v0,nx,ny,nz,light);
        vertex(vc,m,bx,by,bz,u1,v0,nx,ny,nz,light);
        vertex(vc,m,cx,cy,cz,u1,v1,nx,ny,nz,light);
        vertex(vc,m,dx,dy,dz,u0,v1,nx,ny,nz,light);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, float x,float y,float z,
                               float u,float v,float nx,float ny,float nz,int light) {
        vc.vertex(m,x,y,z).color(255,255,255,255).texture(u,v)
                .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(nx,ny,nz);
    }

    private PulseCommandCapeRenderer() { }
}
