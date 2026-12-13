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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TradeMenuParser {

    public static final int ACCEPT_SLOT = 39;

    private static final Pattern TRADE_TITLE_PATTERN = Pattern.compile("^You\\s{2,}([A-Za-z0-9_]{1,16})$");

    private TradeMenuParser() {
    }

    public static Optional<String> parseCounterpartyName(String rawTitle) {
        if (rawTitle == null) {
            return Optional.empty();
        }
        String cleaned = VisitorMessageParser.stripFormatting(rawTitle).trim();
        Matcher matcher = TRADE_TITLE_PATTERN.matcher(cleaned);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        return Optional.of(matcher.group(1));
    }

    public static boolean isSelfTradeSlot(int slot) {
        return slot >= 0 && slot < 36 && (slot % 9) < 4;
    }

    public static boolean isOtherTradeSlot(int slot) {
        return slot >= 0 && slot < 36 && (slot % 9) >= 5;
    }

    public static boolean isAcceptSlot(int slot, String displayName) {
        if (slot != ACCEPT_SLOT) {
            return false;
        }
        if (displayName == null || displayName.isBlank()) {
            return true;
        }
        String cleaned = VisitorMessageParser.stripFormatting(displayName).toLowerCase(Locale.ROOT);
        return cleaned.contains("click to trade")
                || cleaned.contains("deal")
                || cleaned.contains("warning")
                || cleaned.contains("confirm")
                || cleaned.contains("trading");
    }

    public static TradeMenuSnapshot parse(
            String counterpartyName,
            Map<Integer, SkyBlockItemData> slots,
            long timestampMillis
    ) {
        List<TradeItemSnapshot> selfItems = new ArrayList<>();
        List<TradeItemSnapshot> otherItems = new ArrayList<>();
        long selfCoins = 0L;
        long otherCoins = 0L;

        if (slots != null && !slots.isEmpty()) {
            List<Map.Entry<Integer, SkyBlockItemData>> sorted = slots.entrySet().stream()
                    .filter(entry -> entry.getKey() != null && entry.getValue() != null)
                    .sorted(Map.Entry.comparingByKey())
                    .toList();

            for (Map.Entry<Integer, SkyBlockItemData> entry : sorted) {
                int slot = entry.getKey();
                boolean self = isSelfTradeSlot(slot);
                boolean other = isOtherTradeSlot(slot);
                if (!self && !other) {
                    continue;
                }

                SkyBlockItemData item = entry.getValue();
                if (isCoinItem(item)) {
                    long amount = extractCoinAmount(item);
                    if (self) {
                        selfCoins = saturatingAdd(selfCoins, amount);
                    } else {
                        otherCoins = saturatingAdd(otherCoins, amount);
                    }
                } else {
                    TradeItemSnapshot snapshot = new TradeItemSnapshot(slot, item);
                    if (self) {
                        selfItems.add(snapshot);
                    } else {
                        otherItems.add(snapshot);
                    }
                }
            }
        }

        return new TradeMenuSnapshot(
                counterpartyName,
                new TradeSideSnapshot(selfItems, selfCoins),
                new TradeSideSnapshot(otherItems, otherCoins),
                timestampMillis
        );
    }

    private static boolean isCoinItem(SkyBlockItemData item) {
        if (CoinFormat.isCoinItemName(item.displayName())) {
            return true;
        }
        for (String line : item.loreLines()) {
            String cleaned = VisitorMessageParser.stripFormatting(line).toLowerCase(Locale.ROOT);
            if (cleaned.contains("coins transaction")) {
                return true;
            }
        }
        return false;
    }

    private static long extractCoinAmount(SkyBlockItemData item) {
        OptionalLong fromName = CoinFormat.parseCoins(item.displayName());
        if (fromName.isPresent()) {
            return fromName.getAsLong();
        }
        for (String line : item.loreLines()) {
            OptionalLong fromLore = CoinFormat.parseCoins(line);
            if (fromLore.isPresent()) {
                return fromLore.getAsLong();
            }
        }
        return 0L;
    }

    private static long saturatingAdd(long a, long b) {
        if (b <= 0L) {
            return a;
        }
        return a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b;
    }
}
