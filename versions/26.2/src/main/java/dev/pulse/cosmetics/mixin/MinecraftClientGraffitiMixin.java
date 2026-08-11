package dev.pulse.cosmetics.mixin;

import dev.pulse.cosmetics.GraffitiManager;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftClientGraffitiMixin {
    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void pulsecosmetics$handleGraffitiUse(CallbackInfo ci) {
        Minecraft client = (Minecraft) (Object) this;
        if (GraffitiManager.handleUse(client)) ci.cancel();
    }
}
