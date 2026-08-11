package dev.pulse.cosmetics;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public final class PulseCosmeticsClient implements ClientModInitializer {
    public static KeyMapping OPEN_MENU;

    @Override
    public void onInitializeClient() {
        CosmeticSelection.get(CosmeticCategory.WINGS);
        CosmeticWarmup.warmLocalSelections();
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("pulsecosmetics", "cosmetics"));
        OPEN_MENU = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.pulsecosmetics.open", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, category));

        LivingEntityRenderLayerRegistrationCallback.EVENT.register(
                (entityType, entityRenderer, registrationHelper, context) -> {
                    if (entityRenderer instanceof AvatarRenderer playerRenderer) {
                        registrationHelper.register(new PulseCosmeticsFeatureRenderer(playerRenderer));
                    }
                });

        PetWorldRenderer.register();
        GraffitiManager.register();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            PulseOnlineCosmetics.getInstance().tick(client);
            GraffitiManager.handleEscape(client);
            while (OPEN_MENU.consumeClick()) {
                if (client.gui.screen() instanceof CosmeticsScreen) client.gui.setScreen(null);
                else client.gui.setScreen(new CosmeticsScreen(CosmeticCategory.WINGS, 0));
            }
        });
    }
}
