package dev.pulse.cosmetics.mixin;

import dev.pulse.cosmetics.CosmeticCategory;
import dev.pulse.cosmetics.PulseOnlineCosmetics;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.CapeFeatureRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CapeFeatureRenderer.class)
public abstract class CapeFeatureRendererMixin {
    @Inject(
            method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/client/network/AbstractClientPlayerEntity;FFFFFF)V",
            at = @At("HEAD"), cancellable = true)
    private void pulsecosmetics$replaceVanillaCape(MatrixStack matrices,
            VertexConsumerProvider providers, int light, AbstractClientPlayerEntity player,
            float limbAngle, float limbDistance, float tickDelta, float animationProgress,
            float headYaw, float headPitch, CallbackInfo ci) {
        if (PulseOnlineCosmetics.getInstance()
                .entryForEntity(player.getId(), CosmeticCategory.CAPE) != null) ci.cancel();
    }
}
