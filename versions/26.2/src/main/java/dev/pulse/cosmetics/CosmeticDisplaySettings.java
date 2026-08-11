package dev.pulse.cosmetics;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** Local-only visibility preferences for cosmetics equipped by other players. */
public final class CosmeticDisplaySettings {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir()
            .resolve("pulse_cosmetics_display.json");
    private static boolean showOtherWings = true;
    private static boolean showOtherCapes = true;
    private static boolean showOtherHats = true;
    private static boolean showOtherBodywear = true;
    private static boolean showOtherPets = true;
    private static boolean showOtherGraffiti = true;

    static { load(); }

    public static boolean showOther(CosmeticCategory category) {
        return switch (category) {
            case WINGS -> showOtherWings;
            case CAPE -> showOtherCapes;
            case HAT -> showOtherHats;
            case BODYWEAR -> showOtherBodywear;
            case PET -> showOtherPets;
            case GRAFFITI -> showOtherGraffiti;
        };
    }

    public static void toggleOther(CosmeticCategory category) {
        switch (category) {
            case WINGS -> showOtherWings = !showOtherWings;
            case CAPE -> showOtherCapes = !showOtherCapes;
            case HAT -> showOtherHats = !showOtherHats;
            case BODYWEAR -> showOtherBodywear = !showOtherBodywear;
            case PET -> showOtherPets = !showOtherPets;
            case GRAFFITI -> showOtherGraffiti = !showOtherGraffiti;
        }
        save();
    }

    private static void load() {
        if (!Files.isRegularFile(FILE)) return;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(FILE, StandardCharsets.UTF_8)).getAsJsonObject();
            if (root.has("showOtherWings")) showOtherWings = root.get("showOtherWings").getAsBoolean();
            if (root.has("showOtherCapes")) showOtherCapes = root.get("showOtherCapes").getAsBoolean();
            if (root.has("showOtherHats")) showOtherHats = root.get("showOtherHats").getAsBoolean();
            if (root.has("showOtherBodywear")) showOtherBodywear = root.get("showOtherBodywear").getAsBoolean();
            if (root.has("showOtherPets")) showOtherPets = root.get("showOtherPets").getAsBoolean();
            if (root.has("showOtherGraffiti")) showOtherGraffiti = root.get("showOtherGraffiti").getAsBoolean();
        } catch (Throwable ignored) { }
    }

    private static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            JsonObject root = new JsonObject();
            root.addProperty("showOtherWings", showOtherWings);
            root.addProperty("showOtherCapes", showOtherCapes);
            root.addProperty("showOtherHats", showOtherHats);
            root.addProperty("showOtherBodywear", showOtherBodywear);
            root.addProperty("showOtherPets", showOtherPets);
            root.addProperty("showOtherGraffiti", showOtherGraffiti);
            Files.writeString(FILE, GSON.toJson(root), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException ignored) { }
    }

    private CosmeticDisplaySettings() { }
}
