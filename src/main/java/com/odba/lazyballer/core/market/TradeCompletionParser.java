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

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TradeCompletionParser {

    private static final Pattern COMPLETED_TRADE_PATTERN = Pattern.compile(
            "^Trade completed with (?:\\[[^\\]]+\\]\\s+)?([A-Za-z0-9_]{1,16})!?$",
            Pattern.CASE_INSENSITIVE
    );

    private TradeCompletionParser() {
    }

    public static Optional<String> parseCompletedTradePlayer(String rawMessage) {
        String cleaned = VisitorMessageParser.stripFormatting(rawMessage).trim();
        if (cleaned.isEmpty() || cleaned.contains(":")) {
            return Optional.empty();
        }

        Matcher matcher = COMPLETED_TRADE_PATTERN.matcher(cleaned);
        if (!matcher.matches()) {
            return Optional.empty();
        }

        return Optional.of(matcher.group(1));
    }
}
