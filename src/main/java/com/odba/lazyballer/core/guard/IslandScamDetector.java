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

import com.odba.lazyballer.core.VisitorMessageParser;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class IslandScamDetector {

    public enum AlertType {
        COOP_SCAM,
        PARTY_WARP
    }

    public record ScamAlert(AlertType type, String offender, String reason) {
        public ScamAlert {
            offender = offender == null ? "" : offender;
            reason = reason == null ? "" : reason;
        }
    }

    private static final String COOP_SCAM_REASON =
            "Co-op invite detected! Do NOT accept if you are lowballing.";
    private static final String PARTY_WARP_REASON =
            "Unexpected Party Warp detected!";

    private static final List<Pattern> COOP_PATTERNS = List.of(
            Pattern.compile(
                    "^(?:\\[[^\\]]+\\]\\s+)*([A-Za-z0-9_]{1,16})\\s+(?:has\\s+)?invited you to join their (?:SkyBlock\\s+)?Co-op!?$",
                    Pattern.CASE_INSENSITIVE
            ),
            Pattern.compile(
                    "^(?:\\[[^\\]]+\\]\\s+)*([A-Za-z0-9_]{1,16})\\s+wants to add you to their (?:SkyBlock\\s+)?Co-op!?$",
                    Pattern.CASE_INSENSITIVE
            ),
            Pattern.compile(
                    "^Click here to join (?:\\[[^\\]]+\\]\\s+)*([A-Za-z0-9_]{1,16})'s (?:SkyBlock\\s+)?Co-op!?$",
                    Pattern.CASE_INSENSITIVE
            )
    );

    private static final List<Pattern> PARTY_WARP_PATTERNS = List.of(
            Pattern.compile(
                    "^Party Leader,\\s+(?:\\[[^\\]]+\\]\\s+)*([A-Za-z0-9_]{1,16}),\\s+summoned you to their server\\.?$",
                    Pattern.CASE_INSENSITIVE
            ),
            Pattern.compile(
                    "^(?:\\[[^\\]]+\\]\\s+)*([A-Za-z0-9_]{1,16})\\s+warped the party to .+$",
                    Pattern.CASE_INSENSITIVE
            ),
            Pattern.compile(
                    "^You were warped to .+ by (?:\\[[^\\]]+\\]\\s+)*([A-Za-z0-9_]{1,16})\\.?$",
                    Pattern.CASE_INSENSITIVE
            )
    );

    private IslandScamDetector() {
    }

    public static Optional<ScamAlert> detect(String rawMessage) {
        if (rawMessage == null) {
            return Optional.empty();
        }

        String cleaned = VisitorMessageParser.stripFormatting(rawMessage);
        if (cleaned.isBlank()) {
            return Optional.empty();
        }

        for (String rawLine : cleaned.split("\\R")) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.contains(":")) {
                continue;
            }

            for (Pattern pattern : COOP_PATTERNS) {
                Matcher matcher = pattern.matcher(line);
                if (matcher.matches()) {
                    return Optional.of(new ScamAlert(AlertType.COOP_SCAM, matcher.group(1), COOP_SCAM_REASON));
                }
            }

            for (Pattern pattern : PARTY_WARP_PATTERNS) {
                Matcher matcher = pattern.matcher(line);
                if (matcher.matches()) {
                    return Optional.of(new ScamAlert(AlertType.PARTY_WARP, matcher.group(1), PARTY_WARP_REASON));
                }
            }
        }

        return Optional.empty();
    }
}
