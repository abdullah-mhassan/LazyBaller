/*
 * Copyright (C) 2026 Odba
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.odba.lazyballer.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonIOException;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class LazyBallerConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("lazyballer");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public boolean enabled = true;
    public boolean checkForUpdates = true;
    public boolean notifyBetaUpdates = false;

    private static LazyBallerConfig instance;

    private static Path defaultConfigPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("lazyballer.json");
    }

    public static LazyBallerConfig getInstance() {
        if (instance == null) {
            load();
        }
        return instance;
    }

    public static void load() {
        instance = load(defaultConfigPath());
    }

    public static void save() {
        if (instance == null) {
            instance = new LazyBallerConfig();
        }
        save(instance, defaultConfigPath());
    }

    public static LazyBallerConfig load(Path configPath) {
        if (configPath == null) {
            LOGGER.warn("LazyBaller config path is null, using defaults");
            return new LazyBallerConfig();
        }

        if (Files.exists(configPath)) {
            try (BufferedReader reader = Files.newBufferedReader(configPath, StandardCharsets.UTF_8)) {
                LazyBallerConfig loaded = GSON.fromJson(reader, LazyBallerConfig.class);
                if (loaded == null) {
                    LOGGER.warn("LazyBaller config at {} was empty or null, using defaults", configPath);
                    return new LazyBallerConfig();
                }
                return loaded;
            } catch (Exception e) {
                LOGGER.warn("Failed to load LazyBaller config from {}, using defaults", configPath, e);
                return new LazyBallerConfig();
            }
        }

        LazyBallerConfig defaults = new LazyBallerConfig();
        save(defaults, configPath);
        return defaults;
    }

    public static void save(LazyBallerConfig config, Path configPath) {
        if (configPath == null) {
            LOGGER.warn("LazyBaller config path is null, skipping save");
            return;
        }

        LazyBallerConfig toSave = config != null ? config : new LazyBallerConfig();
        try {
            Path parent = configPath.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (BufferedWriter writer = Files.newBufferedWriter(configPath, StandardCharsets.UTF_8)) {
                GSON.toJson(toSave, writer);
            }
        } catch (IOException | JsonIOException e) {
            LOGGER.warn("Failed to save LazyBaller config to {}", configPath, e);
        }
    }
}
