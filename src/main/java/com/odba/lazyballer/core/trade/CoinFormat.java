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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CoinFormat {

    private static final Pattern TRAILING_COIN_UNIT_PATTERN = Pattern.compile("(?i)coins?$");
    private static final Pattern NUMERIC_COINS_PATTERN = Pattern.compile("^(\\d+(?:\\.\\d+)?)([kKmMbBtT])?$");
    private static final Pattern COIN_ITEM_NAME_PATTERN = Pattern.compile(
            "^\\d[\\d,.]*(?:\\.\\d+)?[kKmMbBtT]?\\s+coins?$",
            Pattern.CASE_INSENSITIVE
    );

    private static final BigDecimal THOUSAND = BigDecimal.valueOf(1_000L);
    private static final BigDecimal MILLION = BigDecimal.valueOf(1_000_000L);
    private static final BigDecimal BILLION = BigDecimal.valueOf(1_000_000_000L);
    private static final BigDecimal TRILLION = BigDecimal.valueOf(1_000_000_000_000L);
    private static final BigDecimal MAX_LONG = BigDecimal.valueOf(Long.MAX_VALUE);

    private CoinFormat() {
    }

    public static OptionalLong parseCoins(String raw) {
        String cleaned = VisitorMessageParser.stripFormatting(raw).trim();
        cleaned = TRAILING_COIN_UNIT_PATTERN.matcher(cleaned).replaceFirst("").trim();
        cleaned = cleaned.replace(",", "").replace(" ", "");
        if (cleaned.isEmpty()) {
            return OptionalLong.empty();
        }

        Matcher matcher = NUMERIC_COINS_PATTERN.matcher(cleaned);
        if (!matcher.matches()) {
            return OptionalLong.empty();
        }

        BigDecimal base = new BigDecimal(matcher.group(1));
        String suffix = matcher.group(2);
        BigDecimal multiplier = switch (suffix == null ? "" : suffix.toLowerCase(Locale.ROOT)) {
            case "k" -> THOUSAND;
            case "m" -> MILLION;
            case "b" -> BILLION;
            case "t" -> TRILLION;
            default -> BigDecimal.ONE;
        };

        BigDecimal scaled = base.multiply(multiplier);
        if (scaled.compareTo(MAX_LONG) > 0) {
            return OptionalLong.empty();
        }

        return OptionalLong.of(scaled.longValue());
    }

    public static String formatCoins(long amount) {
        if (amount == 0L) {
            return "0";
        }

        boolean negative = amount < 0L;
        BigDecimal abs = BigDecimal.valueOf(amount).abs();
        String formatted;

        if (abs.compareTo(THOUSAND) < 0) {
            formatted = abs.toPlainString();
        } else if (abs.compareTo(MILLION) < 0) {
            formatted = formatScaled(abs, THOUSAND, "K");
        } else if (abs.compareTo(BILLION) < 0) {
            formatted = formatScaled(abs, MILLION, "M");
        } else {
            formatted = formatScaled(abs, BILLION, "B");
        }

        return negative ? "-" + formatted : formatted;
    }

    private static String formatScaled(BigDecimal abs, BigDecimal divisor, String suffix) {
        BigDecimal scaled = abs.divide(divisor, 2, RoundingMode.HALF_UP).stripTrailingZeros();
        return scaled.toPlainString() + suffix;
    }

    public static boolean isCoinItemName(String displayName) {
        String cleaned = VisitorMessageParser.stripFormatting(displayName).trim();
        return COIN_ITEM_NAME_PATTERN.matcher(cleaned).matches();
    }
}
