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

import com.odba.lazyballer.core.update.ModrinthUpdateClient.CheckResult;
import com.odba.lazyballer.core.update.ModrinthUpdateClient.CheckStatus;
import com.odba.lazyballer.core.update.ModrinthUpdateClient.HttpResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModrinthUpdateClientTest {

    private static final String EXPECTED_URI_26_2 =
            "https://api.modrinth.com/v2/project/lazyballer/version"
                    + "?loaders=%5B%22fabric%22%5D"
                    + "&game_versions=%5B%2226.2%22%5D"
                    + "&include_changelog=false";

    private static final String EXPECTED_USER_AGENT_0_1_0 =
            "abdullah-mhassan/LazyBaller/0.1.0 (https://github.com/abdullah-mhassan/LazyBaller)";

    @Test
    void exposesExpectedConstantsAndValidatesConstructorArguments() {
        assertEquals("lazyballer", ModrinthUpdateClient.PROJECT_SLUG);
        assertEquals(Duration.ofSeconds(5), ModrinthUpdateClient.CONNECT_TIMEOUT);
        assertEquals(Duration.ofSeconds(8), ModrinthUpdateClient.REQUEST_TIMEOUT);

        assertThrows(NullPointerException.class, () -> new ModrinthUpdateClient(null));

        ModrinthUpdateClient defaultClient = new ModrinthUpdateClient();
        assertEquals(CheckStatus.FAILED, defaultClient.checkBlocking("", "26.2", false).status());
    }

    @Test
    void buildVersionsUriEncodesFabricLoaderGameVersionAndIncludeChangelogFalse() {
        URI uri = ModrinthUpdateClient.buildVersionsUri("26.2");

        assertEquals(URI.create(EXPECTED_URI_26_2), uri);
        assertEquals("https", uri.getScheme());
        assertEquals("api.modrinth.com", uri.getHost());
        assertEquals("/v2/project/lazyballer/version", uri.getPath());
        assertEquals(
                "loaders=%5B%22fabric%22%5D&game_versions=%5B%2226.2%22%5D&include_changelog=false",
                uri.getRawQuery()
        );
        assertEquals(
                "loaders=[\"fabric\"]&game_versions=[\"26.2\"]&include_changelog=false",
                uri.getQuery()
        );
    }

    @Test
    void buildVersionsUriJsonEscapesAndUrlEncodesSpecialCharactersAndRejectsBlank() {
        URI escaped = ModrinthUpdateClient.buildVersionsUri("26.2 \"rc\"&evil=1");
        assertEquals(
                "https://api.modrinth.com/v2/project/lazyballer/version"
                        + "?loaders=%5B%22fabric%22%5D"
                        + "&game_versions=%5B%2226.2%20%5C%22rc%5C%22%26evil%3D1%22%5D"
                        + "&include_changelog=false",
                escaped.toString()
        );

        assertThrows(IllegalArgumentException.class, () -> ModrinthUpdateClient.buildVersionsUri(null));
        assertThrows(IllegalArgumentException.class, () -> ModrinthUpdateClient.buildVersionsUri(""));
        assertThrows(IllegalArgumentException.class, () -> ModrinthUpdateClient.buildVersionsUri("   "));
    }

    @Test
    void buildUserAgentFormatsVersionAndStripsControlCharactersWithUnknownFallback() {
        assertEquals(EXPECTED_USER_AGENT_0_1_0, ModrinthUpdateClient.buildUserAgent("0.1.0"));
        assertEquals(
                "abdullah-mhassan/LazyBaller/0.2.0-beta.1 (https://github.com/abdullah-mhassan/LazyBaller)",
                ModrinthUpdateClient.buildUserAgent("  0.2.0-beta.1\r\n\t\0  ")
        );
        assertEquals(
                "abdullah-mhassan/LazyBaller/0.1.0X-Injected: evil (https://github.com/abdullah-mhassan/LazyBaller)",
                ModrinthUpdateClient.buildUserAgent("0.1.0\r\nX-Injected: evil\u001B\u007F\u2122")
        );
        assertEquals(
                "abdullah-mhassan/LazyBaller/unknown (https://github.com/abdullah-mhassan/LazyBaller)",
                ModrinthUpdateClient.buildUserAgent(null)
        );
        assertEquals(
                "abdullah-mhassan/LazyBaller/unknown (https://github.com/abdullah-mhassan/LazyBaller)",
                ModrinthUpdateClient.buildUserAgent("")
        );
        assertEquals(
                "abdullah-mhassan/LazyBaller/unknown (https://github.com/abdullah-mhassan/LazyBaller)",
                ModrinthUpdateClient.buildUserAgent("   \r\n\t\0   ")
        );
    }

    @Test
    void checkResultNormalizesNullFieldsAndProvidesFactories() {
        UpdateInfo info = new UpdateInfo(
                "0.2.0",
                "release",
                "Ab12_x-Y",
                "https://modrinth.com/mod/lazyballer/version/Ab12_x-Y"
        );

        CheckResult available = CheckResult.updateAvailable(info);
        assertEquals(CheckStatus.UPDATE_AVAILABLE, available.status());
        assertEquals(Optional.of(info), available.updateInfo());
        assertEquals("", available.errorMessage());

        CheckResult upToDate = CheckResult.upToDate();
        assertEquals(CheckStatus.UP_TO_DATE, upToDate.status());
        assertEquals(Optional.empty(), upToDate.updateInfo());
        assertEquals("", upToDate.errorMessage());

        CheckResult failed = CheckResult.failed("HTTP 503");
        assertEquals(CheckStatus.FAILED, failed.status());
        assertEquals(Optional.empty(), failed.updateInfo());
        assertEquals("HTTP 503", failed.errorMessage());

        CheckResult failedNullMsg = CheckResult.failed(null);
        assertEquals(CheckStatus.FAILED, failedNullMsg.status());
        assertEquals(Optional.empty(), failedNullMsg.updateInfo());
        assertEquals("", failedNullMsg.errorMessage());

        CheckResult normalized = new CheckResult(CheckStatus.UP_TO_DATE, null, null);
        assertEquals(Optional.empty(), normalized.updateInfo());
        assertEquals("", normalized.errorMessage());

        assertThrows(NullPointerException.class, () -> CheckResult.updateAvailable(null));
        assertThrows(NullPointerException.class, () -> new CheckResult(null, Optional.empty(), ""));
    }

    @Test
    void checkBlockingReturnsUpdateAvailableForNewerListedFabricReleaseAndPassesExpectedRequestMetadata() {
        String body = """
                [
                  {
                    "id": "unlisted-999",
                    "project_id": "lazyballer",
                    "name": "LazyBaller 0.9.9",
                    "version_number": "0.9.9",
                    "version_type": "release",
                    "status": "unlisted",
                    "loaders": ["fabric"],
                    "game_versions": ["26.2"],
                    "files": []
                  },
                  {
                    "id": "beta-021",
                    "project_id": "lazyballer",
                    "name": "LazyBaller 0.2.1-beta.1",
                    "version_number": "0.2.1-beta.1",
                    "version_type": "beta",
                    "status": "listed",
                    "loaders": ["fabric"],
                    "game_versions": ["26.2"],
                    "files": []
                  },
                  {
                    "id": "rel-020",
                    "project_id": "lazyballer",
                    "name": "LazyBaller 0.2.0",
                    "version_number": "0.2.0",
                    "version_type": "release",
                    "status": "listed",
                    "loaders": ["fabric"],
                    "game_versions": ["26.2"],
                    "files": []
                  },
                  {
                    "id": "rel-010",
                    "project_id": "lazyballer",
                    "name": "LazyBaller 0.1.0",
                    "version_number": "0.1.0",
                    "version_type": "release",
                    "status": "listed",
                    "loaders": ["fabric"],
                    "game_versions": ["26.2"],
                    "files": []
                  }
                ]
                """;

        AtomicReference<URI> capturedUri = new AtomicReference<>();
        AtomicReference<String> capturedUserAgent = new AtomicReference<>();
        AtomicInteger fetchCalls = new AtomicInteger();
        ModrinthUpdateClient client = new ModrinthUpdateClient((uri, userAgent) -> {
            fetchCalls.incrementAndGet();
            capturedUri.set(uri);
            capturedUserAgent.set(userAgent);
            return new HttpResult(200, body);
        });

        CheckResult stableResult = client.checkBlocking("0.1.0", "26.2", false);

        assertEquals(1, fetchCalls.get());
        assertEquals(URI.create(EXPECTED_URI_26_2), capturedUri.get());
        assertEquals(EXPECTED_USER_AGENT_0_1_0, capturedUserAgent.get());
        assertEquals(CheckStatus.UPDATE_AVAILABLE, stableResult.status());
        assertEquals("", stableResult.errorMessage());
        assertEquals(
                Optional.of(new UpdateInfo(
                        "0.2.0",
                        "release",
                        "rel-020",
                        "https://modrinth.com/mod/lazyballer/version/rel-020"
                )),
                stableResult.updateInfo()
        );

        CheckResult betaResult = client.checkBlocking(" 0.1.0 ", " 26.2 ", true);
        assertEquals(2, fetchCalls.get());
        assertEquals(URI.create(EXPECTED_URI_26_2), capturedUri.get());
        assertEquals(EXPECTED_USER_AGENT_0_1_0, capturedUserAgent.get());
        assertEquals(CheckStatus.UPDATE_AVAILABLE, betaResult.status());
        assertEquals(
                Optional.of(new UpdateInfo(
                        "0.2.1-beta.1",
                        "beta",
                        "beta-021",
                        "https://modrinth.com/mod/lazyballer/version/beta-021"
                )),
                betaResult.updateInfo()
        );
    }

    @Test
    void checkBlockingReturnsUpToDateForEmptyArrayOrEqualAndOlderVersions() {
        ModrinthUpdateClient emptyArrayClient = new ModrinthUpdateClient(
                (uri, userAgent) -> new HttpResult(200, "[]")
        );
        CheckResult emptyResult = emptyArrayClient.checkBlocking("0.1.0", "26.2", false);
        assertEquals(CheckStatus.UP_TO_DATE, emptyResult.status());
        assertEquals(Optional.empty(), emptyResult.updateInfo());
        assertEquals("", emptyResult.errorMessage());

        String equalAndOlderJson = """
                [
                  {
                    "id": "rel-010",
                    "version_number": "0.1.0",
                    "version_type": "release",
                    "status": "listed",
                    "loaders": ["fabric"],
                    "game_versions": ["26.2"]
                  },
                  {
                    "id": "rel-009",
                    "version_number": "0.0.9",
                    "version_type": "release",
                    "status": "listed",
                    "loaders": ["fabric"],
                    "game_versions": ["26.2"]
                  },
                  {
                    "id": "beta-020",
                    "version_number": "0.2.0-beta.1",
                    "version_type": "beta",
                    "status": "listed",
                    "loaders": ["fabric"],
                    "game_versions": ["26.2"]
                  }
                ]
                """;
        ModrinthUpdateClient sameOrOlderClient = new ModrinthUpdateClient(
                (uri, userAgent) -> new HttpResult(200, equalAndOlderJson)
        );
        CheckResult upToDate = sameOrOlderClient.checkBlocking("0.1.0", "26.2", false);
        assertEquals(CheckStatus.UP_TO_DATE, upToDate.status());
        assertEquals(Optional.empty(), upToDate.updateInfo());
        assertEquals("", upToDate.errorMessage());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "   ",
            "<html>502 Bad Gateway</html>",
            "{}",
            "{\"error\":\"unexpected\"}",
            "[] trailing",
            "[unterminated"
    })
    void checkBlockingReturnsFailedForHttp200WithNonArrayOrMalformedBody(String invalidBody) {
        ModrinthUpdateClient client = new ModrinthUpdateClient(
                (uri, userAgent) -> new HttpResult(200, invalidBody)
        );

        CheckResult result = client.checkBlocking("0.1.0", "26.2", false);

        assertEquals(CheckStatus.FAILED, result.status());
        assertEquals(Optional.empty(), result.updateInfo());
        assertFalse(result.errorMessage().isBlank());
    }

    @ParameterizedTest
    @ValueSource(ints = {304, 404, 429, 500, 502, 503})
    void checkBlockingReturnsFailedForNon200HttpStatus(int statusCode) {
        ModrinthUpdateClient client = new ModrinthUpdateClient(
                (uri, userAgent) -> new HttpResult(statusCode, "[]")
        );

        CheckResult result = client.checkBlocking("0.1.0", "26.2", false);

        assertEquals(CheckStatus.FAILED, result.status());
        assertEquals(Optional.empty(), result.updateInfo());
        assertEquals("HTTP " + statusCode, result.errorMessage());
    }

    @Test
    void checkBlockingReturnsFailedOnIoExceptionRuntimeExceptionAndNullHttpResult() {
        ModrinthUpdateClient ioClient = new ModrinthUpdateClient((uri, userAgent) -> {
            throw new IOException("connection reset");
        });
        CheckResult ioResult = ioClient.checkBlocking("0.1.0", "26.2", false);
        assertEquals(CheckStatus.FAILED, ioResult.status());
        assertEquals(Optional.empty(), ioResult.updateInfo());
        assertTrue(ioResult.errorMessage().contains("connection reset"));

        ModrinthUpdateClient runtimeClient = new ModrinthUpdateClient((uri, userAgent) -> {
            throw new IllegalStateException("client failure");
        });
        CheckResult runtimeResult = runtimeClient.checkBlocking("0.1.0", "26.2", false);
        assertEquals(CheckStatus.FAILED, runtimeResult.status());
        assertEquals(Optional.empty(), runtimeResult.updateInfo());
        assertTrue(runtimeResult.errorMessage().contains("client failure"));

        ModrinthUpdateClient nullResultClient = new ModrinthUpdateClient((uri, userAgent) -> null);
        CheckResult nullResult = nullResultClient.checkBlocking("0.1.0", "26.2", false);
        assertEquals(CheckStatus.FAILED, nullResult.status());
        assertEquals(Optional.empty(), nullResult.updateInfo());
        assertFalse(nullResult.errorMessage().isBlank());
    }

    @Test
    void checkBlockingRestoresThreadInterruptFlagAndReturnsFailedOnInterruptedException() {
        ModrinthUpdateClient interruptedClient = new ModrinthUpdateClient((uri, userAgent) -> {
            throw new InterruptedException("request aborted");
        });

        try {
            CheckResult result = interruptedClient.checkBlocking("0.1.0", "26.2", false);

            assertEquals(CheckStatus.FAILED, result.status());
            assertEquals(Optional.empty(), result.updateInfo());
            assertFalse(result.errorMessage().isBlank());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t\n"})
    void checkBlockingRejectsBlankVersionsBeforeCallingFetcher(String blankValue) {
        AtomicInteger calls = new AtomicInteger();
        ModrinthUpdateClient client = new ModrinthUpdateClient((uri, userAgent) -> {
            calls.incrementAndGet();
            return new HttpResult(200, "[]");
        });

        CheckResult blankCurrent = client.checkBlocking(blankValue, "26.2", false);
        assertEquals(CheckStatus.FAILED, blankCurrent.status());
        assertEquals(Optional.empty(), blankCurrent.updateInfo());
        assertFalse(blankCurrent.errorMessage().isBlank());

        CheckResult blankMc = client.checkBlocking("0.1.0", blankValue, false);
        assertEquals(CheckStatus.FAILED, blankMc.status());
        assertEquals(Optional.empty(), blankMc.updateInfo());
        assertFalse(blankMc.errorMessage().isBlank());

        assertEquals(0, calls.get());
    }

    @Test
    void checkAsyncRunsOnSuppliedExecutorAndRejectsNullExecutor() throws Exception {
        String body = """
                [
                  {
                    "id": "async-020",
                    "version_number": "0.2.0",
                    "version_type": "release",
                    "status": "listed",
                    "loaders": ["fabric"],
                    "game_versions": ["26.2"]
                  }
                ]
                """;
        AtomicReference<String> executionThreadName = new AtomicReference<>();
        ModrinthUpdateClient client = new ModrinthUpdateClient((uri, userAgent) -> {
            executionThreadName.set(Thread.currentThread().getName());
            return new HttpResult(200, body);
        });

        assertThrows(
                NullPointerException.class,
                () -> client.checkAsync("0.1.0", "26.2", false, null)
        );

        ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
            Thread thread = new Thread(r, "update-checker-test-executor");
            thread.setDaemon(true);
            return thread;
        });
        try {
            CheckResult result = client.checkAsync("0.1.0", "26.2", false, executor)
                    .get(5, TimeUnit.SECONDS);

            assertEquals("update-checker-test-executor", executionThreadName.get());
            assertEquals(CheckStatus.UPDATE_AVAILABLE, result.status());
            assertEquals(
                    Optional.of(new UpdateInfo(
                            "0.2.0",
                            "release",
                            "async-020",
                            "https://modrinth.com/mod/lazyballer/version/async-020"
                    )),
                    result.updateInfo()
            );
        } finally {
            executor.shutdownNow();
        }
    }
}
