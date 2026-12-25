package dev.pupsilandia.paintings.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import dev.pupsilandia.paintings.PaintingLighting;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashSet;
import java.util.List;

final class PaintClientSettings {
    static final int MAX_RECENT_COLORS = 8;
    static final int ZOOM_STEP_INCREMENT = 5;
    static final int MAX_ZOOM_STEP_PERCENT = 50;
    private static final String REMEMBER_KEY = "rememberRecentColors";
    private static final String COLORS_KEY = "recentColors";
    private static final String GLOW_LEVEL_KEY = "glowLevel";
    private static final String GLOW_EMITS_KEY = "glowEmitsLight";
    private static final String GLOW_EMISSION_LEVEL_KEY = "glowEmissionLevel";
    private static final String ZOOM_STEP_KEY = "zoomStepPercent";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("pupsipaintings-client.json");
    private static final PaintingLighting DEFAULT_GLOW = new PaintingLighting(true, PaintingLighting.MAX_LEVEL, 14);
    private static final Settings DEFAULTS = new Settings(false, List.of(), DEFAULT_GLOW, 5);

    private static Settings settings = load();
    private static boolean retryPending;

    private PaintClientSettings() {
    }

    static synchronized boolean rememberRecentColors() {
        return settings.remember;
    }

    static synchronized List<Integer> savedRecentColors() {
        return settings.colors;
    }

    static synchronized void setRememberRecentColors(boolean remember, List<Integer> currentColors) {
        settings = new Settings(remember, remember ? recentCopy(currentColors) : List.of(), settings.glowDefaults,
                settings.zoomStepPercent);
        retryPending = !save();
    }

    static synchronized void updateRecentColors(List<Integer> colors) {
        if (!settings.remember) {
            return;
        }
        List<Integer> recent = recentCopy(colors);
        if (settings.colors.equals(recent) && !retryPending) {
            return;
        }
        settings = new Settings(true, recent, settings.glowDefaults, settings.zoomStepPercent);
        retryPending = !save();
    }

    static synchronized PaintingLighting glowDefaults() {
        return settings.glowDefaults;
    }

    static synchronized int zoomStepPercent() {
        return settings.zoomStepPercent;
    }

    static synchronized double zoomMultiplier() {
        return 1 + settings.zoomStepPercent / 100.0;
    }

    static synchronized void setEditorDefaults(int level, int emissionLevel, int zoomStepPercent) {
        PaintingLighting glowDefaults = new PaintingLighting(true, level, emissionLevel);
        int zoomStep = normalizeZoomStep(zoomStepPercent);
        if (settings.glowDefaults.equals(glowDefaults) && settings.zoomStepPercent == zoomStep && !retryPending) {
            return;
        }
        settings = new Settings(settings.remember, settings.colors, glowDefaults, zoomStep);
        retryPending = !save();
    }

    private static Settings load() {
        try (var reader = Files.newBufferedReader(FILE)) {
            JsonElement parsed = JsonParser.parseReader(reader);
            if (!parsed.isJsonObject()) {
                return DEFAULTS;
            }
            JsonObject data = parsed.getAsJsonObject();
            boolean remember = readBoolean(data, REMEMBER_KEY);
            List<Integer> colors = remember ? readColors(data.get(COLORS_KEY)) : List.of();
            int level = readInteger(data.get(GLOW_LEVEL_KEY), DEFAULT_GLOW.level());
            int emissionLevel = readEmissionLevel(data, level);
            PaintingLighting glowDefaults = new PaintingLighting(true, level, emissionLevel);
            int zoomStep = normalizeZoomStep(readInteger(data.get(ZOOM_STEP_KEY), DEFAULTS.zoomStepPercent));
            return new Settings(remember, colors, glowDefaults, zoomStep);
        } catch (NoSuchFileException ignored) {
            return DEFAULTS;
        } catch (IOException | JsonParseException | SecurityException error) {
            LOGGER.warn("Could not read PupsiPaintings client settings", error);
            return DEFAULTS;
        }
    }

    private static boolean readBoolean(JsonObject data, String key) {
        JsonElement element = data.get(key);
        return element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isBoolean()
                && element.getAsBoolean();
    }

    private static int readEmissionLevel(JsonObject data, int canvasLevel) {
        JsonElement legacyEmits = data.get(GLOW_EMITS_KEY);
        JsonElement emission = data.get(GLOW_EMISSION_LEVEL_KEY);
        if (legacyEmits != null && legacyEmits.isJsonPrimitive() && legacyEmits.getAsJsonPrimitive().isBoolean()) {
            // Legacy profiles could keep a nonzero level while the switch was off.
            return legacyEmits.getAsBoolean() ? readInteger(emission, canvasLevel) : 0;
        }
        return readInteger(emission, DEFAULT_GLOW.emissionLevel());
    }

    private static int readInteger(JsonElement number, int fallback) {
        if (number != null && number.isJsonPrimitive() && number.getAsJsonPrimitive().isNumber()) {
            try {
                return number.getAsBigDecimal().intValueExact();
            } catch (ArithmeticException | NumberFormatException ignored) {
                // Numeric settings use whole values.
            }
        }
        return fallback;
    }

    private static int normalizeZoomStep(int percent) {
        int bounded = Math.max(ZOOM_STEP_INCREMENT, Math.min(MAX_ZOOM_STEP_PERCENT, percent));
        return Math.round(bounded / (float) ZOOM_STEP_INCREMENT) * ZOOM_STEP_INCREMENT;
    }

    private static List<Integer> readColors(JsonElement storedColors) {
        var colors = new LinkedHashSet<Integer>();
        if (storedColors != null && storedColors.isJsonArray()) {
            for (JsonElement color : storedColors.getAsJsonArray()) {
                if (color.isJsonPrimitive() && color.getAsJsonPrimitive().isNumber()) {
                    try {
                        colors.add(color.getAsBigDecimal().intValueExact());
                    } catch (ArithmeticException | NumberFormatException ignored) {
                        // A recent color must be a complete 32-bit ARGB integer.
                    }
                }
                if (colors.size() == MAX_RECENT_COLORS) {
                    break;
                }
            }
        }
        return List.copyOf(colors);
    }

    private static List<Integer> recentCopy(List<Integer> source) {
        var colors = new LinkedHashSet<Integer>();
        for (Integer color : source) {
            if (color != null) {
                colors.add(color);
            }
            if (colors.size() == MAX_RECENT_COLORS) {
                break;
            }
        }
        return List.copyOf(colors);
    }

    private static boolean save() {
        var data = new JsonObject();
        data.addProperty(REMEMBER_KEY, settings.remember);
        data.addProperty(GLOW_LEVEL_KEY, settings.glowDefaults.level());
        data.addProperty(GLOW_EMISSION_LEVEL_KEY, settings.glowDefaults.emissionLevel());
        data.addProperty(ZOOM_STEP_KEY, settings.zoomStepPercent);
        if (settings.remember) {
            var colors = new JsonArray();
            settings.colors.forEach(colors::add);
            data.add(COLORS_KEY, colors);
        }

        try {
            Path folder = Files.createDirectories(FILE.getParent());
            Path temporary = Files.createTempFile(folder, "pupsipaintings-client-", ".tmp");
            try {
                Files.writeString(temporary, GSON.toJson(data) + System.lineSeparator());
                try {
                    Files.move(temporary, FILE, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException ignored) {
                    Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temporary);
            }
            return true;
        } catch (IOException | SecurityException error) {
            LOGGER.warn("Could not save PupsiPaintings client settings", error);
            return false;
        }
    }

    private record Settings(boolean remember, List<Integer> colors, PaintingLighting glowDefaults, int zoomStepPercent) {
    }
}
