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

import java.util.ArrayDeque;
import java.util.Optional;

public final class VisitorPromptTracker {

    public static final int PROMPT_DURATION_TICKS = 200;
    public static final int MAX_QUEUE_SIZE = 16;

    public enum EnqueueResult {
        IGNORED,
        ACTIVATED,
        QUEUED,
        DUPLICATE
    }

    private final ArrayDeque<String> queue = new ArrayDeque<>();
    private boolean pending = false;
    private String visitorName = "";
    private int ticksRemaining = 0;

    public EnqueueResult enqueueVisitor(String visitorName) {
        if (visitorName == null || visitorName.isBlank()) {
            return EnqueueResult.IGNORED;
        }
        String trimmed = visitorName.trim();
        if (!pending) {
            this.pending = true;
            this.visitorName = trimmed;
            this.ticksRemaining = PROMPT_DURATION_TICKS;
            return EnqueueResult.ACTIVATED;
        }
        if (this.visitorName.equalsIgnoreCase(trimmed)) {
            return EnqueueResult.DUPLICATE;
        }
        for (String queued : queue) {
            if (queued.equalsIgnoreCase(trimmed)) {
                return EnqueueResult.DUPLICATE;
            }
        }
        if (queue.size() >= MAX_QUEUE_SIZE) {
            return EnqueueResult.IGNORED;
        }
        queue.addLast(trimmed);
        return EnqueueResult.QUEUED;
    }

    public void onVisitorDetected(String visitorName) {
        enqueueVisitor(visitorName);
    }

    public Optional<String> tick() {
        if (!pending) {
            return Optional.empty();
        }
        ticksRemaining--;
        if (ticksRemaining <= 0) {
            return finishActiveVisitor();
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
        queue.clear();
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

    public int getQueuedCount() {
        return queue.size();
    }

    private Optional<String> consumeAction() {
        if (!pending) {
            return Optional.empty();
        }
        return finishActiveVisitor();
    }

    private Optional<String> finishActiveVisitor() {
        String finished = this.visitorName;
        if (!queue.isEmpty()) {
            this.visitorName = queue.pollFirst();
            this.pending = true;
            this.ticksRemaining = PROMPT_DURATION_TICKS;
        } else {
            this.pending = false;
            this.visitorName = "";
            this.ticksRemaining = 0;
        }
        return Optional.of(finished);
    }
}
