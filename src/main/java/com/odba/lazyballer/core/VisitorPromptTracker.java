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

package com.odba.lazyballer.core;

import java.util.Optional;

public final class VisitorPromptTracker {

    public static final int PROMPT_DURATION_TICKS = 200;

    private boolean pending = false;
    private String visitorName = "";
    private int ticksRemaining = 0;

    public void onVisitorDetected(String visitorName) {
        if (visitorName == null || visitorName.isBlank()) {
            return;
        }
        this.pending = true;
        this.visitorName = visitorName;
        this.ticksRemaining = PROMPT_DURATION_TICKS;
    }

    public Optional<String> tick() {
        if (!pending) {
            return Optional.empty();
        }
        ticksRemaining--;
        if (ticksRemaining <= 0) {
            String expiredVisitor = visitorName;
            clear();
            return Optional.of(expiredVisitor);
        }
        return Optional.empty();
    }

    public Optional<String> consumeAccept() {
        return consumeAction();
    }

    public Optional<String> consumeDecline() {
        return consumeAction();
    }

    public void clear() {
        pending = false;
        visitorName = "";
        ticksRemaining = 0;
    }

    public boolean isPending() {
        return pending;
    }

    public String getVisitorName() {
        return visitorName;
    }

    public int getTicksRemaining() {
        return ticksRemaining;
    }

    private Optional<String> consumeAction() {
        if (!pending) {
            return Optional.empty();
        }
        String activeVisitor = visitorName;
        clear();
        return Optional.of(activeVisitor);
    }
}
