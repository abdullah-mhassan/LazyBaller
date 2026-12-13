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

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarketSnapshotTest {

    @Test
    void auctionAverageClampsInvalidPriceAndUnknownVolume() {
        AuctionAverage nanValues = new AuctionAverage(Double.NaN, Double.NaN);
        assertEquals(0.0, nanValues.averagePrice());
        assertEquals(-1.0, nanValues.dailyVolume());

        AuctionAverage negativeValues = new AuctionAverage(-500.0, -5.0);
        assertEquals(0.0, negativeValues.averagePrice());
        assertEquals(-1.0, negativeValues.dailyVolume());

        AuctionAverage infiniteValues = new AuctionAverage(Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY);
        assertEquals(0.0, infiniteValues.averagePrice());
        assertEquals(-1.0, infiniteValues.dailyVolume());

        AuctionAverage validZeroVolume = new AuctionAverage(1_500_000.0, 0.0);
        assertEquals(1_500_000.0, validZeroVolume.averagePrice());
        assertEquals(0.0, validZeroVolume.dailyVolume());
    }

    @Test
    void bazaarPriceClampsNegativeAndNonFiniteValuesToZero() {
        BazaarPrice clamped = new BazaarPrice(Double.NaN, -10.5, -42L, -1L);
        assertEquals(0.0, clamped.buyPrice());
        assertEquals(0.0, clamped.sellPrice());
        assertEquals(0L, clamped.buyVolume());
        assertEquals(0L, clamped.sellVolume());

        BazaarPrice infinite = new BazaarPrice(Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 100L, 200L);
        assertEquals(0.0, infinite.buyPrice());
        assertEquals(0.0, infinite.sellPrice());
        assertEquals(100L, infinite.buyVolume());
        assertEquals(200L, infinite.sellVolume());
    }

    @Test
    void marketSnapshotProvidesDefensiveCopiesDefaultsAndHelpers() {
        Map<String, Double> mutableBins = new HashMap<>();
        mutableBins.put("HYPERION", 1_800_000_000.0);
        mutableBins.put(null, 100.0);
        mutableBins.put("NULL_VAL", null);

        Map<String, AuctionAverage> mutableAverages = new HashMap<>();
        mutableAverages.put("Hyperion", new AuctionAverage(1_750_000_000.0, 42.0));

        Map<String, BazaarPrice> mutableBazaar = new HashMap<>();
        mutableBazaar.put("RECOMBOBULATOR_3000", new BazaarPrice(8_100_000.0, 7_900_000.0, 1200L, 950L));

        MarketSnapshot snapshot = new MarketSnapshot(
                mutableBins,
                mutableAverages,
                mutableBazaar,
                -100L,
                false,
                null
        );

        mutableBins.put("TERMINATOR", 600_000_000.0);

        assertEquals(1, snapshot.lowestBins().size());
        assertEquals(0L, snapshot.fetchedAtMillis());
        assertFalse(snapshot.stale());
        assertEquals("", snapshot.sourceSummary());
        assertFalse(snapshot.isEmpty());

        assertThrows(UnsupportedOperationException.class, () -> snapshot.lowestBins().put("X", 1.0));
        assertThrows(UnsupportedOperationException.class, () -> snapshot.auctionAverages().put("X", new AuctionAverage(1, 1)));
        assertThrows(UnsupportedOperationException.class, () -> snapshot.bazaarPrices().put("X", new BazaarPrice(1, 1, 1, 1)));

        assertEquals(OptionalDouble.of(1_800_000_000.0), snapshot.findLowestBin("hyperion"));
        assertEquals(OptionalDouble.of(1_800_000_000.0), snapshot.findLowestBin(" HYPERION "));
        assertEquals(OptionalDouble.empty(), snapshot.findLowestBin("MISSING"));
        assertEquals(OptionalDouble.empty(), snapshot.findLowestBin(" "));
        assertEquals(OptionalDouble.empty(), snapshot.findLowestBin(null));

        assertEquals(Optional.of(new AuctionAverage(1_750_000_000.0, 42.0)), snapshot.findAuctionAverage("HYPERION"));
        assertEquals(Optional.empty(), snapshot.findAuctionAverage(null));

        assertEquals(
                Optional.of(new BazaarPrice(8_100_000.0, 7_900_000.0, 1200L, 950L)),
                snapshot.findBazaarPrice("recombobulator_3000")
        );
        assertEquals(Optional.empty(), snapshot.findBazaarPrice(" "));

        MarketSnapshot stale = snapshot.asStale();
        assertTrue(stale.stale());
        assertEquals(snapshot.lowestBins(), stale.lowestBins());
        assertEquals(snapshot.auctionAverages(), stale.auctionAverages());
        assertEquals(snapshot.bazaarPrices(), stale.bazaarPrices());
        assertEquals(snapshot.fetchedAtMillis(), stale.fetchedAtMillis());
        assertEquals(snapshot.sourceSummary(), stale.sourceSummary());
    }

    @Test
    void emptySnapshotHandlesNullMapsAndReportsIsEmpty() {
        MarketSnapshot empty = new MarketSnapshot(null, null, null, 1234L, false, "test");
        assertTrue(empty.isEmpty());
        assertTrue(empty.lowestBins().isEmpty());
        assertTrue(empty.auctionAverages().isEmpty());
        assertTrue(empty.bazaarPrices().isEmpty());
        assertEquals(1234L, empty.fetchedAtMillis());
        assertEquals("test", empty.sourceSummary());
    }

    @Test
    void normalizesMapKeysToTrimmedUppercaseAtConstruction() {
        MarketSnapshot snapshot = new MarketSnapshot(
                Map.of("  hyperion ", 1_500_000_000.0),
                Map.of("  giant_sword\t", new AuctionAverage(100_000_000.0, 5.0)),
                Map.of(" recombobulator_3000 ", new BazaarPrice(8_000_000.0, 7_800_000.0, 100L, 100L)),
                1000L,
                false,
                "test"
        );

        assertTrue(snapshot.lowestBins().containsKey("HYPERION"));
        assertTrue(snapshot.auctionAverages().containsKey("GIANT_SWORD"));
        assertTrue(snapshot.bazaarPrices().containsKey("RECOMBOBULATOR_3000"));
        assertEquals(OptionalDouble.of(1_500_000_000.0), snapshot.findLowestBin("hyperion"));
        assertEquals(Optional.of(new AuctionAverage(100_000_000.0, 5.0)), snapshot.findAuctionAverage("GIANT_SWORD"));
        assertEquals(
                Optional.of(new BazaarPrice(8_000_000.0, 7_800_000.0, 100L, 100L)),
                snapshot.findBazaarPrice("Recombobulator_3000")
        );
    }
}
