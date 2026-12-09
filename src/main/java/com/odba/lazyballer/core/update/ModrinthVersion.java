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

package com.odba.lazyballer.core.update;

import java.util.List;
import java.util.Objects;

public record ModrinthVersion(
        String id,
        String versionNumber,
        String versionType,
        String status,
        List<String> loaders,
        List<String> gameVersions
) {

    public ModrinthVersion {
        loaders = copyNonNullStrings(loaders);
        gameVersions = copyNonNullStrings(gameVersions);
    }

    public boolean isListed() {
        return "listed".equalsIgnoreCase(status);
    }

    private static List<String> copyNonNullStrings(List<String> source) {
        if (source == null || source.isEmpty()) {
            return List.of();
        }
        return source.stream()
                .filter(Objects::nonNull)
                .toList();
    }
}
