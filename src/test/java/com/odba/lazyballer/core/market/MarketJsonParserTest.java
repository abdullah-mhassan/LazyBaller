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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarketJsonParserTest {

    @Test
    void parseLowestBinsNormalizesKeysAndSkipsInvalidEntries() {
        String json = """
                {
                  "hyperion": 1800000000.0,
                  "  necron_handle ": 820000000,
                  "FREE_ITEM": 0.0,
                  "NEGATIVE": -500.0,
                  "STRING_NUM": "12345",
                  "BOOLEAN_VAL": true,
                  "NULL_VAL": null,
                  "OBJ_VAL": {"price": 100},
                  "   ": 999.0
                }
                """;

        Map<String, Double> result = MarketJsonParser.parseLowestBins(json);

        assertEquals(3, result.size());
        assertEquals(1_800_000_000.0, result.get("HYPERION"));
        assertEquals(820_000_000.0, result.get("NECRON_HANDLE"));
        assertEquals(0.0, result.get("FREE_ITEM"));
        assertThrows(UnsupportedOperationException.class, () -> result.put("TEST", 1.0));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "   ",
            "null",
            "[]",
            "123",
            "\"text\"",
            "<html>502 Bad Gateway</html>",
            "{invalid",
            "{} trailing"
    })
    void parseLowestBinsReturnsEmptyMapOnNullBlankOrMalformedJson(String rawJson) {
        assertTrue(MarketJsonParser.parseLowestBins(rawJson).isEmpty());
    }

    @Test
    void parseAuctionAveragesSupportsObjectAndNumericEntriesAndNormalizesKeys() {
        String json = """
                {
                  "hyperion": {"price": 1750000000, "sales": 42},
                  "terminator": {"clean_price": 620000000.5, "sales": 18.5},
                  "giant_sword": {"price": 150000000, "clean_price": 140000000, "sales": 75},
                  "necron_handle": 810000000,
                  "no_sales_obj": {"price": 500000},
                  "negative_sales": {"price": 250000, "sales": -3},
                  "bad_price_neg": {"price": -100, "sales": 5},
                  "bad_price_str": {"price": "500", "sales": 5},
                  "empty_obj": {},
                  "neg_num": -42,
                  "bool_entry": false,
                  "null_entry": null,
                  "": 100
                }
                """;

        Map<String, AuctionAverage> result = MarketJsonParser.parseAuctionAverages(json);

        assertEquals(6, result.size());
        assertEquals(new AuctionAverage(1_750_000_000.0, 42.0), result.get("HYPERION"));
        assertEquals(new AuctionAverage(620_000_000.5, 18.5), result.get("TERMINATOR"));
        assertEquals(new AuctionAverage(150_000_000.0, 75.0), result.get("GIANT_SWORD"));
        assertEquals(new AuctionAverage(810_000_000.0, -1.0), result.get("NECRON_HANDLE"));
        assertEquals(new AuctionAverage(500_000.0, -1.0), result.get("NO_SALES_OBJ"));
        assertEquals(new AuctionAverage(250_000.0, -1.0), result.get("NEGATIVE_SALES"));
        assertThrows(UnsupportedOperationException.class, () -> result.put("X", new AuctionAverage(1, 1)));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "   ",
            "null",
            "[]",
            "<html>error</html>",
            "{broken"
    })
    void parseAuctionAveragesReturnsEmptyMapOnInvalidJson(String rawJson) {
        assertTrue(MarketJsonParser.parseAuctionAverages(rawJson).isEmpty());
    }

    @Test
    void parseHypixelBazaarParsesQuickStatusAndNormalizesProductIds() {
        String json = """
                {
                  "success": true,
                  "lastUpdated": 1700000000000,
                  "products": {
                    "recombobulator_3000": {
                      "product_id": "RECOMBOBULATOR_3000",
                      "quick_status": {
                        "buyPrice": 8100000.0,
                        "sellPrice": 7900000.0,
                        "buyVolume": 1200,
                        "sellVolume": 950
                      }
                    },
                    "enchanted_diamond": {
                      "quick_status": {
                        "buyPrice": -5.0,
                        "sellPrice": 1200.5,
                        "buyVolume": -10,
                        "sellVolume": 5000.0
                      }
                    },
                    "missing_quick_status": {
                      "product_id": "MISSING_QUICK_STATUS"
                    },
                    "non_object": "invalid",
                    "   ": {
                      "quick_status": {"buyPrice": 10.0, "sellPrice": 9.0, "buyVolume": 1, "sellVolume": 1}
                    }
                  }
                }
                """;

        Map<String, BazaarPrice> result = MarketJsonParser.parseHypixelBazaar(json);

        assertEquals(2, result.size());
        assertEquals(new BazaarPrice(8_100_000.0, 7_900_000.0, 1200L, 950L), result.get("RECOMBOBULATOR_3000"));
        assertEquals(new BazaarPrice(0.0, 1200.5, 0L, 5000L), result.get("ENCHANTED_DIAMOND"));
        assertThrows(UnsupportedOperationException.class, () -> result.put("X", new BazaarPrice(1, 1, 1, 1)));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "   ",
            "null",
            "[]",
            "{\"success\": false, \"products\": {\"A\": {\"quick_status\": {\"buyPrice\": 1}}}}",
            "{\"products\": {\"A\": {\"quick_status\": {\"buyPrice\": 1}}}}",
            "{\"success\": true}",
            "{\"success\": true, \"products\": []}",
            "{corrupt"
    })
    void parseHypixelBazaarReturnsEmptyMapOnUnsuccessfulOrMalformedJson(String rawJson) {
        assertTrue(MarketJsonParser.parseHypixelBazaar(rawJson).isEmpty());
    }

    @Test
    void parseCoflnetItemPricePrefersMedianThenLowestAndHandlesInvalidPayloads() {
        Optional<AuctionAverage> both = MarketJsonParser.parseCoflnetItemPrice(
                "{\"lowest\": 1800000000, \"median\": 1750000000, \"volume\": 12}"
        );
        assertEquals(Optional.of(new AuctionAverage(1_750_000_000.0, 12.0)), both);

        Optional<AuctionAverage> lowestFallback = MarketJsonParser.parseCoflnetItemPrice(
                "{\"lowest\": 1800000000, \"median\": 0}"
        );
        assertEquals(Optional.of(new AuctionAverage(1_800_000_000.0, -1.0)), lowestFallback);

        assertEquals(Optional.empty(), MarketJsonParser.parseCoflnetItemPrice("{\"lowest\": 0, \"median\": -5}"));
        assertEquals(Optional.empty(), MarketJsonParser.parseCoflnetItemPrice("{}"));
        assertEquals(Optional.empty(), MarketJsonParser.parseCoflnetItemPrice("[]"));
        assertEquals(Optional.empty(), MarketJsonParser.parseCoflnetItemPrice("not json"));
        assertEquals(Optional.empty(), MarketJsonParser.parseCoflnetItemPrice(null));
    }
}
