package dev.pulse.cosmetics;

import dev.pulse.cosmetics.pulserender.PulseGeoRenderer;
import dev.pulse.cosmetics.pulserender.PulseSourceModelLoader;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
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
        WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player == null || mc.world == null) return;

            for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
                renderPet(ctx, mc, player);
            }
        });
    }

    private static void renderPet(net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext ctx,
                                  MinecraftClient mc,
                                  AbstractClientPlayerEntity player) {
            // Pets are rendered in a separate world pass, so they need the
            // same invisibility rule as the feature cosmetics on the player.
            if (player.isInvisible()) return;
            CosmeticEntry entry = player == mc.player
                    ? CosmeticSelection.getEntry(CosmeticCategory.PET)
                    : (CosmeticDisplaySettings.showOther(CosmeticCategory.PET)
                    ? PulseOnlineCosmetics.getInstance().entryFor(player.getUuid(), CosmeticCategory.PET)
                    : null);
            if (entry == null || entry.kind() != CosmeticKind.GEOMETRY) return;

            PulseSourceModelLoader.Placement placement = PulseSourceModelLoader.placement(entry);
            if (placement == null) return;

            float tickDelta = VersionCompat.tickDelta(ctx);
            Vec3d pos = player.getLerpedPos(tickDelta);
            Vec3d cam = mc.gameRenderer.getCamera().getPos();

            MatrixStack matrices = ctx.matrixStack();
            matrices.push();
            matrices.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);

            // Keep the pet attached to the player's local yaw frame.
            float bodyYaw = VersionCompat.playerYaw(player, tickDelta);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-bodyYaw));

            // Preserve the established pet world placement. PulseGeoRenderer's
            // pet path intentionally skips source x/y/z because they are applied here.
            matrices.translate(
                    placement.x(),
                    player.getHeight() - placement.y(),
                    placement.z()
            );

            // Per-pet placement corrections. These are applied after the
            // authored model offset, so they are easy to tune without
            // changing cosmetic assets or server data.
            switch (entry.id()) {
                case 45, 46, 90 ->
                        // Angel, Demon and Аквыч: lower by 3.0 blocks.
                        matrices.translate(0.0, -3.0, 0.0);
                case 133 ->
                        // Sergifff: one block closer and 0.5 block lower.
                        matrices.translate(-1.0, -0.5, 0.0);
                case 134, 135 ->
                        // Ila_Studio and Creeper: one block closer
                        // to the player along their authored local X axis.
                        matrices.translate(-1.0, 0.0, 0.0);
                case 132 ->
                        // Existing Jaguar correction.
                        matrices.translate(0.0, -2.0, 0.0);
                default -> { }
            }

            float time = (float) ((System.nanoTime() - START_NANOS) / 1_000_000_000.0);
            boolean moving = PetMovementTracker.isMoving(player);

            // All pets now use the supplied Pulse bone hierarchy renderer. This
            // fixes segmented chains such as Jaguar torso -> tail -> tail2 -> tail3.
            // Orientation inside renderPet is exactly: Y +180°, vertical Y mirror,
            // and NO horizontal/X mirror.
            PulseGeoRenderer.renderPet(
                    entry,
                    matrices,
                    ctx.consumers(),
                    WorldRenderer.getLightmapCoordinates(mc.world, BlockPos.ofFloored(pos)),
                    VersionCompat.isGliding(player),
                    player.isSwimming(),
                    player.isSneaking(),
                    moving,
                    time
            );

            matrices.pop();
    }

    private PetWorldRenderer() {}
}
