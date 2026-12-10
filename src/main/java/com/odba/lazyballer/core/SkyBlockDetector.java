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

import java.util.Locale;

public final class SkyBlockDetector {

    private static final String SKYBLOCK_OBJECTIVE = "SBScoreboard";

    private SkyBlockDetector() {
    }

    public static boolean isInHypixelSkyBlock(String objectiveName, String displayTitle, String serverBrand) {
        if (serverBrand == null || !serverBrand.toLowerCase(Locale.ROOT).contains("hypixel")) {
            return false;
        }
        if (objectiveName != null && SKYBLOCK_OBJECTIVE.equalsIgnoreCase(objectiveName.trim())) {
            return true;
        }
        if (displayTitle == null) {
            return false;
        }
        String cleanTitle = VisitorMessageParser.stripFormatting(displayTitle).trim().toUpperCase(Locale.ROOT);
        return cleanTitle.startsWith("SKYBLOCK");
    }
}
