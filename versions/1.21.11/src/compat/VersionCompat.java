package dev.pulse.cosmetics;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

public final class VersionCompat {
    public static void applyModelPart(ModelPart part, MatrixStack matrices) { part.applyTransform(matrices); }
    public static float playerYaw(AbstractClientPlayerEntity player, float tickDelta) {
        return player.getLerpedYaw(tickDelta);
    }
    public static boolean isGliding(AbstractClientPlayerEntity player) { return player.isGliding(); }
    public static RenderLayer entityCutoutNoCull(Identifier texture) { return RenderLayers.entityCutoutNoCull(texture); }
    public static RenderLayer entityTranslucent(Identifier texture) { return RenderLayers.entityTranslucent(texture); }
    public static Vec3d cameraPos(MinecraftClient client) { return client.gameRenderer.getCamera().getCameraPos(); }
    private VersionCompat() { }
}
