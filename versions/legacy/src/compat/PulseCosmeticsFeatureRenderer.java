package dev.pulse.cosmetics;

import dev.pulse.cosmetics.pulserender.PulseGeoRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;

/** Entity-based feature renderer used by Minecraft 1.20.1 and 1.21.1. */
public final class PulseCosmeticsFeatureRenderer extends
        FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    private static final long START_NANOS = System.nanoTime();

    public PulseCosmeticsFeatureRenderer(FeatureRendererContext<AbstractClientPlayerEntity,
            PlayerEntityModel<AbstractClientPlayerEntity>> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider providers, int light,
                       AbstractClientPlayerEntity player, float limbAngle, float limbDistance,
                       float tickDelta, float animationProgress, float headYaw, float headPitch) {
        if (player.isInvisible() || player.isSpectator()) return;
        float time = (float) ((System.nanoTime() - START_NANOS) / 1_000_000_000.0);
        boolean moving = Math.abs(limbDistance) > 0.01f;
        renderGeometry(CosmeticCategory.BODYWEAR, matrices, providers, light, player, moving, time);
        renderCape(matrices, providers, light, player, time);
        renderGeometry(CosmeticCategory.WINGS, matrices, providers, light, player, moving, time);
        renderGeometry(CosmeticCategory.HAT, matrices, providers, light, player, moving, time);
    }

    private void renderGeometry(CosmeticCategory category, MatrixStack matrices,
                                VertexConsumerProvider providers, int light,
                                AbstractClientPlayerEntity player, boolean moving, float time) {
        CosmeticEntry entry = PulseOnlineCosmetics.getInstance().entryForEntity(player.getId(), category);
        if (entry == null || entry.kind() != CosmeticKind.GEOMETRY) return;
        matrices.push();
        if (category == CosmeticCategory.HAT) {
            getContextModel().head.rotate(matrices);
            switch (entry.id()) {
                case 85, 88, 92, 96 -> { }
                case 48, 49, 50, 53, 57 -> matrices.translate(0.0, -0.24, 0.0);
                case 80 -> matrices.translate(0.0, 0.06, 0.0);
                default -> matrices.translate(0.0, -0.15, 0.0);
            }
        } else if (category == CosmeticCategory.BODYWEAR) {
            getContextModel().body.rotate(matrices);
            matrices.translate(0.0, 0.25, 0.0);
        } else if (category == CosmeticCategory.WINGS) {
            getContextModel().body.rotate(matrices);
            matrices.translate(0.0, 0.27, 0.0);
        }
        PulseGeoRenderer.render(entry, matrices, providers, light,
                player.isFallFlying(), player.isSwimming(), player.isSneaking(), moving, time);
        matrices.pop();
    }

    private void renderCape(MatrixStack matrices, VertexConsumerProvider providers, int light,
                            AbstractClientPlayerEntity player, float time) {
        CosmeticEntry cape = PulseOnlineCosmetics.getInstance()
                .entryForEntity(player.getId(), CosmeticCategory.CAPE);
        if (cape == null || cape.kind() != CosmeticKind.CAPE) return;
        matrices.push();
        getContextModel().body.rotate(matrices);
        CapeRenderer.render(cape, matrices, providers, light, time);
        matrices.pop();
    }
}
