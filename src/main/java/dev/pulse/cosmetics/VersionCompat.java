package dev.pulse.cosmetics;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

/** Small named-API bridge for the 1.21.4 baseline. */
public final class VersionCompat {
    public static void applyModelPart(ModelPart part, MatrixStack matrices) {
        part.rotate(matrices);
    }

    public static float tickDelta(WorldRenderContext context) {
        return context.tickCounter().getTickDelta(false);
    }

    public static float playerYaw(AbstractClientPlayerEntity player, float tickDelta) {
        return player.getLerpedYaw(tickDelta);
    }

    public static boolean isGliding(AbstractClientPlayerEntity player) {
        return player.isGliding();
    }

    public static RenderLayer entityCutoutNoCull(Identifier texture) {
        return RenderLayer.getEntityCutoutNoCull(texture);
    }

    public static RenderLayer entityTranslucent(Identifier texture) {
        return RenderLayer.getEntityTranslucent(texture);
    }

    public static Vec3d cameraPos(MinecraftClient client) { return client.gameRenderer.getCamera().getPos(); }

    private VersionCompat() { }
}
