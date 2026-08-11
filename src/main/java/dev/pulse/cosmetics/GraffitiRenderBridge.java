package dev.pulse.cosmetics;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

/** Render event wiring used through Minecraft 1.21.8. */
public final class GraffitiRenderBridge {
    public static void register() {
        HudRenderCallback.EVENT.register((context, tickCounter) -> GraffitiManager.renderHud(context));
        WorldRenderEvents.AFTER_ENTITIES.register(context ->
                GraffitiManager.renderWorld(context.matrixStack(), context.consumers()));
    }

    private GraffitiRenderBridge() { }
}
