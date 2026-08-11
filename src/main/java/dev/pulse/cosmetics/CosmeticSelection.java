package dev.pulse.cosmetics;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.EnumMap;
import java.util.Map;

public final class CosmeticSelection {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("pulse_cosmetics.json");
    private static final Map<CosmeticCategory, Integer> SELECTED = new EnumMap<>(CosmeticCategory.class);

    static {
        load();
    }

    public static int get(CosmeticCategory category) {
        return SELECTED.getOrDefault(category, -1);
    }

    public static CosmeticEntry getEntry(CosmeticCategory category) {
        return CosmeticCatalog.byId(get(category));
    }

    public static boolean isSelected(CosmeticEntry entry) {
        return entry != null && get(entry.category()) == entry.id();
    }

    public static void toggle(CosmeticEntry entry) {
        if (entry == null) return;
        boolean wasSelected = isSelected(entry);
        if (wasSelected) {
            SELECTED.remove(entry.category());
        } else {
            SELECTED.put(entry.category(), entry.id());
            CosmeticWarmup.warm(entry);
        }
        save();
        PulseOnlineCosmetics.getInstance().publishLocalState();

        if (entry.category() == CosmeticCategory.GRAFFITI) {
            GraffitiManager.beginPlacement(entry.id());
        }
    }

    public static void clear(CosmeticCategory category) {
        SELECTED.remove(category);
        save();
        PulseOnlineCosmetics.getInstance().publishLocalState();
    }

    private static void load() {
        SELECTED.clear();
        if (!Files.exists(FILE)) {
            // Keep the cosmetic used during development selected by default.
            SELECTED.put(CosmeticCategory.WINGS, 136);
            return;
        }
        try {
            JsonObject root = JsonParser.parseString(Files.readString(FILE, StandardCharsets.UTF_8)).getAsJsonObject();
            for (CosmeticCategory category : CosmeticCategory.values()) {
                String key = category.name().toLowerCase();
                if (root.has(key) && root.get(key).isJsonPrimitive()) {
                    int id = root.get(key).getAsInt();
                    CosmeticEntry entry = CosmeticCatalog.byId(id);
                    if (entry != null && entry.category() == category) {
                        SELECTED.put(category, id);
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            JsonObject root = new JsonObject();
            for (Map.Entry<CosmeticCategory, Integer> e : SELECTED.entrySet()) {
                root.addProperty(e.getKey().name().toLowerCase(), e.getValue());
            }
            Files.writeString(FILE, GSON.toJson(root), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException ignored) {
        }
    }

    private CosmeticSelection() {
    }
}
