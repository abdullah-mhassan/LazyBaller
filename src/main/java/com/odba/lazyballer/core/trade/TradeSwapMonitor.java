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

package com.odba.lazyballer.core.trade;

import com.odba.lazyballer.core.VisitorMessageParser;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

public final class TradeSwapMonitor {

    public static final long DEFAULT_GUARD_DURATION_MS = 2_000L;
    public static final long ALERT_DISPLAY_DURATION_MS = 6_000L;

    public enum ChangeType {
        ITEM_REPLACED,
        ITEM_REMOVED,
        ITEM_COUNT_REDUCED,
        COINS_REDUCED,
        COINS_CHANGED
    }

    public record TradeChange(ChangeType type, int slot, String summary) {
    }

    public record TradeUpdateResult(List<TradeChange> changes, boolean criticalAlert, boolean guardTriggered) {
        public TradeUpdateResult {
            changes = changes == null ? List.of() : List.copyOf(changes);
        }
    }

    private final long guardDurationMs;
    private final long alertDisplayDurationMs;

    private TradeMenuSnapshot previousSnapshot;
    private long guardUntilMillis;
    private long alertUntilMillis;
    private List<String> activeAlerts = List.of();

    public TradeSwapMonitor() {
        this(DEFAULT_GUARD_DURATION_MS, ALERT_DISPLAY_DURATION_MS);
    }

    public TradeSwapMonitor(long guardDurationMs, long alertDisplayDurationMs) {
        this.guardDurationMs = Math.max(0L, guardDurationMs);
        this.alertDisplayDurationMs = Math.max(0L, alertDisplayDurationMs);
    }

    public TradeUpdateResult update(TradeMenuSnapshot snapshot) {
        if (snapshot == null) {
            return new TradeUpdateResult(List.of(), false, false);
        }

        if (previousSnapshot == null
                || !previousSnapshot.counterpartyName().equalsIgnoreCase(snapshot.counterpartyName())) {
            reset();
            previousSnapshot = snapshot;
            return new TradeUpdateResult(List.of(), false, false);
        }

        Map<Integer, SkyBlockItemData> previousBySlot = new TreeMap<>();
        for (TradeItemSnapshot entry : previousSnapshot.otherSide().items()) {
            previousBySlot.put(entry.slot(), entry.item());
        }

        Map<Integer, SkyBlockItemData> currentBySlot = new HashMap<>();
        for (TradeItemSnapshot entry : snapshot.otherSide().items()) {
            currentBySlot.put(entry.slot(), entry.item());
        }

        List<TradeChange> changes = new ArrayList<>();
        boolean critical = false;

        for (Map.Entry<Integer, SkyBlockItemData> entry : previousBySlot.entrySet()) {
            int slot = entry.getKey();
            SkyBlockItemData oldItem = entry.getValue();
            SkyBlockItemData newItem = currentBySlot.get(slot);

            if (newItem == null) {
                changes.add(new TradeChange(ChangeType.ITEM_REMOVED, slot, "Removed: " + cleanName(oldItem)));
                critical = true;
            } else if (!isSameItemIdentity(oldItem, newItem)) {
                changes.add(new TradeChange(
                        ChangeType.ITEM_REPLACED,
                        slot,
                        "Replaced: " + cleanName(oldItem) + " -> " + cleanName(newItem)
                ));
                critical = true;
            } else if (newItem.count() < oldItem.count()) {
                changes.add(new TradeChange(
                        ChangeType.ITEM_COUNT_REDUCED,
                        slot,
                        "Count: " + cleanName(oldItem) + " (" + oldItem.count() + "x -> " + newItem.count() + "x)"
                ));
                critical = true;
            }
        }

        long oldCoins = previousSnapshot.otherSide().coins();
        long newCoins = snapshot.otherSide().coins();
        if (newCoins < oldCoins) {
            changes.add(new TradeChange(
                    ChangeType.COINS_REDUCED,
                    -1,
                    "Coins: " + CoinFormat.formatCoins(oldCoins) + " -> " + CoinFormat.formatCoins(newCoins)
            ));
            critical = true;
        } else if (newCoins > oldCoins && oldCoins > 0L) {
            changes.add(new TradeChange(
                    ChangeType.COINS_CHANGED,
                    -1,
                    "Coins: " + CoinFormat.formatCoins(oldCoins) + " -> " + CoinFormat.formatCoins(newCoins)
            ));
        }

        previousSnapshot = snapshot;

        if (critical) {
            guardUntilMillis = Math.max(guardUntilMillis, snapshot.timestampMillis() + guardDurationMs);
            alertUntilMillis = snapshot.timestampMillis() + alertDisplayDurationMs;
            activeAlerts = changes.stream().map(TradeChange::summary).toList();
            return new TradeUpdateResult(changes, true, guardDurationMs > 0L);
        }

        return new TradeUpdateResult(changes, false, false);
    }

    public boolean isAcceptGuarded(long nowMillis) {
        return nowMillis < guardUntilMillis;
    }

    public long remainingGuardMillis(long nowMillis) {
        return Math.max(0L, guardUntilMillis - nowMillis);
    }

    public List<String> activeAlerts(long nowMillis) {
        return nowMillis < alertUntilMillis ? activeAlerts : List.of();
    }

    public void reset() {
        previousSnapshot = null;
        guardUntilMillis = 0L;
        alertUntilMillis = 0L;
        activeAlerts = List.of();
    }

    private static String cleanName(SkyBlockItemData item) {
        String stripped = VisitorMessageParser.stripFormatting(item.displayName()).trim();
        if (!stripped.isEmpty()) {
            return stripped;
        }
        String sbId = normalizeSkyblockId(item.skyblockId());
        if (!sbId.isEmpty()) {
            return sbId;
        }
        String vanillaId = item.vanillaItemId().trim();
        return vanillaId.isEmpty() ? "Item" : vanillaId;
    }

    private static boolean isSameItemIdentity(SkyBlockItemData a, SkyBlockItemData b) {
        return normalizeSkyblockId(a.skyblockId()).equals(normalizeSkyblockId(b.skyblockId()))
                && a.vanillaItemId().trim().toLowerCase(Locale.ROOT)
                        .equals(b.vanillaItemId().trim().toLowerCase(Locale.ROOT))
                && VisitorMessageParser.stripFormatting(a.displayName()).trim()
                        .equals(VisitorMessageParser.stripFormatting(b.displayName()).trim())
                && Objects.equals(a.petInfoJson(), b.petInfoJson())
                && Objects.equals(a.abilityScrolls(), b.abilityScrolls())
                && a.rarityUpgrades() == b.rarityUpgrades()
                && a.upgradeLevel() == b.upgradeLevel()
                && a.hotPotatoCount() == b.hotPotatoCount()
                && a.artOfWarCount() == b.artOfWarCount()
                && Objects.equals(a.enchantments(), b.enchantments())
                && Objects.equals(a.gemstones(), b.gemstones())
                && Objects.equals(a.dyedColorRgb(), b.dyedColorRgb())
                && Objects.equals(a.skinId(), b.skinId())
                && Objects.equals(a.dyeId(), b.dyeId())
                && Objects.equals(a.containerEmpty(), b.containerEmpty())
                && a.hasRunes() == b.hasRunes()
                && a.soulbound() == b.soulbound()
                && a.coopSoulbound() == b.coopSoulbound()
                && a.unauctionable() == b.unauctionable()
                && normalizedLore(a).equals(normalizedLore(b));
    }

    private static List<String> normalizedLore(SkyBlockItemData item) {
        List<String> lines = item.loreLines();
        List<String> normalized = new ArrayList<>(lines.size());
        for (String line : lines) {
            normalized.add(VisitorMessageParser.stripFormatting(line).trim());
        }
        return normalized;
    }

    private static String normalizeSkyblockId(String skyblockId) {
        return skyblockId == null ? "" : skyblockId.trim().toUpperCase(Locale.ROOT);
    }
}
