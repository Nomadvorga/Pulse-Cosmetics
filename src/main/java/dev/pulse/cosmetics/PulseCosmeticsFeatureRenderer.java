package dev.pulse.cosmetics;

import dev.pulse.cosmetics.pulserender.PulseGeoRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;

/**
 * Player cosmetic feature layer.
 *
 * v2.3 switches geometry cosmetics to the Pulse-style Bedrock renderer supplied
 * by the user. This intentionally removes the old per-category root-pivot hacks:
 * the source model's own x/y/z/scale/rotation and Pulse axis conversion now drive
 * placement and the full parent/child bone hierarchy.
 */
public final class PulseCosmeticsFeatureRenderer
        extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {

    private static final long START_NANOS = System.nanoTime();

    public PulseCosmeticsFeatureRenderer(
            FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrices,
                       VertexConsumerProvider providers,
                       int light,
                       PlayerEntityRenderState state,
                       float limbAngle,
                       float limbDistance) {
        if (state.invisible || state.spectator) return;

        float time = (float)((System.nanoTime() - START_NANOS) / 1_000_000_000.0);
        boolean moving = Math.abs(limbDistance) > 0.01f;

        // Keep the same stacking order as before, but geometry is now rendered
        // through the supplied Pulse renderer math.
        renderGeometry(CosmeticCategory.BODYWEAR, matrices, providers, light, state, moving, time);
        renderCape(matrices, providers, light, state, time);
        renderGeometry(CosmeticCategory.WINGS, matrices, providers, light, state, moving, time);
        renderGeometry(CosmeticCategory.HAT, matrices, providers, light, state, moving, time);
    }

    private void renderGeometry(CosmeticCategory category,
                                MatrixStack matrices,
                                VertexConsumerProvider providers,
                                int light,
                                PlayerEntityRenderState state,
                                boolean moving,
                                float time) {
        CosmeticEntry entry = PulseOnlineCosmetics.getInstance().entryForEntity(state.id, category);
        if (entry == null || entry.kind() != CosmeticKind.GEOMETRY) return;

        matrices.push();

        if (category == CosmeticCategory.HAT) {
            // Every hat/mask follows vanilla head pitch/yaw.
            VersionCompat.applyModelPart(getContextModel().head, matrices);

            // Per-item Y tuning requested after in-game testing.
            // Negative Y = higher; positive Y = lower in this render space.
            switch (entry.id()) {
                case 85, 88, 92, 96 -> {
                    // Bro9I mask, Akvych, Bear and PePe: keep authored Y exactly.
                }
                case 48, 49, 50, 53, 57 ->
                        // Armour, Capybara, Chicken, Pepe (NOT PePe), Sheep.
                        matrices.translate(0.0, -0.24, 0.0);
                case 80 ->
                        // Fluger hat lower than authored/current placement.
                        matrices.translate(0.0, 0.06, 0.0);
                default ->
                        // Other hats keep the previous raised placement.
                        matrices.translate(0.0, -0.15, 0.0);
            }
        } else if (category == CosmeticCategory.BODYWEAR) {
            VersionCompat.applyModelPart(getContextModel().body, matrices);

            // v2.3.5: bodywear slightly lower after in-game testing.
            matrices.translate(0.0, 0.25, 0.0);
        } else if (category == CosmeticCategory.WINGS) {
            VersionCompat.applyModelPart(getContextModel().body, matrices);

            // Lower every wing cosmetic further while preserving the Pulse bone
            // hierarchy/animation math from v2.3.x.
            matrices.translate(0.0, 0.27, 0.0);
        }

        PulseGeoRenderer.render(
                entry,
                matrices,
                providers,
                light,
                state.isGliding,
                state.isSwimming,
                state.isInSneakingPose,
                moving,
                time
        );

        matrices.pop();
    }

    private void renderCape(MatrixStack matrices,
                            VertexConsumerProvider providers,
                            int light,
                            PlayerEntityRenderState state,
                            float time) {
        CosmeticEntry cape = PulseOnlineCosmetics.getInstance().entryForEntity(state.id, CosmeticCategory.CAPE);
        if (cape == null || cape.kind() != CosmeticKind.CAPE) return;

        matrices.push();
        VersionCompat.applyModelPart(getContextModel().body, matrices);
        CapeRenderer.render(cape, matrices, providers, light, time);
        matrices.pop();
    }
}
