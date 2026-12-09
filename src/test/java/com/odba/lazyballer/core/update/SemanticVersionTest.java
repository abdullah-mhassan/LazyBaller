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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SemanticVersionTest {

    @ParameterizedTest
    @CsvSource({
            "'0.1.0', 0, 1, 0, '0.1.0'",
            "'v0.1.1', 0, 1, 1, '0.1.1'",
            "'V10.20.30', 10, 20, 30, '10.20.30'",
            "' 1.2.3+build.5 ', 1, 2, 3, '1.2.3'",
            "'0.0.0', 0, 0, 0, '0.0.0'",
            "'1.0.0+20130313144700', 1, 0, 0, '1.0.0'",
            "'1.0.0+exp.sha.5114f85-dirty', 1, 0, 0, '1.0.0'",
            "'1.0.0+001', 1, 0, 0, '1.0.0'"
    })
    void parsesValidStableVersions(String raw, int major, int minor, int patch, String expectedNormalized) {
        SemanticVersion version = SemanticVersion.parse(raw).orElseThrow();
        assertEquals(major, version.major());
        assertEquals(minor, version.minor());
        assertEquals(patch, version.patch());
        assertEquals(List.of(), version.preReleaseIdentifiers());
        assertFalse(version.isPreRelease());
        assertFalse(version.isAlpha());
        assertEquals(expectedNormalized, version.normalized());
        assertEquals(expectedNormalized, version.toString());
    }

    @Test
    void parsesPreReleaseVersionsAndMetadataFlags() {
        SemanticVersion beta = SemanticVersion.parse("0.2.0-beta.1").orElseThrow();
        assertEquals(0, beta.major());
        assertEquals(2, beta.minor());
        assertEquals(0, beta.patch());
        assertEquals(List.of("beta", "1"), beta.preReleaseIdentifiers());
        assertTrue(beta.isPreRelease());
        assertFalse(beta.isAlpha());
        assertEquals("0.2.0-beta.1", beta.normalized());
        assertEquals("0.2.0-beta.1", beta.toString());
        assertThrows(UnsupportedOperationException.class, () -> beta.preReleaseIdentifiers().add("extra"));

        SemanticVersion alpha = SemanticVersion.parse("0.2.0-alpha.1").orElseThrow();
        assertEquals(List.of("alpha", "1"), alpha.preReleaseIdentifiers());
        assertTrue(alpha.isPreRelease());
        assertTrue(alpha.isAlpha());
        assertEquals("0.2.0-alpha.1", alpha.normalized());

        SemanticVersion upperAlpha = SemanticVersion.parse("0.2.0-ALPHA.2").orElseThrow();
        assertTrue(upperAlpha.isPreRelease());
        assertTrue(upperAlpha.isAlpha());

        SemanticVersion alphaCompact = SemanticVersion.parse("0.2.0-alpha1").orElseThrow();
        assertTrue(alphaCompact.isAlpha());

        SemanticVersion nestedAlpha = SemanticVersion.parse("0.2.0-beta.alpha-1").orElseThrow();
        assertTrue(nestedAlpha.isAlpha());

        SemanticVersion prealpha = SemanticVersion.parse("0.2.0-prealpha").orElseThrow();
        assertTrue(prealpha.isPreRelease());
        assertFalse(prealpha.isAlpha());

        SemanticVersion rc = SemanticVersion.parse("v0.2.0-rc.1+build.42").orElseThrow();
        assertEquals(List.of("rc", "1"), rc.preReleaseIdentifiers());
        assertTrue(rc.isPreRelease());
        assertFalse(rc.isAlpha());
        assertEquals("0.2.0-rc.1", rc.normalized());

        SemanticVersion buildAlpha = SemanticVersion.parse("0.2.0+alpha").orElseThrow();
        assertFalse(buildAlpha.isPreRelease());
        assertFalse(buildAlpha.isAlpha());
        assertEquals("0.2.0", buildAlpha.normalized());

        SemanticVersion numericZeroPre = SemanticVersion.parse("0.2.0-0").orElseThrow();
        assertEquals(List.of("0"), numericZeroPre.preReleaseIdentifiers());
        assertEquals("0.2.0-0", numericZeroPre.normalized());

        SemanticVersion alphanumericLeadingZero = SemanticVersion.parse("0.2.0-01a").orElseThrow();
        assertEquals(List.of("01a"), alphanumericLeadingZero.preReleaseIdentifiers());
        assertEquals("0.2.0-01a", alphanumericLeadingZero.normalized());

        SemanticVersion hyphenZeroPre = SemanticVersion.parse("0.2.0-0-1").orElseThrow();
        assertEquals(List.of("0-1"), hyphenZeroPre.preReleaseIdentifiers());
        assertEquals("0.2.0-0-1", hyphenZeroPre.normalized());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "   ",
            "\t\n",
            "${version}",
            "1",
            "1.2",
            "1.2.3.4",
            "1.2.",
            ".1.2",
            "1.2.x",
            "a.b.c",
            "1.2.3-",
            "1.2.3-beta..1",
            "1.2.3-.beta",
            "1.2.3-beta.",
            "1.2.3-beta_1",
            "1.2.3-beta 1",
            "-1.0.0",
            "+1.0.0",
            "1.-2.0",
            "1.0.+2",
            "01.0.0",
            "1.02.0",
            "1.0.03",
            "1.0.0-01",
            "1.0.0-beta.01",
            "1.0.0+",
            "1.0.0+build..1",
            "1.0.0+.build",
            "1.0.0+build.",
            "1.0.0+build_1",
            "1.0.0+a+b",
            "vv1.0.0",
            "v 1.0.0",
            "v",
            "V",
            "99999999999999999999.0.0",
            "1.0.\u0661"
    })
    void rejectsMalformedVersions(String raw) {
        assertEquals(Optional.empty(), SemanticVersion.parse(raw));
    }

    @Test
    void enforcesFullOrderingChain() {
        List<SemanticVersion> ordered = List.of(
                SemanticVersion.parse("0.1.0").orElseThrow(),
                SemanticVersion.parse("0.1.1").orElseThrow(),
                SemanticVersion.parse("0.2.0-alpha.1").orElseThrow(),
                SemanticVersion.parse("0.2.0-beta.1").orElseThrow(),
                SemanticVersion.parse("0.2.0-beta.2").orElseThrow(),
                SemanticVersion.parse("0.2.0-beta.10").orElseThrow(),
                SemanticVersion.parse("0.2.0-rc.1").orElseThrow(),
                SemanticVersion.parse("0.2.0").orElseThrow()
        );

        for (int i = 0; i < ordered.size(); i++) {
            for (int j = 0; j < ordered.size(); j++) {
                SemanticVersion left = ordered.get(i);
                SemanticVersion right = ordered.get(j);
                int expectedSign = Integer.compare(i, j);
                int actualSign = Integer.signum(left.compareTo(right));
                assertEquals(
                        expectedSign,
                        actualSign,
                        () -> left + " vs " + right
                );
            }
        }
    }

    @Test
    void enforcesSemVer2PrecedenceRulesAndReviewFocus() {
        SemanticVersion beta2 = SemanticVersion.parse("0.2.0-beta.2").orElseThrow();
        SemanticVersion beta10 = SemanticVersion.parse("0.2.0-beta.10").orElseThrow();
        assertTrue(beta10.compareTo(beta2) > 0);
        assertTrue(beta2.compareTo(beta10) < 0);

        SemanticVersion preNumeric = SemanticVersion.parse("0.2.0-1").orElseThrow();
        SemanticVersion preAlpha = SemanticVersion.parse("0.2.0-alpha").orElseThrow();
        assertTrue(preNumeric.compareTo(preAlpha) < 0);
        assertTrue(preAlpha.compareTo(preNumeric) > 0);

        SemanticVersion preBeta = SemanticVersion.parse("0.2.0-beta").orElseThrow();
        SemanticVersion preBeta1 = SemanticVersion.parse("0.2.0-beta.1").orElseThrow();
        assertTrue(preBeta.compareTo(preBeta1) < 0);
        assertTrue(preBeta1.compareTo(preBeta) > 0);

        SemanticVersion buildA = SemanticVersion.parse("0.1.1+a").orElseThrow();
        SemanticVersion buildB = SemanticVersion.parse("0.1.1+b").orElseThrow();
        assertEquals(0, buildA.compareTo(buildB));
        assertEquals(buildA, buildB);
        assertEquals(buildA.hashCode(), buildB.hashCode());
    }

    @Test
    void comparesCoreComponentsAndBigIntegerAndAsciiLexicographically() {
        assertTrue(SemanticVersion.parse("1.0.0").orElseThrow()
                .compareTo(SemanticVersion.parse("2.0.0").orElseThrow()) < 0);
        assertTrue(SemanticVersion.parse("1.1.0").orElseThrow()
                .compareTo(SemanticVersion.parse("1.2.0").orElseThrow()) < 0);
        assertTrue(SemanticVersion.parse("1.1.1").orElseThrow()
                .compareTo(SemanticVersion.parse("1.1.2").orElseThrow()) < 0);

        SemanticVersion huge1 = SemanticVersion.parse("1.0.0-999999999999999999999999999999").orElseThrow();
        SemanticVersion huge2 = SemanticVersion.parse("1.0.0-1000000000000000000000000000000").orElseThrow();
        SemanticVersion alpha = SemanticVersion.parse("1.0.0-a").orElseThrow();
        assertTrue(huge1.compareTo(huge2) < 0);
        assertTrue(huge2.compareTo(alpha) < 0);

        SemanticVersion upperA = SemanticVersion.parse("1.0.0-A").orElseThrow();
        SemanticVersion lowerA = SemanticVersion.parse("1.0.0-a").orElseThrow();
        assertTrue(upperA.compareTo(lowerA) < 0);

        SemanticVersion hyphen = SemanticVersion.parse("1.0.0--").orElseThrow();
        SemanticVersion zeroA = SemanticVersion.parse("1.0.0-0a").orElseThrow();
        assertTrue(hyphen.compareTo(zeroA) < 0);

        SemanticVersion v = SemanticVersion.parse("1.0.0").orElseThrow();
        assertThrows(NullPointerException.class, () -> v.compareTo(null));
    }

    @Test
    void equalsAndHashCodeIgnoreBuildAndLeadingV() {
        SemanticVersion plain = SemanticVersion.parse("0.1.1").orElseThrow();
        SemanticVersion prefixedWithBuild = SemanticVersion.parse("v0.1.1+build.99").orElseThrow();
        SemanticVersion preA = SemanticVersion.parse("1.0.0-alpha+1").orElseThrow();
        SemanticVersion preB = SemanticVersion.parse("1.0.0-alpha+2").orElseThrow();
        SemanticVersion preC = SemanticVersion.parse("1.0.0-beta+1").orElseThrow();

        assertEquals(plain, prefixedWithBuild);
        assertEquals(plain.hashCode(), prefixedWithBuild.hashCode());
        assertEquals("0.1.1", prefixedWithBuild.normalized());
        assertEquals("0.1.1", prefixedWithBuild.toString());

        assertEquals(preA, preB);
        assertEquals(preA.hashCode(), preB.hashCode());
        assertEquals("1.0.0-alpha", preA.toString());

        assertNotEquals(preA, preC);
        assertNotEquals(plain, preA);
        assertFalse(plain.equals(null));
        assertFalse(plain.equals("0.1.1"));
    }
}
