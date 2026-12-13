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
        lowestBins = normalizeMap(lowestBins);
        auctionAverages = normalizeMap(auctionAverages);
        bazaarPrices = normalizeMap(bazaarPrices);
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

    private static <V> Map<String, V> normalizeMap(Map<String, V> map) {
        if (map == null || map.isEmpty()) {
            return Map.of();
        }
        Map<String, V> normalized = new LinkedHashMap<>(map.size());
        for (Map.Entry<String, V> entry : map.entrySet()) {
            String key = entry.getKey();
            V value = entry.getValue();
            if (key != null && !key.isBlank() && value != null) {
                normalized.put(key.trim().toUpperCase(Locale.ROOT), value);
            }
        }
        return normalized.isEmpty() ? Map.of() : Map.copyOf(normalized);
    }

    private static <V> V lookupNormalized(Map<String, V> map, String id) {
        if (id == null || id.isBlank() || map.isEmpty()) {
            return null;
        }
        return map.get(id.trim().toUpperCase(Locale.ROOT));
    }
}
