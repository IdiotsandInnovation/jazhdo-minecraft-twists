package com.itsjaz.fabric;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import net.fabricmc.loader.api.FabricLoader;

public final class MinecraftTwistsConfig {
    public static final String[] TWISTS = {
        "random_chunks",
        "single_crafting_recipes",
        "floor_is_held_block",
        "walking_enchants_items",
        "placed_block_replaces_chunk",
        "step_on_a_letter",
        "block_trail",
        "inventory_shuffle",
        "random_item_gift",
        "morph_into_killed",
        "random_drops"
    };

    private static final Properties VALUES = load();

    private MinecraftTwistsConfig() {
    }

    public static boolean get(String key) {
        return Boolean.parseBoolean(VALUES.getProperty(key, "false"));
    }

    public static void set(String key, boolean value) {
        VALUES.setProperty(key, Boolean.toString(value));
        save();
    }

    public static String getString(String key, String defaultValue) {
        return VALUES.getProperty(key, defaultValue);
    }

    public static void setString(String key, String value) {
        VALUES.setProperty(key, value);
        save();
    }

    public static double getDouble(String key, double defaultValue) {
        try {
            return Double.parseDouble(VALUES.getProperty(key, Double.toString(defaultValue)));
        } catch (NumberFormatException error) {
            return defaultValue;
        }
    }

    public static void setDouble(String key, double value) {
        VALUES.setProperty(key, Double.toString(value));
        save();
    }

    private static Properties load() {
        Properties properties = new Properties();
        Path path = FabricLoader.getInstance().getConfigDir().resolve("minecrafttwists.properties");
        if (Files.exists(path)) {
            try (var reader = Files.newBufferedReader(path)) {
                properties.load(reader);
            } catch (IOException error) {
                System.err.println("[Minecraft Twists] Could not load Fabric config: " + error.getMessage());
            }
        }
        return properties;
    }

    private static void save() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("minecrafttwists.properties");
        try {
            Files.createDirectories(path.getParent());
            try (var writer = Files.newBufferedWriter(path)) {
                VALUES.store(writer, "Minecraft Twists settings");
            }
        } catch (IOException error) {
            System.err.println("[Minecraft Twists] Could not save Fabric config: " + error.getMessage());
        }
    }
}
