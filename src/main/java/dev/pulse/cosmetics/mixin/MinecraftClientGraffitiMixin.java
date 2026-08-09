package dev.pulse.cosmetics.mixin;

import dev.pulse.cosmetics.GraffitiManager;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientGraffitiMixin {
    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    private void pulsecosmetics$handleGraffitiUse(CallbackInfo ci) {
        MinecraftClient client = (MinecraftClient) (Object) this;
        if (GraffitiManager.handleUse(client)) ci.cancel();
    }
}
