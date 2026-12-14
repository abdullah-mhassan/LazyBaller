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

import com.odba.lazyballer.core.ad.AdDeliveryMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
        assertEquals(LazyBallerConfig.CURRENT_CONFIG_VERSION, config.configVersion);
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
    void newConfigInstancePopulatesAllV020Defaults() {
        LazyBallerConfig config = new LazyBallerConfig();

        assertEquals(AdDeliveryMode.CHAT_PREFILL, config.adDeliveryMode);
        assertEquals("500m", config.adBudget);
        assertEquals("", config.adIgnOverride);
        assertEquals("5m", config.adMin);
        assertEquals("500m", config.adMax);
        assertEquals("no skins/dyes", config.adRules);
        assertEquals(15, config.adCooldownSeconds);

        assertNotNull(config.adTemplates);
        assertEquals(3, config.adTemplates.size());
        assertEquals(3, config.adTemplates.stream().distinct().count());
        assertTrue(config.adTemplates.stream().allMatch(t ->
                t.contains("{budget}") && t.contains("{min}") && t.contains("{rules}")
                        && (t.contains("/visit me") || t.contains("/visit {ign}"))));

        assertTrue(config.visitorAlertSound);
        assertNotNull(config.blacklistedPlayers);
        assertTrue(config.blacklistedPlayers.isEmpty());
        assertFalse(config.focusModeEnabled);

        assertNotNull(config.quickReplies);
        assertEquals(List.of("noskins", "nomani", "offer", "pass"), new ArrayList<>(config.quickReplies.keySet()));
        assertTrue(config.quickReplies.values().stream().allMatch(v -> v != null && !v.isBlank()));
    }

    @Test
    void adDeliveryModeProvidesDisplayNamesAndCycles() {
        assertEquals("Chat Pre-fill", AdDeliveryMode.CHAT_PREFILL.displayName());
        assertEquals("Clipboard", AdDeliveryMode.CLIPBOARD.displayName());
        assertEquals(AdDeliveryMode.CLIPBOARD, AdDeliveryMode.CHAT_PREFILL.next());
        assertEquals(AdDeliveryMode.CHAT_PREFILL, AdDeliveryMode.CLIPBOARD.next());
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
                  "configVersion": 2,
                  "enabled": true,
                  "checkForUpdates": true,
                  "notifyBetaUpdates": false
                }
                """, StandardCharsets.UTF_8);

        LazyBallerConfig loaded = LazyBallerConfig.load(configPath);
        assertFalse(loaded.notifyBetaUpdates);
        assertEquals(LazyBallerConfig.CURRENT_CONFIG_VERSION, loaded.configVersion);

        LazyBallerConfig.save(loaded, configPath);
        LazyBallerConfig reloaded = LazyBallerConfig.load(configPath);
        assertFalse(reloaded.notifyBetaUpdates);
        assertEquals(LazyBallerConfig.CURRENT_CONFIG_VERSION, reloaded.configVersion);
    }

    @Test
    void migratesLegacy011BetaUpdatesFalseToTrueOnceAndPersistsVersion() throws Exception {
        Path configPath = tempDir.resolve("lazyballer.json");
        Files.writeString(configPath, """
                {
                  "enabled": true,
                  "checkForUpdates": true,
                  "notifyBetaUpdates": false
                }
                """, StandardCharsets.UTF_8);

        LazyBallerConfig loaded = LazyBallerConfig.load(configPath);
        assertTrue(loaded.notifyBetaUpdates);
        assertEquals(LazyBallerConfig.CURRENT_CONFIG_VERSION, loaded.configVersion);

        String savedJson = Files.readString(configPath, StandardCharsets.UTF_8);
        assertTrue(savedJson.contains("\"configVersion\": 2"));
        assertTrue(savedJson.contains("\"notifyBetaUpdates\": true"));

        loaded.notifyBetaUpdates = false;
        LazyBallerConfig.save(loaded, configPath);

        LazyBallerConfig reloaded = LazyBallerConfig.load(configPath);
        assertFalse(reloaded.notifyBetaUpdates);
        assertEquals(LazyBallerConfig.CURRENT_CONFIG_VERSION, reloaded.configVersion);
    }

    @Test
    void loadsLegacy011JsonWithAllNewV020DefaultsPopulated() throws Exception {
        Path configPath = tempDir.resolve("lazyballer.json");
        Files.writeString(configPath, """
                {
                  "enabled": false,
                  "checkForUpdates": false,
                  "notifyBetaUpdates": true
                }
                """, StandardCharsets.UTF_8);

        LazyBallerConfig loaded = LazyBallerConfig.load(configPath);
        assertNotNull(loaded);
        assertFalse(loaded.enabled);
        assertFalse(loaded.checkForUpdates);
        assertTrue(loaded.notifyBetaUpdates);

        assertEquals(AdDeliveryMode.CHAT_PREFILL, loaded.adDeliveryMode);
        assertEquals("500m", loaded.adBudget);
        assertEquals("", loaded.adIgnOverride);
        assertEquals("5m", loaded.adMin);
        assertEquals("500m", loaded.adMax);
        assertEquals("no skins/dyes", loaded.adRules);
        assertEquals(15, loaded.adCooldownSeconds);
        assertEquals(3, loaded.adTemplates.size());
        assertTrue(loaded.visitorAlertSound);
        assertTrue(loaded.blacklistedPlayers.isEmpty());
        assertFalse(loaded.focusModeEnabled);
        assertEquals(List.of("noskins", "nomani", "offer", "pass"), new ArrayList<>(loaded.quickReplies.keySet()));
    }

    @Test
    void sanitizesCorruptedNullAndOutOfBoundsValuesOnLoad() throws Exception {
        Path configPath = tempDir.resolve("lazyballer.json");
        Files.writeString(configPath, """
                {
                  "adDeliveryMode": null,
                  "adBudget": null,
                  "adIgnOverride": null,
                  "adMin": null,
                  "adMax": null,
                  "adRules": null,
                  "adCooldownSeconds": -5,
                  "adTemplates": null,
                  "blacklistedPlayers": null,
                  "quickReplies": null
                }
                """, StandardCharsets.UTF_8);

        LazyBallerConfig loaded = LazyBallerConfig.load(configPath);
        assertEquals(AdDeliveryMode.CHAT_PREFILL, loaded.adDeliveryMode);
        assertEquals("500m", loaded.adBudget);
        assertEquals("", loaded.adIgnOverride);
        assertEquals("5m", loaded.adMin);
        assertEquals("500m", loaded.adMax);
        assertEquals("no skins/dyes", loaded.adRules);
        assertEquals(0, loaded.adCooldownSeconds);
        assertNotNull(loaded.adTemplates);
        assertEquals(3, loaded.adTemplates.size());
        assertNotNull(loaded.blacklistedPlayers);
        assertTrue(loaded.blacklistedPlayers.isEmpty());
        assertNotNull(loaded.quickReplies);
        assertEquals(List.of("noskins", "nomani", "offer", "pass"), new ArrayList<>(loaded.quickReplies.keySet()));
    }

    @Test
    void sanitizeClampsCooldownHighAndFiltersNullAndBlankEntries() {
        LazyBallerConfig config = new LazyBallerConfig();
        config.adCooldownSeconds = 999;
        config.adTemplates = new ArrayList<>(java.util.Arrays.asList("Template A", null, "Template B"));
        config.blacklistedPlayers = new ArrayList<>(java.util.Arrays.asList("PlayerOne", null, "   ", "", "PlayerTwo"));
        Map<String, String> replies = new LinkedHashMap<>();
        replies.put("ok", "hello");
        replies.put(null, "ignored");
        replies.put("dropMe", null);
        config.quickReplies = replies;

        config.sanitize();

        assertEquals(300, config.adCooldownSeconds);
        assertEquals(List.of("Template A", "Template B"), config.adTemplates);
        assertEquals(List.of("PlayerOne", "PlayerTwo"), config.blacklistedPlayers);
        assertEquals(Map.of("ok", "hello"), config.quickReplies);
    }

    @Test
    void savesAndReloadsAllV020FieldsRoundTrip() {
        Path configPath = tempDir.resolve("lazyballer.json");
        LazyBallerConfig config = new LazyBallerConfig();
        config.enabled = false;
        config.checkForUpdates = false;
        config.notifyBetaUpdates = false;
        config.adDeliveryMode = AdDeliveryMode.CLIPBOARD;
        config.adBudget = "1.2b";
        config.adIgnOverride = "OdbaAlt";
        config.adMin = "10m";
        config.adMax = "1.2b";
        config.adRules = "no skins/pet skins";
        config.adCooldownSeconds = 45;
        config.adTemplates = new ArrayList<>(List.of("Custom 1 {budget}", "Custom 2 /visit {ign}"));
        config.visitorAlertSound = false;
        config.blacklistedPlayers = new ArrayList<>(List.of("Scammer1", "LowOffer2"));
        config.focusModeEnabled = true;
        config.quickReplies = new LinkedHashMap<>(Map.of("hi", "Hello!", "bye", "Cya!"));

        LazyBallerConfig.save(config, configPath);
        LazyBallerConfig reloaded = LazyBallerConfig.load(configPath);

        assertFalse(reloaded.enabled);
        assertFalse(reloaded.checkForUpdates);
        assertFalse(reloaded.notifyBetaUpdates);
        assertEquals(AdDeliveryMode.CLIPBOARD, reloaded.adDeliveryMode);
        assertEquals("1.2b", reloaded.adBudget);
        assertEquals("OdbaAlt", reloaded.adIgnOverride);
        assertEquals("10m", reloaded.adMin);
        assertEquals("1.2b", reloaded.adMax);
        assertEquals("no skins/pet skins", reloaded.adRules);
        assertEquals(45, reloaded.adCooldownSeconds);
        assertEquals(List.of("Custom 1 {budget}", "Custom 2 /visit {ign}"), reloaded.adTemplates);
        assertFalse(reloaded.visitorAlertSound);
        assertEquals(List.of("Scammer1", "LowOffer2"), reloaded.blacklistedPlayers);
        assertTrue(reloaded.focusModeEnabled);
        assertEquals(Map.of("hi", "Hello!", "bye", "Cya!"), reloaded.quickReplies);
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
        assertEquals(LazyBallerConfig.CURRENT_CONFIG_VERSION, config.configVersion);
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
        assertEquals(LazyBallerConfig.CURRENT_CONFIG_VERSION, config.configVersion);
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
        assertEquals(LazyBallerConfig.CURRENT_CONFIG_VERSION, config.configVersion);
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
        assertEquals(LazyBallerConfig.CURRENT_CONFIG_VERSION, config.configVersion);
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
        assertEquals(LazyBallerConfig.CURRENT_CONFIG_VERSION, loaded.configVersion);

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

    @Test
    void newConfigInstancePopulatesTradeShieldDefaults() {
        LazyBallerConfig config = new LazyBallerConfig();

        assertTrue(config.tradeSwapShieldEnabled);
        assertTrue(config.tradeSummaryOverlayEnabled);
        assertTrue(config.itemInspectorEnabled);
        assertTrue(config.blacklistTradeWarningEnabled);
        assertTrue(config.islandScamGuardEnabled);
        assertTrue(config.maxSpendGuardEnabled);
        assertEquals(40, config.maxSpendPercent);
        assertEquals(2, LazyBallerConfig.CURRENT_CONFIG_VERSION);
    }

    @Test
    void sanitizeClampsMaxSpendPercentBetween5And100() {
        LazyBallerConfig lowConfig = new LazyBallerConfig();
        lowConfig.maxSpendPercent = 0;
        lowConfig.sanitize();
        assertEquals(5, lowConfig.maxSpendPercent);

        LazyBallerConfig negativeConfig = new LazyBallerConfig();
        negativeConfig.maxSpendPercent = -25;
        negativeConfig.sanitize();
        assertEquals(5, negativeConfig.maxSpendPercent);

        LazyBallerConfig highConfig = new LazyBallerConfig();
        highConfig.maxSpendPercent = 150;
        highConfig.sanitize();
        assertEquals(100, highConfig.maxSpendPercent);

        LazyBallerConfig validConfig = new LazyBallerConfig();
        validConfig.maxSpendPercent = 60;
        validConfig.sanitize();
        assertEquals(60, validConfig.maxSpendPercent);
    }

    @Test
    void savesAndReloadsTradeShieldFieldsRoundTrip() {
        Path configPath = tempDir.resolve("lazyballer.json");
        LazyBallerConfig config = new LazyBallerConfig();
        config.tradeSwapShieldEnabled = false;
        config.tradeSummaryOverlayEnabled = false;
        config.itemInspectorEnabled = false;
        config.blacklistTradeWarningEnabled = false;
        config.islandScamGuardEnabled = false;
        config.maxSpendGuardEnabled = false;
        config.maxSpendPercent = 75;

        LazyBallerConfig.save(config, configPath);
        LazyBallerConfig reloaded = LazyBallerConfig.load(configPath);

        assertFalse(reloaded.tradeSwapShieldEnabled);
        assertFalse(reloaded.tradeSummaryOverlayEnabled);
        assertFalse(reloaded.itemInspectorEnabled);
        assertFalse(reloaded.blacklistTradeWarningEnabled);
        assertFalse(reloaded.islandScamGuardEnabled);
        assertFalse(reloaded.maxSpendGuardEnabled);
        assertEquals(75, reloaded.maxSpendPercent);
    }

    @Test
    void loadsLegacyJsonMissingTradeShieldFieldsWithDefaults() throws Exception {
        Path configPath = tempDir.resolve("lazyballer.json");
        Files.writeString(configPath, """
                {
                  "configVersion": 2,
                  "enabled": true,
                  "checkForUpdates": true,
                  "notifyBetaUpdates": false
                }
                """, StandardCharsets.UTF_8);

        LazyBallerConfig loaded = LazyBallerConfig.load(configPath);

        assertFalse(loaded.notifyBetaUpdates);
        assertEquals(2, loaded.configVersion);
        assertTrue(loaded.tradeSwapShieldEnabled);
        assertTrue(loaded.tradeSummaryOverlayEnabled);
        assertTrue(loaded.itemInspectorEnabled);
        assertTrue(loaded.blacklistTradeWarningEnabled);
        assertTrue(loaded.islandScamGuardEnabled);
        assertTrue(loaded.maxSpendGuardEnabled);
        assertEquals(40, loaded.maxSpendPercent);
    }

    @Test
    void newConfigInstancePopulatesMarketDefaults() {
        LazyBallerConfig config = new LazyBallerConfig();

        assertTrue(config.marketPricesEnabled);
        assertTrue(config.manipulationDetectorEnabled);
        assertTrue(config.offerCalculatorEnabled);
        assertTrue(config.counterOfferCalcEnabled);
        assertTrue(config.profitLedgerEnabled);
        assertEquals(10, config.offerMarginLow);
        assertEquals(15, config.offerMarginMid);
        assertEquals(20, config.offerMarginHigh);
        assertEquals(5, config.marketCacheTtlMinutes);
        assertEquals(2, LazyBallerConfig.CURRENT_CONFIG_VERSION);
    }

    @Test
    void sanitizeClampsMarketMarginsAndCacheTtl() {
        LazyBallerConfig lowConfig = new LazyBallerConfig();
        lowConfig.offerMarginLow = 0;
        lowConfig.offerMarginMid = -5;
        lowConfig.offerMarginHigh = 0;
        lowConfig.marketCacheTtlMinutes = 0;
        lowConfig.sanitize();
        assertEquals(1, lowConfig.offerMarginLow);
        assertEquals(1, lowConfig.offerMarginMid);
        assertEquals(1, lowConfig.offerMarginHigh);
        assertEquals(1, lowConfig.marketCacheTtlMinutes);

        LazyBallerConfig highConfig = new LazyBallerConfig();
        highConfig.offerMarginLow = 100;
        highConfig.offerMarginMid = 100;
        highConfig.offerMarginHigh = 100;
        highConfig.marketCacheTtlMinutes = 120;
        highConfig.sanitize();
        assertEquals(50, highConfig.offerMarginLow);
        assertEquals(60, highConfig.offerMarginMid);
        assertEquals(75, highConfig.offerMarginHigh);
        assertEquals(60, highConfig.marketCacheTtlMinutes);

        LazyBallerConfig validConfig = new LazyBallerConfig();
        validConfig.offerMarginLow = 12;
        validConfig.offerMarginMid = 18;
        validConfig.offerMarginHigh = 30;
        validConfig.marketCacheTtlMinutes = 15;
        validConfig.sanitize();
        assertEquals(12, validConfig.offerMarginLow);
        assertEquals(18, validConfig.offerMarginMid);
        assertEquals(30, validConfig.offerMarginHigh);
        assertEquals(15, validConfig.marketCacheTtlMinutes);
    }

    @Test
    void savesAndReloadsMarketFieldsRoundTrip() {
        Path configPath = tempDir.resolve("lazyballer.json");
        LazyBallerConfig config = new LazyBallerConfig();
        config.marketPricesEnabled = false;
        config.manipulationDetectorEnabled = false;
        config.offerCalculatorEnabled = false;
        config.counterOfferCalcEnabled = false;
        config.profitLedgerEnabled = false;
        config.offerMarginLow = 8;
        config.offerMarginMid = 20;
        config.offerMarginHigh = 35;
        config.marketCacheTtlMinutes = 10;

        LazyBallerConfig.save(config, configPath);
        LazyBallerConfig reloaded = LazyBallerConfig.load(configPath);

        assertFalse(reloaded.marketPricesEnabled);
        assertFalse(reloaded.manipulationDetectorEnabled);
        assertFalse(reloaded.offerCalculatorEnabled);
        assertFalse(reloaded.counterOfferCalcEnabled);
        assertFalse(reloaded.profitLedgerEnabled);
        assertEquals(8, reloaded.offerMarginLow);
        assertEquals(20, reloaded.offerMarginMid);
        assertEquals(35, reloaded.offerMarginHigh);
        assertEquals(10, reloaded.marketCacheTtlMinutes);
    }

    @Test
    void loadsLegacyJsonMissingMarketFieldsWithDefaults() throws Exception {
        Path configPath = tempDir.resolve("lazyballer.json");
        Files.writeString(configPath, """
                {
                  "configVersion": 2,
                  "enabled": true,
                  "checkForUpdates": true,
                  "notifyBetaUpdates": false
                }
                """, StandardCharsets.UTF_8);

        LazyBallerConfig loaded = LazyBallerConfig.load(configPath);

        assertFalse(loaded.notifyBetaUpdates);
        assertEquals(2, loaded.configVersion);
        assertTrue(loaded.marketPricesEnabled);
        assertTrue(loaded.manipulationDetectorEnabled);
        assertTrue(loaded.offerCalculatorEnabled);
        assertTrue(loaded.counterOfferCalcEnabled);
        assertTrue(loaded.profitLedgerEnabled);
        assertEquals(10, loaded.offerMarginLow);
        assertEquals(15, loaded.offerMarginMid);
        assertEquals(20, loaded.offerMarginHigh);
        assertEquals(5, loaded.marketCacheTtlMinutes);
    }

    @Test
    void defaultAdTemplatesNeverStartWithLeadingSlash() {
        LazyBallerConfig config = new LazyBallerConfig();

        assertEquals(3, config.adTemplates.size());
        assertTrue(config.adTemplates.stream().noneMatch(t -> t.trim().startsWith("/")));
        assertEquals(
                "Lowballing with {budget}! Min {min}, {rules} | /visit me",
                config.adTemplates.get(2)
        );
    }

    @Test
    void sanitizeAutoMigratesLegacyLeadingSlashVisitTemplateInPlace() throws Exception {
        LazyBallerConfig config = new LazyBallerConfig();
        config.adTemplates = new ArrayList<>(List.of(
                "Custom prefix {budget}",
                "/visit me Lowballing with {budget}! Min {min}, {rules}",
                "Custom suffix /visit {ign}"
        ));

        config.sanitize();

        assertEquals(
                List.of(
                        "Custom prefix {budget}",
                        "Lowballing with {budget}! Min {min}, {rules} | /visit me",
                        "Custom suffix /visit {ign}"
                ),
                config.adTemplates
        );

        Path configPath = tempDir.resolve("legacy-ad-template.json");
        Files.writeString(configPath, """
                {
                  "configVersion": 2,
                  "adTemplates": [
                    "/visit me Lowballing with {budget}! Min {min}, {rules}"
                  ]
                }
                """, StandardCharsets.UTF_8);

        LazyBallerConfig loaded = LazyBallerConfig.load(configPath);
        assertEquals(
                List.of("Lowballing with {budget}! Min {min}, {rules} | /visit me"),
                loaded.adTemplates
        );
    }
}
