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

import com.odba.lazyballer.core.VisitorMessageParser;
import com.odba.lazyballer.core.trade.CoinFormat;

import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CounterOfferParser {

    private static final Pattern COIN_TOKEN_PATTERN = Pattern.compile(
            "(?<![A-Za-z0-9_.])(\\d{1,3}(?:,\\d{3})+|\\d+(?:\\.\\d+)?)(?:\\s*([kKmMbBtT])(?![A-Za-z0-9_])|\\s+coins?\\b)",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern CHANNEL_PREFIX_PATTERN = Pattern.compile(
            "^(?:From\\s+|(?:Party|Guild|Co-op|Officer)\\s*>\\s*)+",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern BRACKET_TAG_PATTERN = Pattern.compile("\\[[^\\]]*\\]");
    private static final Pattern IGN_TOKEN_PATTERN = Pattern.compile(
            "(?<![A-Za-z0-9_])([A-Za-z0-9_]{1,16})(?![A-Za-z0-9_])"
    );

    public record CounterOfferResult(
            long askedCoins,
            long estimatedValue,
            long ahTax,
            long netProfit,
            double marginPercent,
            boolean profitable,
            String summary
    ) {

        public CounterOfferResult {
            summary = summary == null ? "" : summary;
        }
    }

    private CounterOfferParser() {
    }

    public static OptionalLong extractPriceFromChat(String rawMessage) {
        return extractPriceFromChat(rawMessage, null, null);
    }

    public static OptionalLong extractPriceFromChat(
            String rawMessage,
            String localPlayerName,
            String expectedCounterparty
    ) {
        if (rawMessage == null) {
            return OptionalLong.empty();
        }

        String cleaned = VisitorMessageParser.stripFormatting(rawMessage).trim();
        if (cleaned.isEmpty() || isRejectedSystemOrOutgoingPrefix(cleaned)) {
            return OptionalLong.empty();
        }

        int colonIndex = cleaned.indexOf(':');
        String chatBody;
        if (colonIndex >= 0) {
            String header = cleaned.substring(0, colonIndex).trim();
            if (header.toLowerCase(Locale.ROOT).startsWith("to ")) {
                return OptionalLong.empty();
            }
            String sender = parseSenderIgn(header);
            if (localPlayerName != null
                    && !localPlayerName.isBlank()
                    && sender != null
                    && sender.equalsIgnoreCase(localPlayerName.trim())) {
                return OptionalLong.empty();
            }
            if (expectedCounterparty != null
                    && !expectedCounterparty.isBlank()
                    && sender != null
                    && !sender.equalsIgnoreCase(expectedCounterparty.trim())) {
                return OptionalLong.empty();
            }
            chatBody = cleaned.substring(colonIndex + 1).trim();
        } else {
            chatBody = cleaned;
        }

        if (chatBody.isEmpty()) {
            return OptionalLong.empty();
        }

        Matcher matcher = COIN_TOKEN_PATTERN.matcher(chatBody);
        OptionalLong lastValid = OptionalLong.empty();
        while (matcher.find()) {
            String numberPart = matcher.group(1);
            String suffixPart = matcher.group(2);
            String token = suffixPart != null ? numberPart + suffixPart : numberPart;
            OptionalLong parsed = CoinFormat.parseCoins(token);
            if (parsed.isPresent() && parsed.getAsLong() > 0L) {
                lastValid = parsed;
            }
        }
        return lastValid;
    }

    private static boolean isRejectedSystemOrOutgoingPrefix(String cleaned) {
        String lower = cleaned.toLowerCase(Locale.ROOT);
        return lower.startsWith("[lazyballer]")
                || lower.startsWith("[skyblock]")
                || lower.startsWith("[auction]")
                || lower.startsWith("[bazaar]")
                || lower.startsWith("[npc]")
                || lower.startsWith("trade completed")
                || lower.startsWith("to ")
                || lower.startsWith("you ");
    }

    private static String parseSenderIgn(String header) {
        if (header == null || header.isBlank()) {
            return null;
        }
        String withoutChannel = CHANNEL_PREFIX_PATTERN.matcher(header).replaceFirst(" ");
        String withoutTags = BRACKET_TAG_PATTERN.matcher(withoutChannel).replaceAll(" ");
        Matcher matcher = IGN_TOKEN_PATTERN.matcher(withoutTags);
        String lastToken = null;
        while (matcher.find()) {
            lastToken = matcher.group(1);
        }
        return lastToken;
    }

    public static Optional<CounterOfferResult> evaluate(long askedCoins, long estimatedValue) {
        if (askedCoins <= 0L || estimatedValue <= 0L) {
            return Optional.empty();
        }

        long ahTax = LowballCalculator.calculateAhTax(estimatedValue);
        long netAfterTax = Math.max(0L, estimatedValue - ahTax);
        long netProfit = netAfterTax - askedCoins;
        double marginPercent = (netProfit * 100.0) / estimatedValue;
        boolean profitable = netProfit > 0L;

        String netFmt = (netProfit >= 0L ? "+" : "-") + CoinFormat.formatCoins(Math.abs(netProfit));
        String pctFmt = String.format(Locale.ROOT, "%+.1f%%", marginPercent);
        String summary = "Counter " + CoinFormat.formatCoins(askedCoins)
                + " vs Est. " + CoinFormat.formatCoins(estimatedValue)
                + " -> Net " + netFmt + " (" + pctFmt + " after tax)";

        return Optional.of(new CounterOfferResult(
                askedCoins,
                estimatedValue,
                ahTax,
                netProfit,
                marginPercent,
                profitable,
                summary
        ));
    }
}
