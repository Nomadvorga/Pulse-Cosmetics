package dev.pulse.cosmetics;

import dev.pulse.cosmetics.pulserender.PulseGeoRenderer;
import dev.pulse.cosmetics.pulserender.PulseSourceModelLoader;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

public final class PetWorldRenderer {
    private static final long START_NANOS = System.nanoTime();

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null || client.world == null) return;
            for (AbstractClientPlayerEntity player : client.world.getPlayers()) renderPet(context, client, player);
        });
    }

    private static void renderPet(WorldRenderContext context, MinecraftClient client,
                                  AbstractClientPlayerEntity player) {
        if (player.isInvisible()) return;
        CosmeticEntry entry = player == client.player
                ? CosmeticSelection.getEntry(CosmeticCategory.PET)
                : (CosmeticDisplaySettings.showOther(CosmeticCategory.PET)
                ? PulseOnlineCosmetics.getInstance().entryFor(player.getUuid(), CosmeticCategory.PET) : null);
        if (entry == null || entry.kind() != CosmeticKind.GEOMETRY) return;
        PulseSourceModelLoader.Placement placement = PulseSourceModelLoader.placement(entry);
        if (placement == null) return;

        float tickDelta = client.getRenderTickCounter().getTickProgress(false);
        Vec3d pos = player.getLerpedPos(tickDelta);
        Vec3d camera = client.gameRenderer.getCamera().getCameraPos();
        MatrixStack matrices = context.matrices();
        matrices.push();
        matrices.translate(pos.x - camera.x, pos.y - camera.y, pos.z - camera.z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-player.getLerpedYaw(tickDelta)));
        matrices.translate(placement.x(), player.getHeight() - placement.y(), placement.z());

        switch (entry.id()) {
            case 45, 46, 90 -> matrices.translate(0.0, -3.0, 0.0);
            case 133 -> matrices.translate(-1.0, -0.5, 0.0);
            case 134, 135 -> matrices.translate(-1.0, 0.0, 0.0);
            case 132 -> matrices.translate(0.0, -2.0, 0.0);
            default -> { }
        }

        float time = (float) ((System.nanoTime() - START_NANOS) / 1_000_000_000.0);
        PulseGeoRenderer.renderPet(entry, matrices, context.consumers(),
                WorldRenderer.getLightmapCoordinates(client.world, BlockPos.ofFloored(pos)),
                player.isGliding(), player.isSwimming(), player.isSneaking(),
                PetMovementTracker.isMoving(player), time);
        matrices.pop();
    }

    private PetWorldRenderer() { }
}
