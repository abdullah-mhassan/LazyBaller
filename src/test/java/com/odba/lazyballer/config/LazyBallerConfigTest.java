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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class LazyBallerConfigTest {

    @TempDir
    Path tempDir;

    @Test
    void createsDefaultConfigWhenFileDoesNotExist() {
        Path configPath = tempDir.resolve("nested/lazyballer.json");
        LazyBallerConfig config = LazyBallerConfig.load(configPath);
        assertNotNull(config);
        assertTrue(config.enabled);
        assertTrue(config.checkForUpdates);
        assertTrue(config.notifyBetaUpdates);
        assertTrue(Files.exists(configPath));
    }

    @Test
    void newConfigInstanceDefaultsUpdateCheckerAndBetaUpdatesOn() {
        LazyBallerConfig config = new LazyBallerConfig();
        assertTrue(config.enabled);
        assertTrue(config.checkForUpdates);
        assertTrue(config.notifyBetaUpdates);
    }

    @Test
    void savesAndLoadsEnabledFlag() {
        Path configPath = tempDir.resolve("lazyballer.json");
        LazyBallerConfig config = new LazyBallerConfig();
        config.enabled = false;
        LazyBallerConfig.save(config, configPath);

        LazyBallerConfig reloaded = LazyBallerConfig.load(configPath);
        assertNotNull(reloaded);
        assertFalse(reloaded.enabled);
    }

    @Test
    void savesAndLoadsUpdateCheckerFlags() {
        Path configPath = tempDir.resolve("lazyballer.json");
        LazyBallerConfig config = new LazyBallerConfig();
        config.checkForUpdates = false;
        config.notifyBetaUpdates = false;
        LazyBallerConfig.save(config, configPath);

        LazyBallerConfig reloaded = LazyBallerConfig.load(configPath);
        assertNotNull(reloaded);
        assertTrue(reloaded.enabled);
        assertFalse(reloaded.checkForUpdates);
        assertFalse(reloaded.notifyBetaUpdates);
    }

    @Test
    void savesAndLoadsUpdateCheckerFlagsIndependentlyOfEnabled() {
        Path configPath = tempDir.resolve("lazyballer.json");
        LazyBallerConfig config = new LazyBallerConfig();
        config.enabled = false;
        config.checkForUpdates = true;
        config.notifyBetaUpdates = false;
        LazyBallerConfig.save(config, configPath);

        LazyBallerConfig reloaded = LazyBallerConfig.load(configPath);
        assertNotNull(reloaded);
        assertFalse(reloaded.enabled);
        assertTrue(reloaded.checkForUpdates);
        assertFalse(reloaded.notifyBetaUpdates);
    }

    @Test
    void preservesExplicitBetaUpdatesFalseOnLoadAndReload() throws Exception {
        Path configPath = tempDir.resolve("lazyballer.json");
        Files.writeString(configPath, """
                {
                  "enabled": true,
                  "checkForUpdates": true,
                  "notifyBetaUpdates": false
                }
                """, StandardCharsets.UTF_8);

        LazyBallerConfig loaded = LazyBallerConfig.load(configPath);
        assertFalse(loaded.notifyBetaUpdates);

        LazyBallerConfig.save(loaded, configPath);
        LazyBallerConfig reloaded = LazyBallerConfig.load(configPath);
        assertFalse(reloaded.notifyBetaUpdates);
    }

    @Test
    void savesCreatesNestedParentDirectories() {
        Path configPath = tempDir.resolve("deep/nested/dir/lazyballer.json");
        LazyBallerConfig config = new LazyBallerConfig();
        config.enabled = false;

        LazyBallerConfig.save(config, configPath);

        assertTrue(Files.exists(configPath));
        LazyBallerConfig reloaded = LazyBallerConfig.load(configPath);
        assertFalse(reloaded.enabled);
    }

    @Test
    void fallsBackToDefaultOnEmptyFile() throws Exception {
        Path configPath = tempDir.resolve("lazyballer.json");
        Files.writeString(configPath, "", StandardCharsets.UTF_8);

        LazyBallerConfig config = LazyBallerConfig.load(configPath);
        assertNotNull(config);
        assertTrue(config.enabled);
        assertTrue(config.checkForUpdates);
        assertTrue(config.notifyBetaUpdates);
    }

    @Test
    void fallsBackToDefaultOnJsonNullLiteral() throws Exception {
        Path configPath = tempDir.resolve("lazyballer.json");
        Files.writeString(configPath, "null", StandardCharsets.UTF_8);

        LazyBallerConfig config = LazyBallerConfig.load(configPath);
        assertNotNull(config);
        assertTrue(config.enabled);
        assertTrue(config.checkForUpdates);
        assertTrue(config.notifyBetaUpdates);
    }

    @Test
    void fallsBackToDefaultOnMalformedJson() throws Exception {
        Path configPath = tempDir.resolve("lazyballer.json");
        Files.writeString(configPath, "{ broken json", StandardCharsets.UTF_8);

        LazyBallerConfig config = LazyBallerConfig.load(configPath);
        assertNotNull(config);
        assertTrue(config.enabled);
        assertTrue(config.checkForUpdates);
        assertTrue(config.notifyBetaUpdates);
    }

    @Test
    void fallsBackToDefaultOnNonObjectJson() throws Exception {
        Path configPath = tempDir.resolve("lazyballer.json");
        Files.writeString(configPath, "[1, 2, 3]", StandardCharsets.UTF_8);

        LazyBallerConfig config = LazyBallerConfig.load(configPath);
        assertNotNull(config);
        assertTrue(config.enabled);
        assertTrue(config.checkForUpdates);
        assertTrue(config.notifyBetaUpdates);
    }

    @Test
    void loadsLegacyJsonMissingUpdateFieldsWithDefaults() throws Exception {
        Path configPath = tempDir.resolve("lazyballer.json");
        Files.writeString(configPath, """
                {
                  "enabled": false
                }
                """, StandardCharsets.UTF_8);

        LazyBallerConfig config = LazyBallerConfig.load(configPath);
        assertNotNull(config);
        assertFalse(config.enabled);
        assertTrue(config.checkForUpdates);
        assertTrue(config.notifyBetaUpdates);
    }

    @Test
    void loadsLegacyV1ConfigPreservingEnabledAndIgnoringRemovedFields() throws Exception {
        Path configPath = tempDir.resolve("lazyballer.json");
        Files.writeString(configPath, """
                {
                  "enabled": false,
                  "instantWarp": true,
                  "acceptKeyCode": 295,
                  "declineKeyCode": 296
                }
                """, StandardCharsets.UTF_8);

        LazyBallerConfig config = LazyBallerConfig.load(configPath);
        assertNotNull(config);
        assertFalse(config.enabled);
        assertTrue(config.checkForUpdates);
        assertTrue(config.notifyBetaUpdates);
    }

    @Test
    void loadsLegacyV1ConfigWithoutEnabledFieldDefaultsToTrue() throws Exception {
        Path configPath = tempDir.resolve("lazyballer.json");
        Files.writeString(configPath, """
                {
                  "instantWarp": true,
                  "acceptKeyCode": 295,
                  "declineKeyCode": 296
                }
                """, StandardCharsets.UTF_8);

        LazyBallerConfig config = LazyBallerConfig.load(configPath);
        assertNotNull(config);
        assertTrue(config.enabled);
        assertTrue(config.checkForUpdates);
        assertTrue(config.notifyBetaUpdates);
    }

    @Test
    void handlesNullPathAndNullConfigSafely() {
        LazyBallerConfig loaded = LazyBallerConfig.load(null);
        assertNotNull(loaded);
        assertTrue(loaded.enabled);
        assertTrue(loaded.checkForUpdates);
        assertTrue(loaded.notifyBetaUpdates);

        assertDoesNotThrow(() -> LazyBallerConfig.save(new LazyBallerConfig(), null));

        Path configPath = tempDir.resolve("null-config/lazyballer.json");
        assertDoesNotThrow(() -> LazyBallerConfig.save(null, configPath));
        assertTrue(Files.exists(configPath));
        LazyBallerConfig reloaded = LazyBallerConfig.load(configPath);
        assertTrue(reloaded.enabled);
        assertTrue(reloaded.checkForUpdates);
        assertTrue(reloaded.notifyBetaUpdates);
    }

    @Test
    void handlesUnwritablePathWithoutThrowing() throws Exception {
        Path blockingFile = tempDir.resolve("not-a-directory");
        Files.writeString(blockingFile, "occupied", StandardCharsets.UTF_8);
        Path unreachableConfig = blockingFile.resolve("lazyballer.json");

        LazyBallerConfig config = new LazyBallerConfig();
        config.enabled = false;
        assertDoesNotThrow(() -> LazyBallerConfig.save(config, unreachableConfig));

        LazyBallerConfig loaded = LazyBallerConfig.load(unreachableConfig);
        assertNotNull(loaded);
        assertTrue(loaded.enabled);
        assertTrue(loaded.checkForUpdates);
        assertTrue(loaded.notifyBetaUpdates);
    }
}
