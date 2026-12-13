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
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarketCacheStoreTest {

    @TempDir
    Path tempDir;

    @Test
    void saveCreatesParentDirsAndRoundTripsSnapshot() {
        MarketCacheStore store = new MarketCacheStore();
        Path cacheFile = tempDir.resolve("nested/cache/market_cache.json");

        MarketSnapshot snapshot = new MarketSnapshot(
                Map.of("HYPERION", 1_800_000_000.0),
                Map.of("HYPERION", new AuctionAverage(1_750_000_000.0, 42.0)),
                Map.of("RECOMBOBULATOR_3000", new BazaarPrice(8_100_000.0, 7_900_000.0, 1200L, 950L)),
                1_700_000_000_000L,
                false,
                "moulberry,bazaar"
        );

        store.save(snapshot, cacheFile);
        assertTrue(Files.exists(cacheFile));

        Optional<MarketSnapshot> loaded = store.load(cacheFile);
        assertEquals(Optional.of(snapshot), loaded);
    }

    @Test
    void loadReturnsEmptyWhenFileIsMissingOrPathIsNull() {
        MarketCacheStore store = new MarketCacheStore();

        assertEquals(Optional.empty(), store.load(tempDir.resolve("missing.json")));
        assertEquals(Optional.empty(), store.load(null));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "   \n\t ",
            "null",
            "[]",
            "\"not an object\"",
            "{corrupt json"
    })
    void loadToleratesEmptyNullAndCorruptJsonWithoutThrowing(String content) throws Exception {
        MarketCacheStore store = new MarketCacheStore();
        Path cacheFile = tempDir.resolve("corrupt.json");
        Files.writeString(cacheFile, content, StandardCharsets.UTF_8);

        assertEquals(Optional.empty(), store.load(cacheFile));
    }

    @Test
    void saveHandlesIoErrorsAndNullInputsGracefully() throws Exception {
        MarketCacheStore store = new MarketCacheStore();
        Path existingDir = Files.createDirectory(tempDir.resolve("dir_not_file"));

        MarketSnapshot snapshot = new MarketSnapshot(
                Map.of("HYPERION", 1_800_000_000.0),
                Map.of(),
                Map.of(),
                1000L,
                false,
                "test"
        );

        assertDoesNotThrow(() -> store.save(snapshot, existingDir));
        assertDoesNotThrow(() -> store.save(snapshot, null));
        assertDoesNotThrow(() -> store.save(null, tempDir.resolve("ignored.json")));
    }

    @Test
    void isFreshChecksNonEmptyTtlAndClockBounds() {
        MarketSnapshot populated = new MarketSnapshot(
                Map.of("HYPERION", 1_800_000_000.0),
                Map.of(),
                Map.of(),
                10_000L,
                false,
                "test"
        );
        MarketSnapshot empty = new MarketSnapshot(Map.of(), Map.of(), Map.of(), 10_000L, false, "empty");

        assertTrue(MarketCacheStore.isFresh(populated, 5_000L, 10_000L));
        assertTrue(MarketCacheStore.isFresh(populated, 5_000L, 14_999L));

        assertFalse(MarketCacheStore.isFresh(populated, 5_000L, 15_000L));
        assertFalse(MarketCacheStore.isFresh(populated, 5_000L, 20_000L));
        assertFalse(MarketCacheStore.isFresh(populated, 5_000L, 9_999L));
        assertFalse(MarketCacheStore.isFresh(populated, 0L, 10_000L));
        assertFalse(MarketCacheStore.isFresh(populated, -100L, 10_000L));
        assertFalse(MarketCacheStore.isFresh(empty, 5_000L, 10_000L));
        assertFalse(MarketCacheStore.isFresh(populated.asStale(), 5_000L, 10_000L));
        assertFalse(MarketCacheStore.isFresh(null, 5_000L, 10_000L));
    }
}
