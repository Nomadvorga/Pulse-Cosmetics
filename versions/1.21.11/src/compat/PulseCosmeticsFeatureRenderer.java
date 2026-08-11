package dev.pulse.cosmetics;

import dev.pulse.cosmetics.pulserender.PulseCommandGeoRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;

public final class PulseCosmeticsFeatureRenderer
        extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    private static final long START_NANOS = System.nanoTime();

    public PulseCosmeticsFeatureRenderer(
            FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                       PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        if (state.invisible || state.spectator) return;
        float time = (float) ((System.nanoTime() - START_NANOS) / 1_000_000_000.0);
        boolean moving = Math.abs(limbDistance) > 0.01f;
        renderGeometry(CosmeticCategory.BODYWEAR, matrices, queue, light, state, moving, time);
        renderCape(matrices, queue, light, state, time);
        renderGeometry(CosmeticCategory.WINGS, matrices, queue, light, state, moving, time);
        renderGeometry(CosmeticCategory.HAT, matrices, queue, light, state, moving, time);
    }

    private void renderGeometry(CosmeticCategory category, MatrixStack matrices,
                                OrderedRenderCommandQueue queue, int light,
                                PlayerEntityRenderState state, boolean moving, float time) {
        CosmeticEntry entry = PulseOnlineCosmetics.getInstance().entryForEntity(state.id, category);
        if (entry == null || entry.kind() != CosmeticKind.GEOMETRY) return;
        matrices.push();
        if (category == CosmeticCategory.HAT) {
            VersionCompat.applyModelPart(getContextModel().head, matrices);
            switch (entry.id()) {
                case 85, 88, 92, 96 -> { }
                case 48, 49, 50, 53, 57 -> matrices.translate(0.0, -0.24, 0.0);
                case 80 -> matrices.translate(0.0, 0.06, 0.0);
                default -> matrices.translate(0.0, -0.15, 0.0);
            }
        } else if (category == CosmeticCategory.BODYWEAR) {
            VersionCompat.applyModelPart(getContextModel().body, matrices);
            matrices.translate(0.0, 0.25, 0.0);
        } else if (category == CosmeticCategory.WINGS) {
            VersionCompat.applyModelPart(getContextModel().body, matrices);
            matrices.translate(0.0, 0.27, 0.0);
        }
        PulseCommandGeoRenderer.render(entry, matrices, queue, light,
                state.isGliding, state.isSwimming, state.isInSneakingPose, moving, time);
        matrices.pop();
    }

    private void renderCape(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                            PlayerEntityRenderState state, float time) {
        CosmeticEntry cape = PulseOnlineCosmetics.getInstance().entryForEntity(state.id, CosmeticCategory.CAPE);
        if (cape == null || cape.kind() != CosmeticKind.CAPE) return;
        matrices.push();
        VersionCompat.applyModelPart(getContextModel().body, matrices);
        PulseCommandCapeRenderer.render(cape, matrices, queue, light, time);
        matrices.pop();
    }
}
