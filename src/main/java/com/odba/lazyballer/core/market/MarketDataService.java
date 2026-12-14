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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongSupplier;

public final class MarketDataService {

    public static final String HYSKY_LOWEST_BIN_URL = "https://hysky.de/api/auctions/lowestbins";
    public static final String HYSKY_AUCTION_AVERAGES_URL = "https://hysky.de/api/auctions/lowestbins/average?days=3";
    public static final String MOULBERRY_LOWEST_BIN_URL = "https://moulberry.codes/lowestbin.json";
    public static final String MOULBERRY_AUCTION_AVERAGES_URL = "https://moulberry.codes/auction_averages/3day.json";
    public static final String HYPIXEL_BAZAAR_URL = "https://api.hypixel.net/v2/skyblock/bazaar";

    private static final Logger LOGGER = LoggerFactory.getLogger("lazyballer");
    private static final Duration HTTP_TIMEOUT = Duration.ofSeconds(10);
    private static final String USER_AGENT = "LazyBaller-Mod";

    @FunctionalInterface
    public interface HttpFetcher {
        Optional<String> get(String url);
    }

    private final Path cacheFile;
    private final HttpFetcher fetcher;
    private final LongSupplier clock;
    private final MarketCacheStore cacheStore = new MarketCacheStore();
    private final AtomicReference<MarketSnapshot> currentSnapshot = new AtomicReference<>();
    private final AtomicBoolean refreshing = new AtomicBoolean(false);

    public MarketDataService(Path cacheFile) {
        this(cacheFile, createDefaultFetcher(), System::currentTimeMillis);
    }

    public MarketDataService(Path cacheFile, HttpFetcher fetcher, LongSupplier clock) {
        this.cacheFile = cacheFile;
        this.fetcher = Objects.requireNonNull(fetcher, "fetcher");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public void loadCacheOnStartup() {
        cacheStore.load(cacheFile).ifPresent(snapshot -> currentSnapshot.compareAndSet(null, snapshot));
    }

    public Optional<MarketSnapshot> currentSnapshot() {
        return Optional.ofNullable(currentSnapshot.get());
    }

    public CompletableFuture<Optional<MarketSnapshot>> refreshIfStaleAsync(long ttlMillis, Executor executor) {
        Objects.requireNonNull(executor, "executor");
        MarketSnapshot existing = currentSnapshot.get();
        if (MarketCacheStore.isFresh(existing, ttlMillis, clock.getAsLong())) {
            return CompletableFuture.completedFuture(Optional.of(existing));
        }
        return forceRefreshAsync(executor);
    }

    public CompletableFuture<Optional<MarketSnapshot>> forceRefreshAsync(Executor executor) {
        Objects.requireNonNull(executor, "executor");
        if (!refreshing.compareAndSet(false, true)) {
            return CompletableFuture.completedFuture(currentSnapshot());
        }
        try {
            return CompletableFuture.supplyAsync(() -> {
                try {
                    return refreshBlocking();
                } finally {
                    refreshing.set(false);
                }
            }, executor);
        } catch (RuntimeException | Error e) {
            refreshing.set(false);
            throw e;
        }
    }

    private Optional<MarketSnapshot> refreshBlocking() {
        MarketSnapshot previous = currentSnapshot.get();

        Map<String, Double> fetchedLowestBins = safeFetch(HYSKY_LOWEST_BIN_URL)
                .map(MarketJsonParser::parseLowestBins)
                .orElse(Map.of());
        if (fetchedLowestBins.isEmpty()) {
            fetchedLowestBins = safeFetch(MOULBERRY_LOWEST_BIN_URL)
                    .map(MarketJsonParser::parseLowestBins)
                    .orElse(Map.of());
        }
        Map<String, AuctionAverage> fetchedAuctionAverages = safeFetch(HYSKY_AUCTION_AVERAGES_URL)
                .map(MarketJsonParser::parseAuctionAverages)
                .orElse(Map.of());
        if (fetchedAuctionAverages.isEmpty()) {
            fetchedAuctionAverages = safeFetch(MOULBERRY_AUCTION_AVERAGES_URL)
                    .map(MarketJsonParser::parseAuctionAverages)
                    .orElse(Map.of());
        }
        Map<String, BazaarPrice> fetchedBazaarPrices = safeFetch(HYPIXEL_BAZAAR_URL)
                .map(MarketJsonParser::parseHypixelBazaar)
                .orElse(Map.of());

        boolean lowestBinOk = !fetchedLowestBins.isEmpty();
        boolean auctionAvgOk = !fetchedAuctionAverages.isEmpty();
        boolean bazaarOk = !fetchedBazaarPrices.isEmpty();

        if (lowestBinOk || auctionAvgOk || bazaarOk) {
            Map<String, Double> mergedLowestBins = lowestBinOk
                    ? fetchedLowestBins
                    : (previous != null ? previous.lowestBins() : Map.of());
            Map<String, AuctionAverage> mergedAuctionAverages = auctionAvgOk
                    ? fetchedAuctionAverages
                    : (previous != null ? previous.auctionAverages() : Map.of());
            Map<String, BazaarPrice> mergedBazaarPrices = bazaarOk
                    ? fetchedBazaarPrices
                    : (previous != null ? previous.bazaarPrices() : Map.of());

            String summary = buildSourceSummary(lowestBinOk, auctionAvgOk, bazaarOk);
            long fetchedAt = Math.max(0L, clock.getAsLong());
            MarketSnapshot fresh = new MarketSnapshot(
                    mergedLowestBins,
                    mergedAuctionAverages,
                    mergedBazaarPrices,
                    fetchedAt,
                    false,
                    summary
            );
            currentSnapshot.set(fresh);
            cacheStore.save(fresh, cacheFile);
            return Optional.of(fresh);
        }

        if (previous != null) {
            MarketSnapshot stale = previous.asStale();
            currentSnapshot.set(stale);
            return Optional.of(stale);
        }

        return Optional.empty();
    }

    private Optional<String> safeFetch(String url) {
        try {
            Optional<String> result = fetcher.get(url);
            return result != null ? result : Optional.empty();
        } catch (RuntimeException e) {
            LOGGER.warn("Unexpected error fetching market endpoint {}", url, e);
            return Optional.empty();
        }
    }

    private static String buildSourceSummary(boolean lowestBinOk, boolean auctionAvgOk, boolean bazaarOk) {
        List<String> sources = new ArrayList<>(3);
        if (lowestBinOk) {
            sources.add("lowestbin");
        }
        if (auctionAvgOk) {
            sources.add("auction_avg");
        }
        if (bazaarOk) {
            sources.add("bazaar");
        }
        return String.join(",", sources);
    }

    private static HttpFetcher createDefaultFetcher() {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(HTTP_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        return url -> {
            if (url == null || url.isBlank()) {
                return Optional.empty();
            }
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                        .timeout(HTTP_TIMEOUT)
                        .header("Accept", "application/json")
                        .header("User-Agent", USER_AGENT)
                        .GET()
                        .build();
                HttpResponse<String> response = client.send(
                        request,
                        HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
                );
                if (response.statusCode() == 200 && response.body() != null) {
                    return Optional.of(response.body());
                }
                LOGGER.warn("Market endpoint {} returned HTTP {}", url, response.statusCode());
                return Optional.empty();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                LOGGER.warn("Interrupted while fetching market endpoint {}", url, e);
                return Optional.empty();
            } catch (Exception e) {
                LOGGER.warn("Failed to fetch market endpoint {}", url, e);
                return Optional.empty();
            }
        };
    }
}
