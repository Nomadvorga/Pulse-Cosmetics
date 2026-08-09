package dev.pulse.cosmetics.mixin;

import dev.pulse.cosmetics.CosmeticCategory;
import dev.pulse.cosmetics.PulseOnlineCosmetics;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.CapeFeatureRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CapeFeatureRenderer.class)
public abstract class CapeFeatureRendererMixin {
    @Inject(
            method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/client/render/entity/state/PlayerEntityRenderState;FF)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void pulsecosmetics$replaceVanillaCape(
            MatrixStack matrices,
            VertexConsumerProvider providers,
            int light,
            PlayerEntityRenderState state,
            float limbAngle,
            float limbDistance,
            CallbackInfo ci) {
        if (PulseOnlineCosmetics.getInstance().entryForEntity(state.id, CosmeticCategory.CAPE) != null) {
            ci.cancel();
        }
    }
}
