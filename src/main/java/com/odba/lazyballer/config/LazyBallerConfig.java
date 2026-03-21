package com.odba.lazyballer.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;

public class LazyBallerConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final File CONFIG_FILE = new File(FabricLoader.getInstance().getConfigDir().toFile(),
            "lazyballer.json");

    public boolean enabled = true;
    public boolean instantWarp = false;
    public int acceptKeyCode = GLFW.GLFW_KEY_F6;
    public int declineKeyCode = GLFW.GLFW_KEY_F7;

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
                instance = GSON.fromJson(reader, LazyBallerConfig.class);
            } catch (Exception e) {
                e.printStackTrace();
                instance = new LazyBallerConfig();
            }
        } else {
            instance = new LazyBallerConfig();
            save(); // Create the initial file
        }
    }

    public static void save() {
        try {
            if (!CONFIG_FILE.getParentFile().exists()) {
                CONFIG_FILE.getParentFile().mkdirs();
            }
            try (FileWriter writer = new FileWriter(CONFIG_FILE)) {
                GSON.toJson(instance, writer);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
