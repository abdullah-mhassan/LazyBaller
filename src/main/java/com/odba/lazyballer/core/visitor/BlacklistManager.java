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

import java.util.List;
import java.util.Objects;

public final class BlacklistManager {

    private BlacklistManager() {}

    public static boolean add(List<String> list, String playerName) {
        if (list == null || playerName == null || playerName.isBlank()) {
            return false;
        }
        String trimmed = playerName.trim();
        if (isBlacklisted(list, trimmed)) {
            return false;
        }
        list.add(trimmed);
        return true;
    }

    public static boolean remove(List<String> list, String playerName) {
        if (list == null || playerName == null || playerName.isBlank()) {
            return false;
        }
        String trimmed = playerName.trim();
        return list.removeIf(entry -> entry != null && entry.trim().equalsIgnoreCase(trimmed));
    }

    public static boolean isBlacklisted(List<String> list, String playerName) {
        if (list == null || playerName == null || playerName.isBlank()) {
            return false;
        }
        String trimmed = playerName.trim();
        for (String entry : list) {
            if (entry != null && entry.trim().equalsIgnoreCase(trimmed)) {
                return true;
            }
        }
        return false;
    }

    public static List<String> snapshot(List<String> list) {
        if (list == null) {
            return List.of();
        }
        return list.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(entry -> !entry.isBlank())
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }
}
