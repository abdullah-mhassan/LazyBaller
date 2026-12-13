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

package com.odba.lazyballer.core.guard;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IslandScamDetectorTest {

    private static final String EXPECTED_COOP_REASON =
            "Co-op invite detected! Do NOT accept if you are lowballing.";
    private static final String EXPECTED_WARP_REASON =
            "Unexpected Party Warp detected!";

    @ParameterizedTest
    @CsvSource({
            "'Scammer123 invited you to join their Co-op!', Scammer123",
            "'[MVP+] Bob has invited you to join their SkyBlock Co-op!', Bob",
            "'§b[MVP§c+§b] §bAlice §ehas invited you to join their Co-op', Alice",
            "'[VIP] Tim_99 wants to add you to their Co-op!', Tim_99",
            "'§6NonPlayer §ewants to add you to their SkyBlock Co-op!', NonPlayer",
            "'Click here to join [MVP++] ShadyGuy''s SkyBlock Co-op!', ShadyGuy",
            "'§eClick here to join §aTrader_1''s Co-op', Trader_1"
    })
    void detectsAllCoopInviteFormats(String rawMessage, String expectedOffender) {
        Optional<IslandScamDetector.ScamAlert> result = IslandScamDetector.detect(rawMessage);

        assertTrue(result.isPresent());
        assertEquals(IslandScamDetector.AlertType.COOP_SCAM, result.get().type());
        assertEquals(expectedOffender, result.get().offender());
        assertEquals(EXPECTED_COOP_REASON, result.get().reason());
    }

    @ParameterizedTest
    @CsvSource({
            "'Party Leader, [MVP+] Bob, summoned you to their server.', Bob",
            "'§eParty Leader, §7Steve, §esummoned you to their server', Steve",
            "'[VIP+] WarpScammer warped the party to Hub', WarpScammer",
            "'§bAlice §ewarped the party to Crimson Isle!', Alice",
            "'You were warped to Hub by [MVP++] Leader_1.', Leader_1",
            "'§eYou were warped to Dungeon Hub by §bNonRank', NonRank"
    })
    void detectsAllPartyWarpFormats(String rawMessage, String expectedOffender) {
        Optional<IslandScamDetector.ScamAlert> result = IslandScamDetector.detect(rawMessage);

        assertTrue(result.isPresent());
        assertEquals(IslandScamDetector.AlertType.PARTY_WARP, result.get().type());
        assertEquals(expectedOffender, result.get().offender());
        assertEquals(EXPECTED_WARP_REASON, result.get().reason());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "   ",
            "Scammer: invited you to join their Co-op!",
            "[MVP+] Bob: warped the party to Hub",
            "§a[MVP+] Bob§f: has invited you to join their SkyBlock Co-op!",
            "Party > [VIP] Bob: Click here to join Scammer's Co-op!",
            "From [MVP+] Bob: Party Leader, Bob, summoned you to their server.",
            "Guild > Bob: You were warped to Hub by Bob.",
            "[SkyBlock] Steve is visiting Your Island!",
            "Trade completed with Bob!",
            "Click here to join someone's party!"
    })
    void rejectsSpoofedBlankAndUnrelatedMessages(String rawMessage) {
        assertEquals(Optional.empty(), IslandScamDetector.detect(rawMessage));
    }

    @Test
    void scamAlertNormalizesNullStringsToEmpty() {
        IslandScamDetector.ScamAlert alert = new IslandScamDetector.ScamAlert(
                IslandScamDetector.AlertType.COOP_SCAM,
                null,
                null
        );

        assertEquals("", alert.offender());
        assertEquals("", alert.reason());
    }

    @Test
    void detectsDoublePrefixAndMultiLineScamMessages() {
        Optional<IslandScamDetector.ScamAlert> doublePrefix = IslandScamDetector.detect(
                "[SkyBlock] [MVP+] Scammer invited you to join their Co-op!"
        );
        assertTrue(doublePrefix.isPresent());
        assertEquals(IslandScamDetector.AlertType.COOP_SCAM, doublePrefix.get().type());
        assertEquals("Scammer", doublePrefix.get().offender());

        Optional<IslandScamDetector.ScamAlert> multiLine = IslandScamDetector.detect(
                "§9----------------------------------------------------\n"
                        + "§e[SkyBlock] §b[MVP+] §aShadyUser §ehas invited you to join their SkyBlock Co-op!\n"
                        + "§6Click here to accept!\n"
                        + "§9----------------------------------------------------"
        );
        assertTrue(multiLine.isPresent());
        assertEquals(IslandScamDetector.AlertType.COOP_SCAM, multiLine.get().type());
        assertEquals("ShadyUser", multiLine.get().offender());

        Optional<IslandScamDetector.ScamAlert> spoofedMultiLine = IslandScamDetector.detect(
                "From [MVP+] Scammer: hey\n"
                        + "Scammer: Click here to join Scammer's Co-op!"
        );
        assertEquals(Optional.empty(), spoofedMultiLine);
    }
}
