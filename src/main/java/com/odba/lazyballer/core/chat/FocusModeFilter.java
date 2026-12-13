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

import com.odba.lazyballer.core.VisitorMessageParser;

import java.util.regex.Pattern;

public final class FocusModeFilter {

    private static final Pattern PUBLIC_HUB_CHAT_PATTERN = Pattern.compile(
            "^(?:\\[[^\\]]+\\]\\s+)*[A-Za-z0-9_]{3,16}:\\s+.*$"
    );

    private FocusModeFilter() {}

    public static boolean shouldAllowMessage(String rawMessage) {
        if (rawMessage == null || rawMessage.isBlank()) {
            return true;
        }

        String cleaned = VisitorMessageParser.stripFormatting(rawMessage).trim();
        if (cleaned.isEmpty()) {
            return true;
        }

        if (cleaned.startsWith("[LazyBaller]")) {
            return true;
        }

        if (VisitorMessageParser.parseVisitor(rawMessage).isPresent()) {
            return true;
        }

        if ((cleaned.startsWith("From ") || cleaned.startsWith("To ")) && cleaned.contains(": ")) {
            return true;
        }

        if (cleaned.startsWith("Party >")
                || cleaned.startsWith("Guild >")
                || cleaned.startsWith("Co-op >")
                || cleaned.startsWith("Officer >")) {
            return true;
        }

        return !PUBLIC_HUB_CHAT_PATTERN.matcher(cleaned).matches();
    }
}
