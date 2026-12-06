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

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class VisitorPromptTrackerTest {

    @Test
    void startsIdleAndReturnsEmptyOnActions() {
        VisitorPromptTracker tracker = new VisitorPromptTracker();
        assertFalse(tracker.isPending());
        assertEquals("", tracker.getVisitorName());
        assertEquals(0, tracker.getTicksRemaining());
        assertEquals(Optional.empty(), tracker.tick());
        assertEquals(Optional.empty(), tracker.consumeAccept());
        assertEquals(Optional.empty(), tracker.consumeDecline());
    }

    @Test
    void acceptReturnsVisitorAndClearsState() {
        VisitorPromptTracker tracker = new VisitorPromptTracker();
        tracker.onVisitorDetected("Notch");
        assertTrue(tracker.isPending());
        assertEquals("Notch", tracker.getVisitorName());
        assertEquals(200, VisitorPromptTracker.PROMPT_DURATION_TICKS);
        assertEquals(200, tracker.getTicksRemaining());
        assertEquals(Optional.of("Notch"), tracker.consumeAccept());
        assertFalse(tracker.isPending());
        assertEquals("", tracker.getVisitorName());
        assertEquals(0, tracker.getTicksRemaining());
        assertEquals(Optional.empty(), tracker.consumeAccept());
        assertEquals(Optional.empty(), tracker.consumeDecline());
        assertEquals(Optional.empty(), tracker.tick());
    }

    @Test
    void declineReturnsVisitorAndClearsState() {
        VisitorPromptTracker tracker = new VisitorPromptTracker();
        tracker.onVisitorDetected("Steve");
        assertEquals(Optional.of("Steve"), tracker.consumeDecline());
        assertFalse(tracker.isPending());
        assertEquals("", tracker.getVisitorName());
        assertEquals(0, tracker.getTicksRemaining());
        assertEquals(Optional.empty(), tracker.consumeDecline());
        assertEquals(Optional.empty(), tracker.consumeAccept());
        assertEquals(Optional.empty(), tracker.tick());
    }

    @Test
    void expiresOnExact200thTickAndClearsState() {
        VisitorPromptTracker tracker = new VisitorPromptTracker();
        tracker.onVisitorDetected("Alex");
        for (int i = 1; i < 200; i++) {
            assertEquals(Optional.empty(), tracker.tick(), "Should not expire on tick " + i);
            assertTrue(tracker.isPending());
        }
        assertEquals(Optional.of("Alex"), tracker.tick());
        assertFalse(tracker.isPending());
        assertEquals("", tracker.getVisitorName());
        assertEquals(0, tracker.getTicksRemaining());
        assertEquals(Optional.empty(), tracker.consumeAccept());
        assertEquals(Optional.empty(), tracker.consumeDecline());
        assertEquals(Optional.empty(), tracker.tick());
    }

    @Test
    void secondVisitorOverwritesPendingAndResetsCountdown() {
        VisitorPromptTracker tracker = new VisitorPromptTracker();
        tracker.onVisitorDetected("FirstVisitor");
        for (int i = 0; i < 195; i++) {
            assertEquals(Optional.empty(), tracker.tick());
        }
        assertEquals(5, tracker.getTicksRemaining());

        tracker.onVisitorDetected("SecondVisitor");
        assertTrue(tracker.isPending());
        assertEquals("SecondVisitor", tracker.getVisitorName());
        assertEquals(200, tracker.getTicksRemaining());

        for (int i = 0; i < 10; i++) {
            assertEquals(Optional.empty(), tracker.tick());
        }
        assertEquals(190, tracker.getTicksRemaining());
        assertEquals(Optional.of("SecondVisitor"), tracker.consumeAccept());
    }

    @Test
    void clearResetsPendingPromptAndMakesSubsequentActionsNoOp() {
        VisitorPromptTracker tracker = new VisitorPromptTracker();
        tracker.onVisitorDetected("Notch");
        tracker.clear();
        assertFalse(tracker.isPending());
        assertEquals("", tracker.getVisitorName());
        assertEquals(0, tracker.getTicksRemaining());
        assertEquals(Optional.empty(), tracker.tick());
        assertEquals(Optional.empty(), tracker.consumeAccept());
        assertEquals(Optional.empty(), tracker.consumeDecline());
    }

    @Test
    void ignoresNullAndBlankVisitorNames() {
        VisitorPromptTracker tracker = new VisitorPromptTracker();
        tracker.onVisitorDetected(null);
        assertFalse(tracker.isPending());
        assertEquals("", tracker.getVisitorName());
        assertEquals(0, tracker.getTicksRemaining());

        tracker.onVisitorDetected("");
        assertFalse(tracker.isPending());

        tracker.onVisitorDetected("   ");
        assertFalse(tracker.isPending());
    }

    @Test
    void ignoresNullAndBlankWithoutClearingPendingPrompt() {
        VisitorPromptTracker tracker = new VisitorPromptTracker();
        tracker.onVisitorDetected("Notch");
        assertEquals(Optional.empty(), tracker.tick());
        assertEquals(199, tracker.getTicksRemaining());

        tracker.onVisitorDetected(null);
        tracker.onVisitorDetected("   ");

        assertTrue(tracker.isPending());
        assertEquals("Notch", tracker.getVisitorName());
        assertEquals(199, tracker.getTicksRemaining());
    }
}
