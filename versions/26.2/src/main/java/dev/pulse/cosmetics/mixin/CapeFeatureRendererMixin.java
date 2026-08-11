package dev.pulse.cosmetics.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.pulse.cosmetics.CosmeticCategory;
import dev.pulse.cosmetics.PulseOnlineCosmetics;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CapeLayer.class)
public abstract class CapeFeatureRendererMixin {
    @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/AvatarRenderState;FF)V",
            at = @At("HEAD"), cancellable = true)
    private void pulsecosmetics$replaceVanillaCape(PoseStack matrices,
            SubmitNodeCollector queue, int light, AvatarRenderState state,
            float limbAngle, float limbDistance, CallbackInfo ci) {
        if (PulseOnlineCosmetics.getInstance().entryForEntity(state.id, CosmeticCategory.CAPE) != null) ci.cancel();
    }
}
