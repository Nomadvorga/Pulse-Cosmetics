package dev.pulse.cosmetics;

import com.google.gson.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.*;

/** Client-side graffiti placement mode. The backend is the only persistent source of truth. */
public final class GraffitiManager {
    private static final double RENDER_DISTANCE_SQUARED = 96.0 * 96.0;
    private static final int MAX_RENDERED_PER_FRAME = 256;
    private static final Map<String, PlacedGraffiti> ONLINE = new LinkedHashMap<>();
    private static int activeId = -1;
    private static boolean removalMode;
    private static String lastInteraction = "";
    private static long lastInteractionNanos;

    public static void beginPlacement(int id) {
        if (CosmeticCatalog.byId(id) == null || CosmeticCatalog.byId(id).category() != CosmeticCategory.GRAFFITI) return;
        activeId = id;
        removalMode = false;
    }

    public static void beginRemoval() {
        activeId = -1;
        removalMode = true;
    }

    public static boolean isActive() { return activeId >= 0 || removalMode; }

    public static void cancelMode() {
        activeId = -1;
        removalMode = false;
    }

    /** Called by the client-side use mixin; true means vanilla use is consumed. */
    public static boolean handleUse(MinecraftClient client) {
        if (!isActive() || client.world == null) return false;
        if (!(client.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return true;

        String dimension = client.world.getRegistryKey().getValue().toString();
        // Never use the asynchronously refreshed render key for interaction.
        // Right after changing worlds it may still point at the previous server,
        // which made an empty block look occupied (especially in singleplayer).
        String serverKey = SharedWorldKey.get(client);
        if (serverKey == null) return true;
        String surfaceKey = key(serverKey, dimension, hit.getBlockPos(), hit.getSide());
        String interaction = surfaceKey + '|' + (removalMode ? "remove" : activeId);
        long now = System.nanoTime();
        if (interaction.equals(lastInteraction) && now - lastInteractionNanos < 300_000_000L) {
            return true;
        }
        lastInteraction = interaction;
        lastInteractionNanos = now;
        PlacedGraffiti existing = find(serverKey, dimension, hit.getBlockPos(), hit.getSide());
        if (removalMode) {
            if (existing != null) {
                if (!isLocalOwner(client, existing)) {
                    notify(client, "§cЭто чужое граффити — удалить нельзя");
                    return true;
                }
                ONLINE.remove(key(serverKey, dimension, hit.getBlockPos(), hit.getSide()));
                PulseOnlineCosmetics.getInstance().publishGraffiti(
                        "delete", serverKey, dimension, hit.getBlockPos(), hit.getSide(), -1);
            }
        } else if (existing == null) {
            PlacedGraffiti placed = new PlacedGraffiti(serverKey, dimension, hit.getBlockPos(), hit.getSide(), activeId,
                    client.player == null ? null : client.player.getUuid().toString());
            ONLINE.put(key(serverKey, dimension, hit.getBlockPos(), hit.getSide()), placed);
            PulseOnlineCosmetics.getInstance().publishGraffiti(
                    "upsert", serverKey, dimension, hit.getBlockPos(), hit.getSide(), activeId);
        } else {
            notify(client, "§cНа этой поверхности уже есть граффити");
        }
        return true;
    }

    public static void register() {
        GraffitiRenderBridge.register();
    }

    public static void renderHud(DrawContext drawContext) {
            if (!isActive()) return;
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.currentScreen != null) return;
            CosmeticEntry selected = activeId < 0 ? null : CosmeticCatalog.byId(activeId);
            String message = removalMode
                    ? "§cОчиститель граффити: ПКМ — удалить граффити"
                    : "§e" + (selected == null ? "Граффити" : selected.name())
                    + ": ПКМ — поставить на блок";
            int x = (client.getWindow().getScaledWidth() - client.textRenderer.getWidth(message)) / 2;
            int y = client.getWindow().getScaledHeight() - 45;
            drawContext.drawTextWithShadow(client.textRenderer, message, x, y, 0xFFFFFF);
    }

    public static void renderWorld(MatrixStack matrices, VertexConsumerProvider providers) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.world == null || client.player == null) return;
            Vec3d cameraPos = VersionCompat.cameraPos(client);
            Vec3 camera = new Vec3(cameraPos.x, cameraPos.y, cameraPos.z);
            String dimension = PulseOnlineCosmetics.getInstance().renderDimension();
            String serverKey = PulseOnlineCosmetics.getInstance().renderServerKey();
            if (serverKey == null || dimension == null) return;

            int rendered = 0;
            for (PlacedGraffiti placed : ONLINE.values()) {
                if (!Objects.equals(placed.serverKey, serverKey) || !placed.dimension.equals(dimension)) continue;
                double dx = placed.pos.getX() + 0.5 - client.player.getX();
                double dy = placed.pos.getY() + 0.5 - client.player.getY();
                double dz = placed.pos.getZ() + 0.5 - client.player.getZ();
                if (dx * dx + dy * dy + dz * dz > RENDER_DISTANCE_SQUARED) continue;
                if (!CosmeticDisplaySettings.showOther(CosmeticCategory.GRAFFITI)
                        && !isLocalOwner(client, placed)) continue;
                CosmeticEntry entry = CosmeticCatalog.byId(placed.id);
                if (entry != null) {
                    render(entry, placed.pos, placed.face, matrices, providers, camera, 255,
                            WorldRenderer.getLightmapCoordinates(client.world, placed.pos.offset(placed.face)));
                    if (++rendered >= MAX_RENDERED_PER_FRAME) break;
                }
            }

            if (isActive() && client.crosshairTarget instanceof BlockHitResult hit
                    && hit.getType() == HitResult.Type.BLOCK) {
                CosmeticEntry entry = activeId < 0 ? null : CosmeticCatalog.byId(activeId);
                if (entry != null) render(entry, hit.getBlockPos(), hit.getSide(), matrices, providers, camera, 128,
                        WorldRenderer.getLightmapCoordinates(client.world, hit.getBlockPos().offset(hit.getSide())));
            }
    }

    public static void handleEscape(MinecraftClient client) {
        if (isActive() && client.currentScreen instanceof GameMenuScreen) {
            cancelMode();
            client.setScreen(new CosmeticsScreen(CosmeticCategory.GRAFFITI, 0));
        }
    }

    private static void render(CosmeticEntry entry, BlockPos pos, Direction face, MatrixStack matrices,
                               VertexConsumerProvider providers, Vec3 camera, int alpha, int light) {
        Identifier texture = entry.textureId();
        if (texture == null) return;
        float aspect = entry.textureWidth() > 0 && entry.textureHeight() > 0
                ? entry.textureWidth() / (float) entry.textureHeight() : 1f;
        float width = aspect >= 1f ? 0.90f : 0.90f * aspect;
        float height = aspect >= 1f ? 0.90f / aspect : 0.90f;
        float cx = pos.getX() + 0.5f, cy = pos.getY() + 0.5f, cz = pos.getZ() + 0.5f;
        float offset = 0.01f;
        float[] u = new float[3], v = new float[]{0f, 1f, 0f};
        switch (face) {
            case NORTH -> { cz -= 0.5f + offset; u[0] = 1f; }
            case SOUTH -> { cz += 0.5f + offset; u[0] = -1f; }
            case EAST -> { cx += 0.5f + offset; u[2] = -1f; }
            case WEST -> { cx -= 0.5f + offset; u[2] = 1f; }
            case UP -> { cy += 0.5f + offset; u[0] = 1f; v = new float[]{0f, 0f, -1f}; }
            case DOWN -> { cy -= 0.5f + offset; u[0] = 1f; v = new float[]{0f, 0f, 1f}; }
        }
        float hu = width / 2f, hv = height / 2f;
        matrices.push();
        matrices.translate(-camera.x, -camera.y, -camera.z);
        Matrix4f matrix = matrices.peek().getPositionMatrix();
        VertexConsumer vc = providers.getBuffer(VersionCompat.entityTranslucent(texture));
        vertex(vc, matrix, cx-u[0]*hu-v[0]*hv, cy-u[1]*hu-v[1]*hv, cz-u[2]*hu-v[2]*hv, 0, 1, alpha, light);
        vertex(vc, matrix, cx+u[0]*hu-v[0]*hv, cy+u[1]*hu-v[1]*hv, cz+u[2]*hu-v[2]*hv, 1, 1, alpha, light);
        vertex(vc, matrix, cx+u[0]*hu+v[0]*hv, cy+u[1]*hu+v[1]*hv, cz+u[2]*hu+v[2]*hv, 1, 0, alpha, light);
        vertex(vc, matrix, cx-u[0]*hu+v[0]*hv, cy-u[1]*hu+v[1]*hv, cz-u[2]*hu+v[2]*hv, 0, 0, alpha, light);
        matrices.pop();
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, float x, float y, float z, float u, float v, int alpha, int light) {
        vc.vertex(m, x, y, z).color(255, 255, 255, alpha).texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(0, 1, 0);
    }

    public static void replaceOnline(String serverKey, String dimension, JsonArray array) {
        ONLINE.entrySet().removeIf(entry -> {
            PlacedGraffiti value = entry.getValue();
            return Objects.equals(value.serverKey, serverKey) && value.dimension.equals(dimension);
        });
        if (array != null) {
            for (JsonElement element : array) {
                try {
                    JsonObject o = element.getAsJsonObject();
                    int id = o.get("graffitiId").getAsInt();
                    CosmeticEntry cosmetic = CosmeticCatalog.byId(id);
                    Direction face = parseDirection(o.get("face").getAsString());
                    if (cosmetic == null || cosmetic.category() != CosmeticCategory.GRAFFITI || face == null) continue;
                    BlockPos pos = new BlockPos(o.get("x").getAsInt(), o.get("y").getAsInt(), o.get("z").getAsInt());
                    PlacedGraffiti placed = new PlacedGraffiti(serverKey, dimension, pos, face, id,
                            optionalPlayerUuid(o));
                    ONLINE.put(key(serverKey, dimension, pos, face), placed);
                } catch (Throwable ignored) { }
            }
        }
    }

    public static void acceptOnlineEvent(JsonObject o) {
        try {
            String serverKey = o.get("serverKey").getAsString();
            String dimension = o.get("dimension").getAsString();
            Direction face = parseDirection(o.get("face").getAsString());
            if (face == null) return;
            BlockPos pos = new BlockPos(o.get("x").getAsInt(), o.get("y").getAsInt(), o.get("z").getAsInt());
            String key = key(serverKey, dimension, pos, face);
            if ("delete".equals(o.get("action").getAsString())) {
                ONLINE.remove(key);
                return;
            }
            int id = o.get("graffitiId").getAsInt();
            CosmeticEntry cosmetic = CosmeticCatalog.byId(id);
            if (cosmetic != null && cosmetic.category() == CosmeticCategory.GRAFFITI) {
                ONLINE.put(key, new PlacedGraffiti(serverKey, dimension, pos, face, id,
                        optionalPlayerUuid(o)));
            }
        } catch (Throwable ignored) { }
    }

    private static PlacedGraffiti find(String serverKey, String dimension, BlockPos pos, Direction face) {
        return ONLINE.get(key(serverKey, dimension, pos, face));
    }

    private static String key(String serverKey, String dimension, BlockPos pos, Direction face) {
        return String.valueOf(serverKey) + '|' + dimension + '|' + pos.getX() + '|'
                + pos.getY() + '|' + pos.getZ() + '|' + face.asString();
    }

    private static Direction parseDirection(String value) {
        try { return Direction.valueOf(value.toUpperCase(Locale.ROOT)); }
        catch (RuntimeException ignored) { return null; }
    }

    private static boolean isLocalOwner(MinecraftClient client, PlacedGraffiti placed) {
        return placed.playerUuid != null && client.player != null
                && placed.playerUuid.equalsIgnoreCase(client.player.getUuid().toString());
    }

    private static String optionalPlayerUuid(JsonObject object) {
        return object.has("playerUuid") && !object.get("playerUuid").isJsonNull()
                ? object.get("playerUuid").getAsString() : null;
    }

    private static void notify(MinecraftClient client, String message) {
        if (client.player != null) client.player.sendMessage(Text.literal(message), true);
    }

    private record PlacedGraffiti(String serverKey, String dimension, BlockPos pos, Direction face, int id,
                                  String playerUuid) {}
    private record Vec3(double x, double y, double z) {}
    private GraffitiManager() {}
}
