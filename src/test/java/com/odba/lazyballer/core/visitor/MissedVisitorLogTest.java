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

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MissedVisitorLogTest {

    @Test
    void recordsEntriesNewestFirstAndReturnsUnmodifiableSnapshot() {
        MissedVisitorLog log = new MissedVisitorLog();
        assertEquals(0, log.size());
        assertTrue(log.entriesNewestFirst().isEmpty());

        log.record("  Notch  ", 1000L);
        log.record("Steve", 2000L);
        log.record("Alex");

        assertEquals(3, log.size());
        List<MissedVisitorLog.Entry> entries = log.entriesNewestFirst();
        assertEquals(3, entries.size());
        assertEquals("Alex", entries.get(0).playerName());
        assertTrue(entries.get(0).timestampMillis() > 0L);
        assertEquals(new MissedVisitorLog.Entry("Steve", 2000L), entries.get(1));
        assertEquals(new MissedVisitorLog.Entry("Notch", 1000L), entries.get(2));

        assertThrows(UnsupportedOperationException.class, () -> entries.add(new MissedVisitorLog.Entry("Extra", 3000L)));
    }

    @Test
    void evictsOldestWhenExceedingMaxEntries() {
        MissedVisitorLog log = new MissedVisitorLog();
        assertEquals(50, MissedVisitorLog.MAX_ENTRIES);

        for (int i = 1; i <= 55; i++) {
            log.record("Visitor" + i, i * 100L);
        }

        assertEquals(50, log.size());
        List<MissedVisitorLog.Entry> entries = log.entriesNewestFirst();
        assertEquals(50, entries.size());
        assertEquals(new MissedVisitorLog.Entry("Visitor55", 5500L), entries.get(0));
        assertEquals(new MissedVisitorLog.Entry("Visitor6", 600L), entries.get(49));
    }

    @Test
    void ignoresNullAndBlankNames() {
        MissedVisitorLog log = new MissedVisitorLog();
        log.record(null);
        log.record("");
        log.record("   ");
        log.record(null, 100L);
        log.record("   ", 200L);

        assertEquals(0, log.size());
        assertTrue(log.entriesNewestFirst().isEmpty());
    }

    @Test
    void clearRemovesAllEntries() {
        MissedVisitorLog log = new MissedVisitorLog();
        log.record("Notch", 1000L);
        log.record("Steve", 2000L);
        assertEquals(2, log.size());

        log.clear();
        assertEquals(0, log.size());
        assertTrue(log.entriesNewestFirst().isEmpty());
    }
}
