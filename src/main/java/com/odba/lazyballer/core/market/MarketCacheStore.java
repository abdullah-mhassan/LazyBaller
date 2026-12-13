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

package com.odba.lazyballer.core.market;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

public final class MarketCacheStore {

    private static final Logger LOGGER = LoggerFactory.getLogger("lazyballer");
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    public static boolean isFresh(MarketSnapshot snapshot, long ttlMillis, long nowMillis) {
        return snapshot != null
                && !snapshot.stale()
                && !snapshot.isEmpty()
                && ttlMillis > 0
                && (nowMillis - snapshot.fetchedAtMillis()) < ttlMillis
                && nowMillis >= snapshot.fetchedAtMillis();
    }

    public Optional<MarketSnapshot> load(Path cacheFile) {
        if (cacheFile == null) {
            LOGGER.warn("Market cache path is null, skipping load");
            return Optional.empty();
        }
        if (!Files.exists(cacheFile)) {
            return Optional.empty();
        }
        try (BufferedReader reader = Files.newBufferedReader(cacheFile, StandardCharsets.UTF_8)) {
            MarketSnapshot loaded = GSON.fromJson(reader, MarketSnapshot.class);
            if (loaded == null) {
                LOGGER.warn("Market cache at {} was empty or null", cacheFile);
                return Optional.empty();
            }
            return Optional.of(loaded);
        } catch (Exception e) {
            LOGGER.warn("Failed to load market cache from {}", cacheFile, e);
            return Optional.empty();
        }
    }

    public void save(MarketSnapshot snapshot, Path cacheFile) {
        if (snapshot == null || cacheFile == null) {
            LOGGER.warn("Skipping market cache save because snapshot or path is null");
            return;
        }
        try {
            Path parent = cacheFile.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (BufferedWriter writer = Files.newBufferedWriter(cacheFile, StandardCharsets.UTF_8)) {
                GSON.toJson(snapshot, writer);
            }
        } catch (Exception e) {
            LOGGER.warn("Failed to save market cache to {}", cacheFile, e);
        }
    }
}
