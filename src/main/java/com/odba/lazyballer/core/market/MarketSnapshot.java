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

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

public record MarketSnapshot(
        Map<String, Double> lowestBins,
        Map<String, AuctionAverage> auctionAverages,
        Map<String, BazaarPrice> bazaarPrices,
        long fetchedAtMillis,
        boolean stale,
        String sourceSummary
) {

    public MarketSnapshot {
        lowestBins = copyMap(lowestBins);
        auctionAverages = copyMap(auctionAverages);
        bazaarPrices = copyMap(bazaarPrices);
        fetchedAtMillis = Math.max(0L, fetchedAtMillis);
        sourceSummary = sourceSummary == null ? "" : sourceSummary;
    }

    public MarketSnapshot asStale() {
        return stale
                ? this
                : new MarketSnapshot(lowestBins, auctionAverages, bazaarPrices, fetchedAtMillis, true, sourceSummary);
    }

    public boolean isEmpty() {
        return lowestBins.isEmpty() && auctionAverages.isEmpty() && bazaarPrices.isEmpty();
    }

    public OptionalDouble findLowestBin(String id) {
        Double value = lookupNormalized(lowestBins, id);
        return value == null ? OptionalDouble.empty() : OptionalDouble.of(value);
    }

    public Optional<AuctionAverage> findAuctionAverage(String id) {
        return Optional.ofNullable(lookupNormalized(auctionAverages, id));
    }

    public Optional<BazaarPrice> findBazaarPrice(String id) {
        return Optional.ofNullable(lookupNormalized(bazaarPrices, id));
    }

    private static <V> Map<String, V> copyMap(Map<String, V> map) {
        if (map == null || map.isEmpty()) {
            return Map.of();
        }
        boolean hasNull = false;
        for (Map.Entry<String, V> entry : map.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                hasNull = true;
                break;
            }
        }
        if (!hasNull) {
            return Map.copyOf(map);
        }
        Map<String, V> cleaned = new LinkedHashMap<>();
        for (Map.Entry<String, V> entry : map.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                cleaned.put(entry.getKey(), entry.getValue());
            }
        }
        return Map.copyOf(cleaned);
    }

    private static <V> V lookupNormalized(Map<String, V> map, String id) {
        if (id == null || id.isBlank() || map.isEmpty()) {
            return null;
        }
        String normalized = id.trim().toUpperCase(Locale.ROOT);
        V exact = map.get(normalized);
        if (exact != null) {
            return exact;
        }
        for (Map.Entry<String, V> entry : map.entrySet()) {
            if (entry.getKey().trim().equalsIgnoreCase(normalized)) {
                return entry.getValue();
            }
        }
        return null;
    }
}
