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

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkyBlockDetectorTest {

    @ParameterizedTest
    @CsvSource({
            "'SBScoreboard', '', 'Hypixel BungeeCord (2026.1)'",
            "'  sbscoreboard  ', '   ', 'hypixel'",
            "'SBScoreboard', '§e§lSKYBLOCK', 'Hypixel BungeeCord (2026.1)'",
            "'CustomObj', '§e§lSKYBLOCK', 'Hypixel BungeeCord (2026.1)'",
            "'CustomObj', '  SKYBLOCK CO-OP  ', 'Hypixel'",
            "'CustomObj', '§6§lSKYBLOCK GUEST', 'mc.hypixel.net'",
            "'CustomObj', '§bSKYBLOCK IRONMAN', 'Hypixel BungeeCord (2026.1)'"
    })
    void detectsHypixelSkyBlock(String objectiveName, String displayTitle, String serverBrand) {
        assertTrue(SkyBlockDetector.isInHypixelSkyBlock(objectiveName, displayTitle, serverBrand));
    }

    @ParameterizedTest
    @CsvSource({
            "'PresScoreboard', '§e§lBED WARS', 'Hypixel BungeeCord (2026.1)'",
            "'SwScoreboard', 'SKYWARS', 'Hypixel BungeeCord (2026.1)'",
            "'MainLobby', 'HYPIXEL', 'Hypixel BungeeCord (2026.1)'",
            "'ProtoScoreboard', 'PROTOTYPE', 'Hypixel BungeeCord (2026.1)'",
            "'', '', 'Hypixel BungeeCord (2026.1)'"
    })
    void rejectsOtherHypixelModesAndEmptyScoreboards(String objectiveName, String displayTitle, String serverBrand) {
        assertFalse(SkyBlockDetector.isInHypixelSkyBlock(objectiveName, displayTitle, serverBrand));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "vanilla", "fabric", "Paper"})
    void rejectsNonHypixelServerBrandsEvenWithSkyBlockScoreboard(String serverBrand) {
        assertFalse(SkyBlockDetector.isInHypixelSkyBlock("SBScoreboard", "§e§lSKYBLOCK", serverBrand));
    }
}
