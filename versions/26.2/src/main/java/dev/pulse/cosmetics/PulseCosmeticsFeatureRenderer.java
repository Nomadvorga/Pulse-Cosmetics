package dev.pulse.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.pulse.cosmetics.pulserender.PulseCommandGeoRenderer;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

public final class PulseCosmeticsFeatureRenderer
        extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final long START_NANOS = System.nanoTime();

    public PulseCosmeticsFeatureRenderer(
            RenderLayerParent<AvatarRenderState, PlayerModel> context) {
        super(context);
    }

    @Override
    public void submit(PoseStack matrices, SubmitNodeCollector queue, int light,
                       AvatarRenderState state, float limbAngle, float limbDistance) {
        if (state.isInvisible || state.isSpectator) return;
        float time = (float) ((System.nanoTime() - START_NANOS) / 1_000_000_000.0);
        boolean moving = Math.abs(limbDistance) > 0.01f;
        renderGeometry(CosmeticCategory.BODYWEAR, matrices, queue, light, state, moving, time);
        renderCape(matrices, queue, light, state, time);
        renderGeometry(CosmeticCategory.WINGS, matrices, queue, light, state, moving, time);
        renderGeometry(CosmeticCategory.HAT, matrices, queue, light, state, moving, time);
    }

    private void renderGeometry(CosmeticCategory category, PoseStack matrices,
                                SubmitNodeCollector queue, int light,
                                AvatarRenderState state, boolean moving, float time) {
        CosmeticEntry entry = PulseOnlineCosmetics.getInstance().entryForEntity(state.id, category);
        if (entry == null || entry.kind() != CosmeticKind.GEOMETRY) return;
        matrices.pushPose();
        if (category == CosmeticCategory.HAT) {
            VersionCompat.applyModelPart(getParentModel().head, matrices);
            switch (entry.id()) {
                case 85, 88, 92, 96 -> { }
                case 48, 49, 50, 53, 57 -> matrices.translate(0.0, -0.24, 0.0);
                case 80 -> matrices.translate(0.0, 0.06, 0.0);
                default -> matrices.translate(0.0, -0.15, 0.0);
            }
        } else if (category == CosmeticCategory.BODYWEAR) {
            VersionCompat.applyModelPart(getParentModel().body, matrices);
            matrices.translate(0.0, 0.25, 0.0);
        } else if (category == CosmeticCategory.WINGS) {
            VersionCompat.applyModelPart(getParentModel().body, matrices);
            matrices.translate(0.0, 0.27, 0.0);
        }
        PulseCommandGeoRenderer.render(entry, matrices, queue, light,
                state.isFallFlying, state.isVisuallySwimming, state.isCrouching, moving, time);
        matrices.popPose();
    }

    private void renderCape(PoseStack matrices, SubmitNodeCollector queue, int light,
                            AvatarRenderState state, float time) {
        CosmeticEntry cape = PulseOnlineCosmetics.getInstance().entryForEntity(state.id, CosmeticCategory.CAPE);
        if (cape == null || cape.kind() != CosmeticKind.CAPE) return;
        matrices.pushPose();
        VersionCompat.applyModelPart(getParentModel().body, matrices);
        PulseCommandCapeRenderer.render(cape, matrices, queue, light, time);
        matrices.popPose();
    }
}
