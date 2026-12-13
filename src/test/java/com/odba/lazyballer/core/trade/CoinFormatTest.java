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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.OptionalLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoinFormatTest {

    @ParameterizedTest
    @CsvSource({
            "0, 0",
            "999, 999",
            "'50,000,000', 50000000",
            "'50,000,000 coins', 50000000",
            "'500 coin', 500",
            "'250k', 250000",
            "'250K', 250000",
            "'12.5m', 12500000",
            "'50M', 50000000",
            "'1.5b', 1500000000",
            "'2B COINS', 2000000000",
            "'1.25t', 1250000000000",
            "'3T', 3000000000000",
            "'§650M §eCoins', 50000000",
            "'  §a§l1.5b  ', 1500000000",
            "'50 000 000 coins', 50000000",
            "'1.5 b', 1500000000",
            "'1.23456789b', 1234567890",
            "'9223372036854775807', 9223372036854775807"
    })
    void parseCoinsParsesValidAmountsAccurately(String raw, long expected) {
        assertEquals(OptionalLong.of(expected), CoinFormat.parseCoins(raw));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "   ",
            "-1",
            "-50M",
            "abc",
            "coins",
            "M",
            ".5m",
            "1.2.3m",
            "10x",
            "10m extra",
            "9223372036854775808",
            "10000000t",
            "9999999999b"
    })
    void parseCoinsRejectsInvalidAndOverflowValues(String raw) {
        assertEquals(OptionalLong.empty(), CoinFormat.parseCoins(raw));
    }

    @ParameterizedTest
    @CsvSource({
            "0, 0",
            "1, 1",
            "999, 999",
            "1000, 1K",
            "1500, 1.5K",
            "1250, 1.25K",
            "250000, 250K",
            "1000000, 1M",
            "1250000, 1.25M",
            "50000000, 50M",
            "500000000, 500M",
            "1000000000, 1B",
            "1500000000, 1.5B",
            "12345678901, 12.35B",
            "-500, -500",
            "-250000, -250K",
            "-50000000, -50M",
            "-1500000000, -1.5B"
    })
    void formatCoinsFormatsAmountsCompactly(long amount, String expected) {
        assertEquals(expected, CoinFormat.formatCoins(amount));
    }

    @Test
    void formatCoinsHandlesLongMinValueWithoutOverflow() {
        String formatted = CoinFormat.formatCoins(Long.MIN_VALUE);
        assertTrue(formatted.startsWith("-"));
        assertTrue(formatted.endsWith("B"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "50,000,000 Coins",
            "§650M coins",
            "1.5b coin",
            "100 coins",
            "  §e250K COINS  ",
            "1,234.50 Coins"
    })
    void isCoinItemNameMatchesCoinDisplayNames(String displayName) {
        assertTrue(CoinFormat.isCoinItemName(displayName));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "   ",
            "Hyperion",
            "50,000,000",
            "Coins",
            "Booster Cookie",
            "coins 50M"
    })
    void isCoinItemNameRejectsNonCoinDisplayNames(String displayName) {
        assertFalse(CoinFormat.isCoinItemName(displayName));
    }
}
