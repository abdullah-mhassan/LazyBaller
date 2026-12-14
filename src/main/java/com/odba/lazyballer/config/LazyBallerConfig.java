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
import com.odba.lazyballer.core.ad.AdDeliveryMode;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class LazyBallerConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("lazyballer");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final int CURRENT_CONFIG_VERSION = 2;

    public int configVersion = 0;
    public boolean enabled = true;
    public boolean checkForUpdates = true;
    public boolean notifyBetaUpdates = true;

    public AdDeliveryMode adDeliveryMode = AdDeliveryMode.CHAT_PREFILL;
    public String adBudget = "500m";
    public String adIgnOverride = "";
    public String adMin = "5m";
    public String adMax = "500m";
    public String adRules = "no skins/dyes";
    public int adCooldownSeconds = 15;
    public List<String> adTemplates = defaultAdTemplates();
    public boolean visitorAlertSound = true;
    public List<String> blacklistedPlayers = new ArrayList<>();
    public boolean focusModeEnabled = false;
    public Map<String, String> quickReplies = defaultQuickReplies();

    public boolean tradeSwapShieldEnabled = true;
    public boolean tradeSummaryOverlayEnabled = true;
    public boolean itemInspectorEnabled = true;
    public boolean blacklistTradeWarningEnabled = true;
    public boolean islandScamGuardEnabled = true;
    public boolean maxSpendGuardEnabled = true;
    public int maxSpendPercent = 40;

    public boolean marketPricesEnabled = true;
    public boolean manipulationDetectorEnabled = true;
    public boolean offerCalculatorEnabled = true;
    public boolean counterOfferCalcEnabled = true;
    public boolean profitLedgerEnabled = true;
    public int offerMarginLow = 10;
    public int offerMarginMid = 15;
    public int offerMarginHigh = 20;
    public int marketCacheTtlMinutes = 5;

    private static final String LEGACY_VISIT_AD_TEMPLATE =
            "/visit me Lowballing with {budget}! Min {min}, {rules}";
    private static final String FIXED_VISIT_AD_TEMPLATE =
            "Lowballing with {budget}! Min {min}, {rules} | /visit me";

    private static LazyBallerConfig instance;

    private static List<String> defaultAdTemplates() {
        return new ArrayList<>(List.of(
                "Lowballing {budget} purse! {rules} | Min {min} | /visit {ign}",
                "Buying items! {budget} budget ({min}+) - {rules} -> /visit {ign}",
                FIXED_VISIT_AD_TEMPLATE
        ));
    }

    private static Map<String, String> defaultQuickReplies() {
        Map<String, String> replies = new LinkedHashMap<>();
        replies.put("noskins", "Sorry, I don't buy skins or dyes.");
        replies.put("nomani", "Sorry, I don't buy manipulated items.");
        replies.put("offer", "Here is my offer - let me know if that works!");
        replies.put("pass", "No thanks, I'll pass on this one.");
        return replies;
    }

    public void sanitize() {
        adCooldownSeconds = Math.clamp(adCooldownSeconds, 0, 300);
        maxSpendPercent = Math.clamp(maxSpendPercent, 5, 100);
        offerMarginLow = Math.clamp(offerMarginLow, 1, 50);
        offerMarginMid = Math.clamp(offerMarginMid, 1, 60);
        offerMarginHigh = Math.clamp(offerMarginHigh, 1, 75);
        marketCacheTtlMinutes = Math.clamp(marketCacheTtlMinutes, 1, 60);

        if (adDeliveryMode == null) {
            adDeliveryMode = AdDeliveryMode.CHAT_PREFILL;
        }
        if (adBudget == null) {
            adBudget = "500m";
        }
        if (adIgnOverride == null) {
            adIgnOverride = "";
        }
        if (adMin == null) {
            adMin = "5m";
        }
        if (adMax == null) {
            adMax = "500m";
        }
        if (adRules == null) {
            adRules = "no skins/dyes";
        }

        if (adTemplates == null) {
            adTemplates = defaultAdTemplates();
        } else {
            List<String> cleanedTemplates = new ArrayList<>();
            for (String template : adTemplates) {
                if (template != null) {
                    cleanedTemplates.add(LEGACY_VISIT_AD_TEMPLATE.equals(template)
                            ? FIXED_VISIT_AD_TEMPLATE
                            : template);
                }
            }
            adTemplates = cleanedTemplates;
        }

        if (blacklistedPlayers == null) {
            blacklistedPlayers = new ArrayList<>();
        } else {
            List<String> cleanedBlacklist = new ArrayList<>();
            for (String player : blacklistedPlayers) {
                if (player != null && !player.isBlank()) {
                    cleanedBlacklist.add(player);
                }
            }
            blacklistedPlayers = cleanedBlacklist;
        }

        if (quickReplies == null) {
            quickReplies = defaultQuickReplies();
        } else {
            Map<String, String> cleanedReplies = new LinkedHashMap<>();
            for (Map.Entry<String, String> entry : quickReplies.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    cleanedReplies.put(entry.getKey(), entry.getValue());
                }
            }
            quickReplies = cleanedReplies;
        }
    }

    public boolean migrateIfNeeded() {
        if (this.configVersion < CURRENT_CONFIG_VERSION) {
            this.notifyBetaUpdates = true;
            this.configVersion = CURRENT_CONFIG_VERSION;
            return true;
        }
        return false;
    }

    private static LazyBallerConfig newDefaultConfig() {
        LazyBallerConfig defaults = new LazyBallerConfig();
        defaults.configVersion = CURRENT_CONFIG_VERSION;
        defaults.sanitize();
        return defaults;
    }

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
            instance = newDefaultConfig();
        }
        save(instance, defaultConfigPath());
    }

    public static LazyBallerConfig load(Path configPath) {
        if (configPath == null) {
            LOGGER.warn("LazyBaller config path is null, using defaults");
            return newDefaultConfig();
        }

        if (Files.exists(configPath)) {
            try (BufferedReader reader = Files.newBufferedReader(configPath, StandardCharsets.UTF_8)) {
                LazyBallerConfig loaded = GSON.fromJson(reader, LazyBallerConfig.class);
                if (loaded == null) {
                    LOGGER.warn("LazyBaller config at {} was empty or null, using defaults", configPath);
                    return newDefaultConfig();
                }
                boolean migrated = loaded.migrateIfNeeded();
                loaded.sanitize();
                if (migrated) {
                    save(loaded, configPath);
                }
                return loaded;
            } catch (Exception e) {
                LOGGER.warn("Failed to load LazyBaller config from {}, using defaults", configPath, e);
                return newDefaultConfig();
            }
        }

        LazyBallerConfig defaults = newDefaultConfig();
        save(defaults, configPath);
        return defaults;
    }

    public static void save(LazyBallerConfig config, Path configPath) {
        if (configPath == null) {
            LOGGER.warn("LazyBaller config path is null, skipping save");
            return;
        }

        LazyBallerConfig toSave = config != null ? config : newDefaultConfig();
        if (toSave.configVersion < CURRENT_CONFIG_VERSION) {
            toSave.configVersion = CURRENT_CONFIG_VERSION;
        }
        toSave.sanitize();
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
