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

package com.odba.lazyballer.core.visitor;

import java.util.ArrayDeque;
import java.util.List;

public final class MissedVisitorLog {

    public static final int MAX_ENTRIES = 50;

    public record Entry(String playerName, long timestampMillis) {}

    private final ArrayDeque<Entry> entries = new ArrayDeque<>();

    public void record(String playerName) {
        record(playerName, System.currentTimeMillis());
    }

    public void record(String playerName, long timestampMillis) {
        if (playerName == null || playerName.isBlank()) {
            return;
        }
        entries.addFirst(new Entry(playerName.trim(), timestampMillis));
        while (entries.size() > MAX_ENTRIES) {
            entries.removeLast();
        }
    }

    public List<Entry> entriesNewestFirst() {
        return List.copyOf(entries);
    }

    public int size() {
        return entries.size();
    }

    public void clear() {
        entries.clear();
    }
}
