package com.odba.lazyballer.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;

public class LazyBallerConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("lazyballer");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final File CONFIG_FILE = new File(FabricLoader.getInstance().getConfigDir().toFile(),
            "lazyballer.json");

    public boolean enabled = true;

    private static LazyBallerConfig instance;

    public static LazyBallerConfig getInstance() {
        if (instance == null) {
            load();
        }
        return instance;
    }

    public static void load() {
        if (CONFIG_FILE.exists()) {
            try (FileReader reader = new FileReader(CONFIG_FILE)) {
                LazyBallerConfig loaded = GSON.fromJson(reader, LazyBallerConfig.class);
                instance = loaded != null ? loaded : new LazyBallerConfig();
            } catch (Exception e) {
                LOGGER.error("Failed to load LazyBaller config, using defaults", e);
                instance = new LazyBallerConfig();
            }
        } else {
            instance = new LazyBallerConfig();
            save(); // Create the initial file
        }
    }

    public static void save() {
        if (instance == null) {
            instance = new LazyBallerConfig();
        }
        try {
            File parentDir = CONFIG_FILE.getParentFile();
            if (parentDir != null && !parentDir.exists()) {
                parentDir.mkdirs();
            }
            try (FileWriter writer = new FileWriter(CONFIG_FILE)) {
                GSON.toJson(instance, writer);
            }
        } catch (IOException e) {
            LOGGER.error("Failed to save LazyBaller config", e);
        }
    }
}
