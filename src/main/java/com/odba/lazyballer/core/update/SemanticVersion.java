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

import java.math.BigInteger;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public final class SemanticVersion implements Comparable<SemanticVersion> {

    private final int major;
    private final int minor;
    private final int patch;
    private final List<String> preReleaseIdentifiers;
    private final String normalized;

    private SemanticVersion(int major, int minor, int patch, List<String> preReleaseIdentifiers) {
        this.major = major;
        this.minor = minor;
        this.patch = patch;
        this.preReleaseIdentifiers = preReleaseIdentifiers;
        String base = major + "." + minor + "." + patch;
        this.normalized = preReleaseIdentifiers.isEmpty()
                ? base
                : base + "-" + String.join(".", preReleaseIdentifiers);
    }

    public static Optional<SemanticVersion> parse(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return Optional.empty();
        }
        if (trimmed.charAt(0) == 'v' || trimmed.charAt(0) == 'V') {
            trimmed = trimmed.substring(1);
            if (trimmed.isEmpty()) {
                return Optional.empty();
            }
        }

        int plusIndex = trimmed.indexOf('+');
        String withoutBuild;
        if (plusIndex >= 0) {
            String buildPart = trimmed.substring(plusIndex + 1);
            if (!isValidBuildMetadata(buildPart)) {
                return Optional.empty();
            }
            withoutBuild = trimmed.substring(0, plusIndex);
        } else {
            withoutBuild = trimmed;
        }

        int hyphenIndex = withoutBuild.indexOf('-');
        String corePart;
        List<String> preRelease;
        if (hyphenIndex >= 0) {
            corePart = withoutBuild.substring(0, hyphenIndex);
            String prePart = withoutBuild.substring(hyphenIndex + 1);
            Optional<List<String>> parsedPre = parsePreRelease(prePart);
            if (parsedPre.isEmpty()) {
                return Optional.empty();
            }
            preRelease = parsedPre.get();
        } else {
            corePart = withoutBuild;
            preRelease = List.of();
        }

        String[] coreParts = corePart.split("\\.", -1);
        if (coreParts.length != 3) {
            return Optional.empty();
        }
        int major = parseCoreComponent(coreParts[0]);
        int minor = parseCoreComponent(coreParts[1]);
        int patch = parseCoreComponent(coreParts[2]);
        if (major < 0 || minor < 0 || patch < 0) {
            return Optional.empty();
        }

        return Optional.of(new SemanticVersion(major, minor, patch, preRelease));
    }

    public int major() {
        return major;
    }

    public int minor() {
        return minor;
    }

    public int patch() {
        return patch;
    }

    public List<String> preReleaseIdentifiers() {
        return preReleaseIdentifiers;
    }

    public String normalized() {
        return normalized;
    }

    public boolean isPreRelease() {
        return !preReleaseIdentifiers.isEmpty();
    }

    public boolean isAlpha() {
        for (String identifier : preReleaseIdentifiers) {
            if (identifier.toLowerCase(Locale.ROOT).startsWith("alpha")) {
                return true;
            }
        }
        return false;
    }

    @Override
    public int compareTo(SemanticVersion other) {
        Objects.requireNonNull(other, "other");
        int majorCmp = Integer.compare(this.major, other.major);
        if (majorCmp != 0) {
            return majorCmp;
        }
        int minorCmp = Integer.compare(this.minor, other.minor);
        if (minorCmp != 0) {
            return minorCmp;
        }
        int patchCmp = Integer.compare(this.patch, other.patch);
        if (patchCmp != 0) {
            return patchCmp;
        }

        boolean thisPreEmpty = this.preReleaseIdentifiers.isEmpty();
        boolean otherPreEmpty = other.preReleaseIdentifiers.isEmpty();
        if (thisPreEmpty && otherPreEmpty) {
            return 0;
        }
        if (thisPreEmpty) {
            return 1;
        }
        if (otherPreEmpty) {
            return -1;
        }

        int minSize = Math.min(this.preReleaseIdentifiers.size(), other.preReleaseIdentifiers.size());
        for (int i = 0; i < minSize; i++) {
            String left = this.preReleaseIdentifiers.get(i);
            String right = other.preReleaseIdentifiers.get(i);
            boolean leftNumeric = isAllAsciiDigits(left);
            boolean rightNumeric = isAllAsciiDigits(right);
            if (leftNumeric && rightNumeric) {
                int cmp = new BigInteger(left).compareTo(new BigInteger(right));
                if (cmp != 0) {
                    return cmp;
                }
            } else if (leftNumeric) {
                return -1;
            } else if (rightNumeric) {
                return 1;
            } else {
                int cmp = left.compareTo(right);
                if (cmp != 0) {
                    return cmp;
                }
            }
        }
        return Integer.compare(this.preReleaseIdentifiers.size(), other.preReleaseIdentifiers.size());
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof SemanticVersion other)) {
            return false;
        }
        return major == other.major
                && minor == other.minor
                && patch == other.patch
                && preReleaseIdentifiers.equals(other.preReleaseIdentifiers);
    }

    @Override
    public int hashCode() {
        return Objects.hash(major, minor, patch, preReleaseIdentifiers);
    }

    @Override
    public String toString() {
        return normalized;
    }

    private static int parseCoreComponent(String token) {
        if (!isAllAsciiDigits(token)) {
            return -1;
        }
        if (token.length() > 1 && token.charAt(0) == '0') {
            return -1;
        }
        try {
            return Integer.parseInt(token);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static Optional<List<String>> parsePreRelease(String prePart) {
        if (prePart.isEmpty()) {
            return Optional.empty();
        }
        String[] parts = prePart.split("\\.", -1);
        for (String part : parts) {
            if (!isValidIdentifierChars(part)) {
                return Optional.empty();
            }
            if (isAllAsciiDigits(part) && part.length() > 1 && part.charAt(0) == '0') {
                return Optional.empty();
            }
        }
        return Optional.of(List.of(parts));
    }

    private static boolean isValidBuildMetadata(String buildPart) {
        if (buildPart.isEmpty()) {
            return false;
        }
        String[] parts = buildPart.split("\\.", -1);
        for (String part : parts) {
            if (!isValidIdentifierChars(part)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isValidIdentifierChars(String token) {
        if (token.isEmpty()) {
            return false;
        }
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            boolean valid = (c >= '0' && c <= '9')
                    || (c >= 'A' && c <= 'Z')
                    || (c >= 'a' && c <= 'z')
                    || c == '-';
            if (!valid) {
                return false;
            }
        }
        return true;
    }

    private static boolean isAllAsciiDigits(String token) {
        if (token.isEmpty()) {
            return false;
        }
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return true;
    }
}
