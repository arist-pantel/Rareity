package com.aristomenis.rareity.client.settings;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Properties;

public final class AnimationSettings {
    private static final Logger LOGGER = LoggerFactory.getLogger("rareity");
    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("rareity.properties");
    private final Properties values = new Properties();
    private boolean dirty;

    public AnimationSettings() {
        if (Files.notExists(file)) return;
        var loaded = new Properties();
        try (var input = Files.newInputStream(file)) {
            loaded.load(input);
            values.putAll(loaded);
        } catch (IOException | IllegalArgumentException exception) {
            LOGGER.warn("Could not read Rareity settings", exception);
        }
    }

    public boolean enabled(AnimationEvent event) {
        return toggle("enabled") && toggle(key(event, "enabled"));
    }

    public boolean toggle(String key) {
        return !"false".equalsIgnoreCase(values.getProperty(key));
    }

    public void setToggle(String key, boolean enabled) {
        values.setProperty(key, Boolean.toString(enabled));
        dirty = true;
    }

    public double number(String key, double fallback, double min, double max) {
        try {
            double value = Double.parseDouble(values.getProperty(key, Double.toString(fallback)));
            return Double.isFinite(value) ? Math.clamp(value, min, max) : fallback;
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    public void setNumber(String key, double value) {
        values.setProperty(key, Double.toString(value));
        dirty = true;
    }

    public Playback playback(AnimationEvent event) {
        double speed = number(key(event, "speed"), 1, 0.5, 2);
        double hold = number(key(event, "hold"), event.defaultHold, 1.5, 10);
        double volume = number("volume", 1, 0, 1) * number(key(event, "volume"), 1, 0, 1);
        if (!toggle("sound") || !toggle(key(event, "sound"))) volume = 0;
        return new Playback(speed, hold * speed, (float) volume);
    }

    public record Playback(double speed, double holdOnTimeline, float volume) {}

    public static String key(AnimationEvent event, String name) {
        return event.name().toLowerCase(Locale.ROOT) + "." + name;
    }

    public void reset() {
        values.clear();
        dirty = true;
    }

    public boolean save() {
        if (!dirty) return true;
        Path temporary = null;
        try {
            Files.createDirectories(file.getParent());
            temporary = Files.createTempFile(file.getParent(), "rareity-", ".tmp");
            try (var output = Files.newOutputStream(temporary)) {
                values.store(output, "Rareity animation settings");
            }
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
            dirty = false;
            return true;
        } catch (IOException exception) {
            LOGGER.warn("Could not save Rareity settings", exception);
            return false;
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException exception) {
                    LOGGER.debug("Could not remove temporary Rareity settings", exception);
                }
            }
        }
    }
}
