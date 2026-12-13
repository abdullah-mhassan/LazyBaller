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

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class MarketJsonParser {

    private MarketJsonParser() {
    }

    public static Map<String, Double> parseLowestBins(String json) {
        JsonObject root = parseRootObject(json);
        if (root == null) {
            return Map.of();
        }
        Map<String, Double> result = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            String key = normalizeKey(entry.getKey());
            if (key == null) {
                continue;
            }
            Double price = extractFiniteNonNegativeDouble(entry.getValue());
            if (price != null) {
                result.put(key, price);
            }
        }
        return Map.copyOf(result);
    }

    public static Map<String, AuctionAverage> parseAuctionAverages(String json) {
        JsonObject root = parseRootObject(json);
        if (root == null) {
            return Map.of();
        }
        Map<String, AuctionAverage> result = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            String key = normalizeKey(entry.getKey());
            JsonElement value = entry.getValue();
            if (key == null || value == null) {
                continue;
            }
            if (value.isJsonPrimitive()) {
                Double price = extractFiniteNonNegativeDouble(value);
                if (price != null) {
                    result.put(key, new AuctionAverage(price, -1.0));
                }
                continue;
            }
            if (value.isJsonObject()) {
                JsonObject obj = value.getAsJsonObject();
                Double price = extractAveragePrice(obj);
                if (price == null) {
                    continue;
                }
                Double sales = extractFiniteNonNegativeDouble(obj.get("sales"));
                double dailyVolume = sales != null ? sales : -1.0;
                result.put(key, new AuctionAverage(price, dailyVolume));
            }
        }
        return Map.copyOf(result);
    }

    public static Map<String, BazaarPrice> parseHypixelBazaar(String json) {
        JsonObject root = parseRootObject(json);
        if (root == null || !isSuccessTrue(root)) {
            return Map.of();
        }
        JsonElement productsElement = root.get("products");
        if (productsElement == null || !productsElement.isJsonObject()) {
            return Map.of();
        }
        JsonObject products = productsElement.getAsJsonObject();
        Map<String, BazaarPrice> result = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : products.entrySet()) {
            String key = normalizeKey(entry.getKey());
            JsonElement productEl = entry.getValue();
            if (key == null || productEl == null || !productEl.isJsonObject()) {
                continue;
            }
            JsonElement quickStatusEl = productEl.getAsJsonObject().get("quick_status");
            if (quickStatusEl == null || !quickStatusEl.isJsonObject()) {
                continue;
            }
            JsonObject quickStatus = quickStatusEl.getAsJsonObject();
            Double rawBuyPrice = extractFiniteDouble(quickStatus.get("buyPrice"));
            Double rawSellPrice = extractFiniteDouble(quickStatus.get("sellPrice"));
            if (rawBuyPrice == null && rawSellPrice == null) {
                continue;
            }
            double buyPrice = rawBuyPrice != null ? rawBuyPrice : 0.0;
            double sellPrice = rawSellPrice != null ? rawSellPrice : 0.0;
            long buyVolume = extractNonNegativeLong(quickStatus.get("buyVolume"));
            long sellVolume = extractNonNegativeLong(quickStatus.get("sellVolume"));
            result.put(key, new BazaarPrice(buyPrice, sellPrice, buyVolume, sellVolume));
        }
        return Map.copyOf(result);
    }

    public static Optional<AuctionAverage> parseCoflnetItemPrice(String json) {
        JsonObject root = parseRootObject(json);
        if (root == null) {
            return Optional.empty();
        }
        Double median = extractFiniteNonNegativeDouble(root.get("median"));
        Double lowest = extractFiniteNonNegativeDouble(root.get("lowest"));
        double selectedPrice;
        if (median != null && median > 0.0) {
            selectedPrice = median;
        } else if (lowest != null && lowest > 0.0) {
            selectedPrice = lowest;
        } else {
            return Optional.empty();
        }
        Double volume = extractFiniteNonNegativeDouble(root.get("volume"));
        return Optional.of(new AuctionAverage(selectedPrice, volume != null ? volume : -1.0));
    }

    private static JsonObject parseRootObject(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            JsonElement root = JsonParser.parseString(json);
            if (root == null || !root.isJsonObject()) {
                return null;
            }
            return root.getAsJsonObject();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static boolean isSuccessTrue(JsonObject root) {
        JsonElement success = root.get("success");
        if (success == null || !success.isJsonPrimitive()) {
            return false;
        }
        JsonPrimitive primitive = success.getAsJsonPrimitive();
        return primitive.isBoolean() && primitive.getAsBoolean();
    }

    private static String normalizeKey(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        return key.trim().toUpperCase(Locale.ROOT);
    }

    private static Double extractAveragePrice(JsonObject obj) {
        Double price = extractFiniteNonNegativeDouble(obj.get("price"));
        Double cleanPrice = extractFiniteNonNegativeDouble(obj.get("clean_price"));
        if (price != null && price > 0.0) {
            return price;
        }
        if (cleanPrice != null && cleanPrice > 0.0) {
            return cleanPrice;
        }
        if (price != null) {
            return price;
        }
        return cleanPrice;
    }

    private static Double extractFiniteNonNegativeDouble(JsonElement element) {
        Double value = extractFiniteDouble(element);
        if (value == null || value < 0.0) {
            return null;
        }
        return value == 0.0 ? 0.0 : value;
    }

    private static Double extractFiniteDouble(JsonElement element) {
        if (element == null || !element.isJsonPrimitive()) {
            return null;
        }
        JsonPrimitive primitive = element.getAsJsonPrimitive();
        if (!primitive.isNumber()) {
            return null;
        }
        try {
            double value = primitive.getAsDouble();
            return Double.isFinite(value) ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static long extractNonNegativeLong(JsonElement element) {
        if (element == null || !element.isJsonPrimitive()) {
            return 0L;
        }
        JsonPrimitive primitive = element.getAsJsonPrimitive();
        if (!primitive.isNumber()) {
            return 0L;
        }
        try {
            double asDouble = primitive.getAsDouble();
            if (!Double.isFinite(asDouble) || asDouble <= 0.0) {
                return 0L;
            }
            BigDecimal decimal = primitive.getAsBigDecimal();
            return Math.max(0L, decimal.longValue());
        } catch (NumberFormatException | ArithmeticException e) {
            return 0L;
        }
    }
}
