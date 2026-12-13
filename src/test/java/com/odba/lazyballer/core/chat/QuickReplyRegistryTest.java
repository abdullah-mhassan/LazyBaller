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

package com.odba.lazyballer.core.chat;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class QuickReplyRegistryTest {

    @Test
    void findsTemplatesExactCaseInsensitiveAndTrimmed() {
        Map<String, String> templates = new LinkedHashMap<>();
        templates.put("noskins", "  No skins or dyes, sorry!  ");
        templates.put("  lowball  ", "Offer is 10% below lbin");

        assertEquals(Optional.of("No skins or dyes, sorry!"), QuickReplyRegistry.find(templates, "noskins"));
        assertEquals(Optional.of("No skins or dyes, sorry!"), QuickReplyRegistry.find(templates, "NoSkins"));
        assertEquals(Optional.of("No skins or dyes, sorry!"), QuickReplyRegistry.find(templates, "  NOSKINS  "));
        assertEquals(Optional.of("Offer is 10% below lbin"), QuickReplyRegistry.find(templates, "LOWBALL"));
    }

    @Test
    void returnsEmptyForMissingNullBlankOrInvalidEntries() {
        Map<String, String> templates = new LinkedHashMap<>();
        templates.put("valid", "Accepted!");
        templates.put("blankValue", "   ");
        templates.put("nullValue", null);
        templates.put("   ", "ignored");
        templates.put(null, "ignoredNullKey");

        assertEquals(Optional.empty(), QuickReplyRegistry.find(templates, "missing"));
        assertEquals(Optional.empty(), QuickReplyRegistry.find(templates, null));
        assertEquals(Optional.empty(), QuickReplyRegistry.find(templates, ""));
        assertEquals(Optional.empty(), QuickReplyRegistry.find(templates, "   "));
        assertEquals(Optional.empty(), QuickReplyRegistry.find(templates, "blankValue"));
        assertEquals(Optional.empty(), QuickReplyRegistry.find(templates, "nullValue"));
        assertEquals(Optional.empty(), QuickReplyRegistry.find(null, "valid"));
    }

    @Test
    void keysSkipsBlankOrNullEntriesPreservesOrderAndIsUnmodifiable() {
        Map<String, String> templates = new LinkedHashMap<>();
        templates.put("  first  ", "Reply 1");
        templates.put("", "Empty key");
        templates.put("   ", "Blank key");
        templates.put(null, "Null key");
        templates.put("blankVal", "   ");
        templates.put("nullVal", null);
        templates.put("second", "  Reply 2  ");
        templates.put("third", "Reply 3");

        List<String> keys = QuickReplyRegistry.keys(templates);
        assertEquals(List.of("first", "second", "third"), keys);
        assertThrows(UnsupportedOperationException.class, () -> keys.add("fourth"));

        assertEquals(List.of(), QuickReplyRegistry.keys(null));
    }
}
