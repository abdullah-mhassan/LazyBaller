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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class QuickReplyRegistry {

    private QuickReplyRegistry() {}

    public static Optional<String> find(Map<String, String> templates, String key) {
        if (templates == null || key == null || key.isBlank()) {
            return Optional.empty();
        }

        String targetKey = key.trim();
        for (Map.Entry<String, String> entry : templates.entrySet()) {
            String entryKey = entry.getKey();
            String entryValue = entry.getValue();
            if (entryKey == null || entryKey.isBlank() || entryValue == null || entryValue.isBlank()) {
                continue;
            }
            if (entryKey.trim().equalsIgnoreCase(targetKey)) {
                return Optional.of(entryValue.trim());
            }
        }
        return Optional.empty();
    }

    public static List<String> keys(Map<String, String> templates) {
        if (templates == null) {
            return List.of();
        }

        List<String> validKeys = new ArrayList<>();
        for (Map.Entry<String, String> entry : templates.entrySet()) {
            String entryKey = entry.getKey();
            String entryValue = entry.getValue();
            if (entryKey == null || entryKey.isBlank() || entryValue == null || entryValue.isBlank()) {
                continue;
            }
            validKeys.add(entryKey.trim());
        }
        return List.copyOf(validKeys);
    }
}
