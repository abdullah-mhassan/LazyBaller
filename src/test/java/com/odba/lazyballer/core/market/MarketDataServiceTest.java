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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarketDataServiceTest {

    @TempDir
    Path tempDir;

    private static final String LBIN_JSON = """
            {"HYPERION": 1800000000.0, "TERMINATOR": 620000000.0}
            """;

    private static final String AVG_JSON = """
            {"HYPERION": {"price": 1750000000.0, "sales": 42.0}}
            """;

    private static final String BAZAAR_JSON = """
            {
              "success": true,
              "products": {
                "RECOMBOBULATOR_3000": {
                  "quick_status": {
                    "buyPrice": 8100000.0,
                    "sellPrice": 7900000.0,
                    "buyVolume": 1200,
                    "sellVolume": 950
                  }
                }
              }
            }
            """;

    @Test
    void exposesExpectedEndpointConstants() {
        assertEquals("https://hysky.de/api/auctions/lowestbins", MarketDataService.HYSKY_LOWEST_BIN_URL);
        assertEquals("https://hysky.de/api/auctions/lowestbins/average?days=3", MarketDataService.HYSKY_AUCTION_AVERAGES_URL);
        assertEquals("https://moulberry.codes/lowestbin.json", MarketDataService.MOULBERRY_LOWEST_BIN_URL);
        assertEquals("https://moulberry.codes/auction_averages/3day.json", MarketDataService.MOULBERRY_AUCTION_AVERAGES_URL);
        assertEquals("https://api.hypixel.net/v2/skyblock/bazaar", MarketDataService.HYPIXEL_BAZAAR_URL);
    }

    @Test
    void loadCacheOnStartupLoadsPersistedSnapshotAndSkipsFreshRefresh() throws Exception {
        Path cacheFile = tempDir.resolve("market_cache.json");
        MarketSnapshot saved = new MarketSnapshot(
                Map.of("HYPERION", 1_700_000_000.0),
                Map.of("HYPERION", new AuctionAverage(1_650_000_000.0, 30.0)),
                Map.of("RECOMBOBULATOR_3000", new BazaarPrice(8_000_000.0, 7_800_000.0, 1000L, 800L)),
                100_000L,
                false,
                "cached"
        );
        new MarketCacheStore().save(saved, cacheFile);

        AtomicInteger httpCalls = new AtomicInteger();
        AtomicLong clock = new AtomicLong(101_000L);
        MarketDataService service = new MarketDataService(cacheFile, url -> {
            httpCalls.incrementAndGet();
            return Optional.empty();
        }, clock::get);

        assertTrue(service.currentSnapshot().isEmpty());
        service.loadCacheOnStartup();
        assertEquals(Optional.of(saved), service.currentSnapshot());

        CompletableFuture<Optional<MarketSnapshot>> future = service.refreshIfStaleAsync(60_000L, Runnable::run);
        assertTrue(future.isDone());
        assertEquals(Optional.of(saved), future.get());
        assertEquals(0, httpCalls.get());
    }

    @Test
    void fullFetchPopulatesSnapshotFromHySkyPrimaryAndSavesToDisk() throws Exception {
        Path cacheFile = tempDir.resolve("nested/market_cache.json");
        AtomicLong clock = new AtomicLong(500_000L);
        List<String> requestedUrls = new ArrayList<>();

        MarketDataService service = new MarketDataService(cacheFile, url -> {
            requestedUrls.add(url);
            if (MarketDataService.HYSKY_LOWEST_BIN_URL.equals(url)) {
                return Optional.of(LBIN_JSON);
            }
            if (MarketDataService.HYSKY_AUCTION_AVERAGES_URL.equals(url)) {
                return Optional.of(AVG_JSON);
            }
            if (MarketDataService.HYPIXEL_BAZAAR_URL.equals(url)) {
                return Optional.of(BAZAAR_JSON);
            }
            return Optional.empty();
        }, clock::get);

        Optional<MarketSnapshot> result = service.refreshIfStaleAsync(60_000L, Runnable::run).get();

        assertTrue(result.isPresent());
        assertEquals(
                List.of(
                        MarketDataService.HYSKY_LOWEST_BIN_URL,
                        MarketDataService.HYSKY_AUCTION_AVERAGES_URL,
                        MarketDataService.HYPIXEL_BAZAAR_URL
                ),
                requestedUrls
        );
        MarketSnapshot snapshot = result.get();
        assertFalse(snapshot.stale());
        assertEquals(500_000L, snapshot.fetchedAtMillis());
        assertEquals(OptionalDouble.of(1_800_000_000.0), snapshot.findLowestBin("hyperion"));
        assertEquals(Optional.of(new AuctionAverage(1_750_000_000.0, 42.0)), snapshot.findAuctionAverage("hyperion"));
        assertEquals(
                Optional.of(new BazaarPrice(8_100_000.0, 7_900_000.0, 1200L, 950L)),
                snapshot.findBazaarPrice("RECOMBOBULATOR_3000")
        );
        assertEquals(Optional.of(snapshot), service.currentSnapshot());

        assertTrue(Files.exists(cacheFile));
        assertEquals(Optional.of(snapshot), new MarketCacheStore().load(cacheFile));
    }

    @Test
    void fallsBackToMoulberryWhenHySkyFailsOrReturnsEmpty() throws Exception {
        Path cacheFile = tempDir.resolve("fallback/market_cache.json");
        AtomicLong clock = new AtomicLong(600_000L);
        List<String> requestedUrls = new ArrayList<>();

        MarketDataService service = new MarketDataService(cacheFile, url -> {
            requestedUrls.add(url);
            if (MarketDataService.HYSKY_LOWEST_BIN_URL.equals(url)) {
                return Optional.empty();
            }
            if (MarketDataService.HYSKY_AUCTION_AVERAGES_URL.equals(url)) {
                return Optional.of("{}");
            }
            if (MarketDataService.MOULBERRY_LOWEST_BIN_URL.equals(url)) {
                return Optional.of(LBIN_JSON);
            }
            if (MarketDataService.MOULBERRY_AUCTION_AVERAGES_URL.equals(url)) {
                return Optional.of(AVG_JSON);
            }
            if (MarketDataService.HYPIXEL_BAZAAR_URL.equals(url)) {
                return Optional.of(BAZAAR_JSON);
            }
            return Optional.empty();
        }, clock::get);

        Optional<MarketSnapshot> result = service.forceRefreshAsync(Runnable::run).get();

        assertTrue(result.isPresent());
        assertEquals(
                List.of(
                        MarketDataService.HYSKY_LOWEST_BIN_URL,
                        MarketDataService.MOULBERRY_LOWEST_BIN_URL,
                        MarketDataService.HYSKY_AUCTION_AVERAGES_URL,
                        MarketDataService.MOULBERRY_AUCTION_AVERAGES_URL,
                        MarketDataService.HYPIXEL_BAZAAR_URL
                ),
                requestedUrls
        );
        MarketSnapshot snapshot = result.get();
        assertFalse(snapshot.stale());
        assertEquals(OptionalDouble.of(1_800_000_000.0), snapshot.findLowestBin("HYPERION"));
        assertEquals(Optional.of(new AuctionAverage(1_750_000_000.0, 42.0)), snapshot.findAuctionAverage("HYPERION"));
        assertEquals(
                Optional.of(new BazaarPrice(8_100_000.0, 7_900_000.0, 1200L, 950L)),
                snapshot.findBazaarPrice("RECOMBOBULATOR_3000")
        );
    }

    @Test
    void partialApiFailureMergesFreshSourceWithCachedSources() throws Exception {
        Path cacheFile = tempDir.resolve("market_cache.json");
        MarketSnapshot initial = new MarketSnapshot(
                Map.of("HYPERION", 1_700_000_000.0),
                Map.of("HYPERION", new AuctionAverage(1_650_000_000.0, 30.0)),
                Map.of("RECOMBOBULATOR_3000", new BazaarPrice(7_000_000.0, 6_800_000.0, 500L, 400L)),
                100_000L,
                false,
                "initial"
        );
        new MarketCacheStore().save(initial, cacheFile);

        AtomicLong clock = new AtomicLong(200_000L);
        MarketDataService service = new MarketDataService(cacheFile, url -> {
            if (MarketDataService.HYPIXEL_BAZAAR_URL.equals(url)) {
                return Optional.of(BAZAAR_JSON);
            }
            return Optional.empty();
        }, clock::get);
        service.loadCacheOnStartup();

        Optional<MarketSnapshot> refreshed = service.refreshIfStaleAsync(10_000L, Runnable::run).get();
        assertTrue(refreshed.isPresent());
        MarketSnapshot merged = refreshed.get();
        assertFalse(merged.stale());
        assertEquals(200_000L, merged.fetchedAtMillis());
        assertEquals(OptionalDouble.of(1_700_000_000.0), merged.findLowestBin("HYPERION"));
        assertEquals(Optional.of(new AuctionAverage(1_650_000_000.0, 30.0)), merged.findAuctionAverage("HYPERION"));
        assertEquals(
                Optional.of(new BazaarPrice(8_100_000.0, 7_900_000.0, 1200L, 950L)),
                merged.findBazaarPrice("RECOMBOBULATOR_3000")
        );
    }

    @Test
    void totalOfflineOrMalformedFallbackMarksExistingSnapshotStaleOrReturnsEmpty() throws Exception {
        Path cacheFile = tempDir.resolve("market_cache.json");
        AtomicLong clock = new AtomicLong(300_000L);

        MarketDataService noCacheService = new MarketDataService(cacheFile, url -> Optional.empty(), clock::get);
        assertEquals(Optional.empty(), noCacheService.forceRefreshAsync(Runnable::run).get());
        assertEquals(Optional.empty(), noCacheService.currentSnapshot());

        MarketSnapshot cached = new MarketSnapshot(
                Map.of("HYPERION", 1_700_000_000.0),
                Map.of(),
                Map.of(),
                100_000L,
                false,
                "initial"
        );
        new MarketCacheStore().save(cached, cacheFile);

        MarketDataService malformedService = new MarketDataService(cacheFile, url -> {
            if (MarketDataService.HYPIXEL_BAZAAR_URL.equals(url)) {
                return Optional.of("{\"success\": false}");
            }
            return Optional.of("<html>502 Bad Gateway</html>");
        }, clock::get);
        malformedService.loadCacheOnStartup();

        Optional<MarketSnapshot> fallback = malformedService.forceRefreshAsync(Runnable::run).get();
        assertTrue(fallback.isPresent());
        assertTrue(fallback.get().stale());
        assertEquals(OptionalDouble.of(1_700_000_000.0), fallback.get().findLowestBin("HYPERION"));
        assertTrue(malformedService.currentSnapshot().orElseThrow().stale());
    }

    @Test
    void forceRefreshDeduplicatesConcurrentCallsAndClearsGuardAfterFailure() throws Exception {
        Path cacheFile = tempDir.resolve("market_cache.json");
        AtomicLong clock = new AtomicLong(400_000L);
        CountDownLatch enteredFetch = new CountDownLatch(1);
        CountDownLatch releaseFetch = new CountDownLatch(1);
        AtomicInteger fetchCalls = new AtomicInteger();

        MarketDataService service = new MarketDataService(cacheFile, url -> {
            fetchCalls.incrementAndGet();
            if (MarketDataService.HYSKY_LOWEST_BIN_URL.equals(url)) {
                enteredFetch.countDown();
                try {
                    releaseFetch.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return Optional.of(LBIN_JSON);
            }
            if (MarketDataService.HYSKY_AUCTION_AVERAGES_URL.equals(url)) {
                return Optional.of(AVG_JSON);
            }
            return Optional.empty();
        }, clock::get);

        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            CompletableFuture<Optional<MarketSnapshot>> first = service.forceRefreshAsync(executor);
            assertTrue(enteredFetch.await(5, TimeUnit.SECONDS));

            CompletableFuture<Optional<MarketSnapshot>> duplicate = service.forceRefreshAsync(executor);
            assertTrue(duplicate.isDone());
            assertEquals(Optional.empty(), duplicate.get());

            releaseFetch.countDown();
            Optional<MarketSnapshot> firstResult = first.get(5, TimeUnit.SECONDS);
            assertTrue(firstResult.isPresent());
            assertEquals(3, fetchCalls.get());

            // Guard was cleared in finally, so a subsequent refresh can run
            Optional<MarketSnapshot> secondResult = service.forceRefreshAsync(executor).get(5, TimeUnit.SECONDS);
            assertTrue(secondResult.isPresent());
            assertEquals(6, fetchCalls.get());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void forceRefreshClearsSingleFlightGuardEvenWhenFetcherThrowsRuntimeException() throws Exception {
        Path cacheFile = tempDir.resolve("market_cache.json");
        AtomicInteger calls = new AtomicInteger();

        MarketDataService service = new MarketDataService(cacheFile, url -> {
            if (calls.incrementAndGet() <= 5) {
                throw new IllegalStateException("boom");
            }
            if (MarketDataService.HYSKY_LOWEST_BIN_URL.equals(url)) {
                return Optional.of(LBIN_JSON);
            }
            return Optional.empty();
        }, () -> 123_456L);

        assertEquals(Optional.empty(), service.forceRefreshAsync(Runnable::run).get());

        Optional<MarketSnapshot> recovered = service.forceRefreshAsync(Runnable::run).get();
        assertTrue(recovered.isPresent());
        assertEquals(OptionalDouble.of(1_800_000_000.0), recovered.get().findLowestBin("HYPERION"));
    }
}
