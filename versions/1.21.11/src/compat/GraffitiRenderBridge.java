package dev.pulse.cosmetics;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.util.Identifier;

public final class GraffitiRenderBridge {
    public static void register() {
        HudElementRegistry.addLast(Identifier.of("pulsecosmetics", "graffiti_hint"),
                (context, tickCounter) -> GraffitiManager.renderHud(context));
        WorldRenderEvents.AFTER_ENTITIES.register(context ->
                GraffitiManager.renderWorld(context.matrices(), context.consumers()));
    }

    private GraffitiRenderBridge() { }
}
