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

public record UpdateInfo(
        String versionNumber,
        String versionType,
        String versionId,
        String downloadUrl
) {

    public static final String DEFAULT_VERSIONS_URL = "https://modrinth.com/mod/lazyballer/versions";

    private static final String DEFAULT_PROJECT_SLUG = "lazyballer";
    private static final String MODRINTH_MOD_BASE_URL = "https://modrinth.com/mod/";

    public static String buildDownloadUrl(String projectSlug, String versionId) {
        String safeSlug = isSafeIdentifier(projectSlug) ? projectSlug : DEFAULT_PROJECT_SLUG;
        if (isSafeIdentifier(versionId)) {
            return MODRINTH_MOD_BASE_URL + safeSlug + "/version/" + versionId;
        }
        return MODRINTH_MOD_BASE_URL + safeSlug + "/versions";
    }

    public boolean isPreRelease() {
        return !"release".equalsIgnoreCase(versionType)
                || SemanticVersion.parse(versionNumber)
                        .map(SemanticVersion::isPreRelease)
                        .orElse(false);
    }

    private static boolean isSafeIdentifier(String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            boolean allowed = (c >= 'A' && c <= 'Z')
                    || (c >= 'a' && c <= 'z')
                    || (c >= '0' && c <= '9')
                    || c == '_'
                    || c == '-';
            if (!allowed) {
                return false;
            }
        }
        return true;
    }
}
