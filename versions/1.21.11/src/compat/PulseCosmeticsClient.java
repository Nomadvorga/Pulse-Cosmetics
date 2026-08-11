package dev.pulse.cosmetics;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public final class PulseCosmeticsClient implements ClientModInitializer {
    public static KeyBinding OPEN_MENU;

    @Override
    public void onInitializeClient() {
        CosmeticSelection.get(CosmeticCategory.WINGS);
        CosmeticWarmup.warmLocalSelections();
        KeyBinding.Category category = KeyBinding.Category.create(
                Identifier.of("pulsecosmetics", "cosmetics"));
        OPEN_MENU = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pulsecosmetics.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J, category));

        LivingEntityFeatureRendererRegistrationCallback.EVENT.register(
                (entityType, entityRenderer, registrationHelper, context) -> {
                    if (entityRenderer instanceof PlayerEntityRenderer playerRenderer) {
                        registrationHelper.register(new PulseCosmeticsFeatureRenderer(playerRenderer));
                    }
                });

        PetWorldRenderer.register();
        GraffitiManager.register();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            PulseOnlineCosmetics.getInstance().tick(client);
            GraffitiManager.handleEscape(client);
            while (OPEN_MENU.wasPressed()) {
                if (client.currentScreen instanceof CosmeticsScreen) client.setScreen(null);
                else client.setScreen(new CosmeticsScreen(CosmeticCategory.WINGS, 0));
            }
        });
    }
}
