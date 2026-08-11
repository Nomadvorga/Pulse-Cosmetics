package dev.pulse.cosmetics;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.resources.Identifier;

public final class GraffitiRenderBridge {
    public static void register() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("pulsecosmetics", "graffiti_hint"),
                (context, tickCounter) -> GraffitiManager.renderHud(context));
        LevelRenderEvents.COLLECT_SUBMITS.register(context ->
                GraffitiManager.renderWorld(context.poseStack(), context.submitNodeCollector()));
    }

    private GraffitiRenderBridge() { }
}
