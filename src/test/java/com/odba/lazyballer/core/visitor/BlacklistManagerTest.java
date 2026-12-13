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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BlacklistManagerTest {

    @Test
    void addTrimsAndRejectsDuplicatesCaseInsensitively() {
        List<String> list = new ArrayList<>();

        assertTrue(BlacklistManager.add(list, "  Notch  "));
        assertEquals(List.of("Notch"), list);

        assertFalse(BlacklistManager.add(list, "notch"));
        assertFalse(BlacklistManager.add(list, " NOTCH "));
        assertEquals(1, list.size());

        assertTrue(BlacklistManager.add(list, "Steve"));
        assertEquals(List.of("Notch", "Steve"), list);
    }

    @Test
    void removeDeletesCaseInsensitively() {
        List<String> list = new ArrayList<>(List.of("Notch", "Steve"));

        assertTrue(BlacklistManager.remove(list, "  notch "));
        assertEquals(List.of("Steve"), list);

        assertFalse(BlacklistManager.remove(list, "Notch"));
        assertFalse(BlacklistManager.remove(list, "Alex"));
    }

    @Test
    void isBlacklistedChecksCaseInsensitivelyAndTrimsInput() {
        List<String> list = List.of("Notch", "  Steve  ");

        assertTrue(BlacklistManager.isBlacklisted(list, "notch"));
        assertTrue(BlacklistManager.isBlacklisted(list, "  STEVE "));
        assertFalse(BlacklistManager.isBlacklisted(list, "Alex"));
    }

    @Test
    void handlesNullListsAndNullOrBlankNamesSafely() {
        List<String> list = new ArrayList<>(Arrays.asList(null, "  ", "Notch"));

        assertFalse(BlacklistManager.add(null, "Notch"));
        assertFalse(BlacklistManager.add(list, null));
        assertFalse(BlacklistManager.add(list, ""));
        assertFalse(BlacklistManager.add(list, "   "));

        assertFalse(BlacklistManager.remove(null, "Notch"));
        assertFalse(BlacklistManager.remove(list, null));
        assertFalse(BlacklistManager.remove(list, "   "));

        assertFalse(BlacklistManager.isBlacklisted(null, "Notch"));
        assertFalse(BlacklistManager.isBlacklisted(list, null));
        assertFalse(BlacklistManager.isBlacklisted(list, "   "));
        assertTrue(BlacklistManager.isBlacklisted(list, "NOTCH"));

        assertTrue(BlacklistManager.snapshot(null).isEmpty());
    }

    @Test
    void snapshotReturnsUnmodifiableSortedNonBlankTrimmedList() {
        List<String> list = new ArrayList<>(Arrays.asList("  steve ", null, "   ", "Alex", "notch"));

        List<String> snapshot = BlacklistManager.snapshot(list);
        assertEquals(List.of("Alex", "notch", "steve"), snapshot);
        assertThrows(UnsupportedOperationException.class, () -> snapshot.add("Extra"));
    }
}
