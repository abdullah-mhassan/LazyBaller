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
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UpdateSessionTrackerTest {

    private static final UpdateInfo UPDATE_0_2_0 = new UpdateInfo(
            "0.2.0",
            "release",
            "rel-020",
            "https://modrinth.com/mod/lazyballer/version/rel-020"
    );

    private static final UpdateInfo UPDATE_0_2_1_BETA = new UpdateInfo(
            "0.2.1-beta.1",
            "beta",
            "beta-021",
            "https://modrinth.com/mod/lazyballer/version/beta-021"
    );

    @Test
    void beginStartupCheckReturnsTrueOncePerInstance() {
        UpdateSessionTracker tracker = new UpdateSessionTracker();

        assertTrue(tracker.beginStartupCheck());
        assertFalse(tracker.beginStartupCheck());
        assertFalse(tracker.beginStartupCheck());

        UpdateSessionTracker nextLaunchTracker = new UpdateSessionTracker();
        assertTrue(nextLaunchTracker.beginStartupCheck());
        assertFalse(nextLaunchTracker.beginStartupCheck());
    }

    @Test
    void deliversPendingUpdateOnceOnFirstSkyBlockEntryAndNeverRepeats() {
        UpdateSessionTracker tracker = new UpdateSessionTracker();
        assertFalse(tracker.hasPendingStartupUpdate());

        assertEquals(
                Optional.empty(),
                tracker.onStartupCheckCompleted(CheckResult.updateAvailable(UPDATE_0_2_0), false)
        );
        assertTrue(tracker.hasPendingStartupUpdate());

        assertEquals(Optional.of(UPDATE_0_2_0), tracker.onSkyBlockEntered());
        assertFalse(tracker.hasPendingStartupUpdate());
        assertEquals(Optional.empty(), tracker.onSkyBlockEntered());
        assertEquals(Optional.empty(), tracker.onSkyBlockEntered());
    }

    @Test
    void deliversImmediatelyWhenCheckCompletesWhileAlreadyInSkyBlockAndNeverRepeats() {
        UpdateSessionTracker tracker = new UpdateSessionTracker();

        assertEquals(Optional.empty(), tracker.onSkyBlockEntered());
        assertFalse(tracker.hasPendingStartupUpdate());
        assertEquals(
                Optional.of(UPDATE_0_2_1_BETA),
                tracker.onStartupCheckCompleted(CheckResult.updateAvailable(UPDATE_0_2_1_BETA), true)
        );

        assertFalse(tracker.hasPendingStartupUpdate());
        assertEquals(Optional.empty(), tracker.onSkyBlockEntered());
    }

    @Test
    void ignoresSubsequentStartupCompletionsAfterNoticeWasDelivered() {
        UpdateSessionTracker inSkyBlockDeliveryTracker = new UpdateSessionTracker();
        assertEquals(
                Optional.of(UPDATE_0_2_0),
                inSkyBlockDeliveryTracker.onStartupCheckCompleted(CheckResult.updateAvailable(UPDATE_0_2_0), true)
        );
        assertFalse(inSkyBlockDeliveryTracker.hasPendingStartupUpdate());
        assertEquals(
                Optional.empty(),
                inSkyBlockDeliveryTracker.onStartupCheckCompleted(CheckResult.updateAvailable(UPDATE_0_2_1_BETA), false)
        );
        assertEquals(
                Optional.empty(),
                inSkyBlockDeliveryTracker.onStartupCheckCompleted(CheckResult.updateAvailable(UPDATE_0_2_1_BETA), true)
        );
        assertFalse(inSkyBlockDeliveryTracker.hasPendingStartupUpdate());
        assertEquals(Optional.empty(), inSkyBlockDeliveryTracker.onSkyBlockEntered());

        UpdateSessionTracker deferredDeliveryTracker = new UpdateSessionTracker();
        assertEquals(
                Optional.empty(),
                deferredDeliveryTracker.onStartupCheckCompleted(CheckResult.updateAvailable(UPDATE_0_2_0), false)
        );
        assertTrue(deferredDeliveryTracker.hasPendingStartupUpdate());
        assertEquals(Optional.of(UPDATE_0_2_0), deferredDeliveryTracker.onSkyBlockEntered());
        assertFalse(deferredDeliveryTracker.hasPendingStartupUpdate());
        assertEquals(
                Optional.empty(),
                deferredDeliveryTracker.onStartupCheckCompleted(CheckResult.updateAvailable(UPDATE_0_2_1_BETA), true)
        );
        assertEquals(
                Optional.empty(),
                deferredDeliveryTracker.onStartupCheckCompleted(CheckResult.updateAvailable(UPDATE_0_2_1_BETA), false)
        );
        assertFalse(deferredDeliveryTracker.hasPendingStartupUpdate());
        assertEquals(Optional.empty(), deferredDeliveryTracker.onSkyBlockEntered());
    }

    @Test
    void nonUpdateOrEmptyResultsNeverDeliverOrPrematurelyConsumeStartupNotice() {
        UpdateSessionTracker tracker = new UpdateSessionTracker();
        CheckResult updateAvailableWithoutInfo = new CheckResult(
                CheckStatus.UPDATE_AVAILABLE,
                Optional.empty(),
                ""
        );
        CheckResult upToDateWithPayload = new CheckResult(
                CheckStatus.UP_TO_DATE,
                Optional.of(UPDATE_0_2_0),
                ""
        );
        CheckResult failedWithPayload = new CheckResult(
                CheckStatus.FAILED,
                Optional.of(UPDATE_0_2_0),
                "unexpected failure"
        );

        assertEquals(Optional.empty(), tracker.onStartupCheckCompleted(null, false));
        assertEquals(Optional.empty(), tracker.onStartupCheckCompleted(null, true));
        assertEquals(Optional.empty(), tracker.onStartupCheckCompleted(CheckResult.upToDate(), false));
        assertEquals(Optional.empty(), tracker.onStartupCheckCompleted(CheckResult.upToDate(), true));
        assertEquals(Optional.empty(), tracker.onStartupCheckCompleted(CheckResult.failed("HTTP 503"), false));
        assertEquals(Optional.empty(), tracker.onStartupCheckCompleted(CheckResult.failed("timeout"), true));
        assertEquals(Optional.empty(), tracker.onStartupCheckCompleted(updateAvailableWithoutInfo, false));
        assertEquals(Optional.empty(), tracker.onStartupCheckCompleted(updateAvailableWithoutInfo, true));
        assertEquals(Optional.empty(), tracker.onStartupCheckCompleted(upToDateWithPayload, false));
        assertEquals(Optional.empty(), tracker.onStartupCheckCompleted(upToDateWithPayload, true));
        assertEquals(Optional.empty(), tracker.onStartupCheckCompleted(failedWithPayload, false));
        assertEquals(Optional.empty(), tracker.onStartupCheckCompleted(failedWithPayload, true));
        assertFalse(tracker.hasPendingStartupUpdate());
        assertEquals(Optional.empty(), tracker.onSkyBlockEntered());

        assertEquals(
                Optional.empty(),
                tracker.onStartupCheckCompleted(CheckResult.updateAvailable(UPDATE_0_2_0), false)
        );
        assertTrue(tracker.hasPendingStartupUpdate());
        assertEquals(Optional.empty(), tracker.onStartupCheckCompleted(CheckResult.failed("late error"), false));
        assertTrue(tracker.hasPendingStartupUpdate());
        assertEquals(Optional.of(UPDATE_0_2_0), tracker.onSkyBlockEntered());
        assertFalse(tracker.hasPendingStartupUpdate());
        assertEquals(Optional.empty(), tracker.onSkyBlockEntered());
    }

    @Test
    void manualCheckLockPreventsConcurrentOverlapAndReleasesOnEnd() {
        UpdateSessionTracker tracker = new UpdateSessionTracker();

        tracker.endManualCheck();
        assertTrue(tracker.tryBeginManualCheck());
        assertFalse(tracker.tryBeginManualCheck());

        tracker.endManualCheck();
        assertTrue(tracker.tryBeginManualCheck());
        assertFalse(tracker.tryBeginManualCheck());

        tracker.endManualCheck();
        tracker.endManualCheck();
        assertTrue(tracker.tryBeginManualCheck());
    }

    @Test
    void concurrentCallsMaintainSingleStartupSingleManualLockAndSingleDelivery() throws Exception {
        int threads = 12;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            UpdateSessionTracker startupTracker = new UpdateSessionTracker();
            assertEquals(1, runConcurrentBooleanCheck(pool, threads, startupTracker::beginStartupCheck));

            UpdateSessionTracker manualTracker = new UpdateSessionTracker();
            assertEquals(1, runConcurrentBooleanCheck(pool, threads, manualTracker::tryBeginManualCheck));
            manualTracker.endManualCheck();
            assertEquals(1, runConcurrentBooleanCheck(pool, threads, manualTracker::tryBeginManualCheck));

            UpdateSessionTracker pendingTracker = new UpdateSessionTracker();
            assertEquals(
                    Optional.empty(),
                    pendingTracker.onStartupCheckCompleted(CheckResult.updateAvailable(UPDATE_0_2_0), false)
            );
            AtomicInteger pendingDelivered = new AtomicInteger();
            runConcurrently(pool, threads, idx -> {
                if (pendingTracker.onSkyBlockEntered().isPresent()) {
                    pendingDelivered.incrementAndGet();
                }
            });
            assertEquals(1, pendingDelivered.get());

            for (int iteration = 0; iteration < 20; iteration++) {
                UpdateSessionTracker racingTracker = new UpdateSessionTracker();
                AtomicInteger racingDelivered = new AtomicInteger();
                runConcurrently(pool, threads, idx -> {
                    Optional<UpdateInfo> result = idx == 0
                            ? racingTracker.onStartupCheckCompleted(CheckResult.updateAvailable(UPDATE_0_2_0), true)
                            : racingTracker.onSkyBlockEntered();
                    if (result.isPresent()) {
                        racingDelivered.incrementAndGet();
                    }
                });
                assertEquals(1, racingDelivered.get());
                assertEquals(Optional.empty(), racingTracker.onSkyBlockEntered());
            }
        } finally {
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    @FunctionalInterface
    private interface IndexedTask {
        void run(int index);
    }

    @FunctionalInterface
    private interface BooleanSupplier {
        boolean get();
    }

    private static int runConcurrentBooleanCheck(
            ExecutorService pool,
            int threads,
            BooleanSupplier action
    ) throws Exception {
        AtomicInteger trueCount = new AtomicInteger();
        runConcurrently(pool, threads, idx -> {
            if (action.get()) {
                trueCount.incrementAndGet();
            }
        });
        return trueCount.get();
    }

    private static void runConcurrently(
            ExecutorService pool,
            int threads,
            IndexedTask task
    ) throws Exception {
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>(threads);
        for (int i = 0; i < threads; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                task.run(idx);
                return null;
            }));
        }
        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();
        for (Future<?> future : futures) {
            future.get(5, TimeUnit.SECONDS);
        }
    }
}
