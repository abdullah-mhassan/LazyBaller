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

import java.util.Optional;

public final class UpdateSessionTracker {

    private boolean startupCheckStarted;
    private boolean startupNoticeDelivered;
    private UpdateInfo pendingStartupUpdate;
    private boolean manualCheckInFlight;

    public synchronized boolean beginStartupCheck() {
        if (startupCheckStarted) {
            return false;
        }
        startupCheckStarted = true;
        return true;
    }

    public synchronized Optional<UpdateInfo> onStartupCheckCompleted(
            CheckResult result,
            boolean playerCurrentlyInGame
    ) {
        if (result == null
                || result.status() != CheckStatus.UPDATE_AVAILABLE
                || result.updateInfo().isEmpty()) {
            return Optional.empty();
        }
        if (startupNoticeDelivered) {
            return Optional.empty();
        }
        UpdateInfo update = result.updateInfo().get();
        if (playerCurrentlyInGame) {
            startupNoticeDelivered = true;
            pendingStartupUpdate = null;
            return Optional.of(update);
        }
        pendingStartupUpdate = update;
        return Optional.empty();
    }

    public synchronized Optional<UpdateInfo> onPlayerJoined() {
        if (pendingStartupUpdate == null || startupNoticeDelivered) {
            return Optional.empty();
        }
        UpdateInfo pending = pendingStartupUpdate;
        pendingStartupUpdate = null;
        startupNoticeDelivered = true;
        return Optional.of(pending);
    }

    public synchronized void onPlayerDisconnected() {
        // Keep startupNoticeDelivered and any undelivered pendingStartupUpdate intact across reconnects/server swaps.
    }

    public synchronized boolean tryBeginManualCheck() {
        if (manualCheckInFlight) {
            return false;
        }
        manualCheckInFlight = true;
        return true;
    }

    public synchronized void endManualCheck() {
        manualCheckInFlight = false;
    }
}
