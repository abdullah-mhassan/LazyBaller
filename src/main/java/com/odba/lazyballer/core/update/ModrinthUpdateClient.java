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

package com.odba.lazyballer.core.update;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

public final class ModrinthUpdateClient {

    public static final String PROJECT_SLUG = "lazyballer";
    public static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    public static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(8);

    private static final String MODRINTH_VERSIONS_URL =
            "https://api.modrinth.com/v2/project/" + PROJECT_SLUG + "/version";
    private static final String REPO_URL = "https://github.com/abdullah-mhassan/LazyBaller";
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    @FunctionalInterface
    public interface HttpFetcher {
        HttpResult fetch(URI uri, String userAgent) throws IOException, InterruptedException;
    }

    public record HttpResult(int statusCode, String body) {
    }

    public enum CheckStatus {
        UPDATE_AVAILABLE,
        UP_TO_DATE,
        FAILED
    }

    public record CheckResult(
            CheckStatus status,
            Optional<UpdateInfo> updateInfo,
            String errorMessage
    ) {

        public CheckResult {
            Objects.requireNonNull(status, "status");
            updateInfo = updateInfo == null ? Optional.empty() : updateInfo;
            errorMessage = errorMessage == null ? "" : errorMessage;
        }

        public static CheckResult updateAvailable(UpdateInfo updateInfo) {
            return new CheckResult(
                    CheckStatus.UPDATE_AVAILABLE,
                    Optional.of(Objects.requireNonNull(updateInfo, "updateInfo")),
                    ""
            );
        }

        public static CheckResult upToDate() {
            return new CheckResult(CheckStatus.UP_TO_DATE, Optional.empty(), "");
        }

        public static CheckResult failed(String errorMessage) {
            return new CheckResult(CheckStatus.FAILED, Optional.empty(), errorMessage);
        }
    }

    private final HttpFetcher fetcher;

    public ModrinthUpdateClient() {
        this(createDefaultFetcher());
    }

    public ModrinthUpdateClient(HttpFetcher fetcher) {
        this.fetcher = Objects.requireNonNull(fetcher, "fetcher");
    }

    public static URI buildVersionsUri(String minecraftVersion) {
        if (minecraftVersion == null || minecraftVersion.isBlank()) {
            throw new IllegalArgumentException("minecraftVersion must not be blank");
        }
        String normalizedMcVersion = minecraftVersion.trim();
        String loadersParam = encodeQueryValue(GSON.toJson(List.of("fabric")));
        String gameVersionsParam = encodeQueryValue(GSON.toJson(List.of(normalizedMcVersion)));
        String url = MODRINTH_VERSIONS_URL
                + "?loaders=" + loadersParam
                + "&game_versions=" + gameVersionsParam
                + "&include_changelog=false";
        return URI.create(url);
    }

    public static String buildUserAgent(String currentVersion) {
        String safeVersion = sanitizeVersionForUserAgent(currentVersion);
        return "abdullah-mhassan/LazyBaller/" + safeVersion + " (" + REPO_URL + ")";
    }

    public CheckResult checkBlocking(String currentVersion, String minecraftVersion, boolean notifyBetaUpdates) {
        if (currentVersion == null || currentVersion.isBlank()) {
            return CheckResult.failed("Current mod version must not be blank");
        }
        if (minecraftVersion == null || minecraftVersion.isBlank()) {
            return CheckResult.failed("Minecraft version must not be blank");
        }

        String normalizedCurrentVersion = currentVersion.trim();
        String normalizedMinecraftVersion = minecraftVersion.trim();

        try {
            URI uri = buildVersionsUri(normalizedMinecraftVersion);
            String userAgent = buildUserAgent(normalizedCurrentVersion);
            HttpResult response = fetcher.fetch(uri, userAgent);
            if (response == null) {
                return CheckResult.failed("Empty HTTP response");
            }
            if (response.statusCode() != 200) {
                return CheckResult.failed("HTTP " + response.statusCode());
            }

            List<ModrinthVersion> versions = ModrinthVersionParser.parseVersionsStrict(response.body());
            Optional<UpdateInfo> latestUpdate = UpdateResolver.resolveLatestUpdate(
                    normalizedCurrentVersion,
                    normalizedMinecraftVersion,
                    notifyBetaUpdates,
                    versions
            );
            return latestUpdate.map(CheckResult::updateAvailable)
                    .orElseGet(CheckResult::upToDate);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return CheckResult.failed("Update check interrupted");
        } catch (JsonParseException e) {
            return CheckResult.failed("Invalid Modrinth JSON response: " + nonBlankMessage(e));
        } catch (IOException e) {
            return CheckResult.failed("Network error while checking updates: " + nonBlankMessage(e));
        } catch (RuntimeException e) {
            return CheckResult.failed("Unexpected error while checking updates: " + nonBlankMessage(e));
        }
    }

    public CompletableFuture<CheckResult> checkAsync(
            String currentVersion,
            String minecraftVersion,
            boolean notifyBetaUpdates,
            Executor executor
    ) {
        Objects.requireNonNull(executor, "executor");
        return CompletableFuture.supplyAsync(
                () -> checkBlocking(currentVersion, minecraftVersion, notifyBetaUpdates),
                executor
        );
    }

    private static HttpFetcher createDefaultFetcher() {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        return (uri, userAgent) -> {
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(REQUEST_TIMEOUT)
                    .header("Accept", "application/json")
                    .header("User-Agent", userAgent)
                    .GET()
                    .build();
            HttpResponse<String> response = client.send(
                    request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
            );
            return new HttpResult(response.statusCode(), response.body());
        };
    }

    private static String encodeQueryValue(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String sanitizeVersionForUserAgent(String rawVersion) {
        if (rawVersion == null) {
            return "unknown";
        }
        StringBuilder sanitized = new StringBuilder(rawVersion.length());
        for (int i = 0; i < rawVersion.length(); i++) {
            char c = rawVersion.charAt(i);
            if (c <= 0xFF && !Character.isISOControl(c)) {
                sanitized.append(c);
            }
        }
        String trimmed = sanitized.toString().trim();
        return trimmed.isEmpty() ? "unknown" : trimmed;
    }

    private static String nonBlankMessage(Throwable throwable) {
        String message = throwable.getMessage();
        if (message == null || message.isBlank()) {
            return throwable.getClass().getSimpleName();
        }
        return message;
    }
}
