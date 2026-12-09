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
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UpdateResolverTest {

    @Test
    void modrinthVersionMakesDefensiveUnmodifiableCopiesAndChecksListedStatus() {
        List<String> mutableLoaders = new ArrayList<>(Arrays.asList("fabric", null));
        List<String> mutableGameVersions = new ArrayList<>(Arrays.asList("26.2", null));

        ModrinthVersion version = new ModrinthVersion(
                "v1",
                "0.2.0",
                "release",
                "LISTED",
                mutableLoaders,
                mutableGameVersions
        );

        mutableLoaders.add("quilt");
        mutableGameVersions.add("26.3");

        assertEquals(List.of("fabric"), version.loaders());
        assertEquals(List.of("26.2"), version.gameVersions());
        assertThrows(UnsupportedOperationException.class, () -> version.loaders().add("forge"));
        assertThrows(UnsupportedOperationException.class, () -> version.gameVersions().add("26.4"));
        assertTrue(version.isListed());

        ModrinthVersion nullLists = new ModrinthVersion("v2", "0.2.0", "release", "unlisted", null, null);
        assertEquals(List.of(), nullLists.loaders());
        assertEquals(List.of(), nullLists.gameVersions());
        assertFalse(nullLists.isListed());

        ModrinthVersion nullStatus = new ModrinthVersion("v3", "0.2.0", "release", null, List.of(), List.of());
        assertFalse(nullStatus.isListed());
    }

    @Test
    void buildsSafeDownloadUrlsAndFallsBackForUnsafeIdsAndSlugs() {
        assertEquals(
                "https://modrinth.com/mod/lazyballer/versions",
                UpdateInfo.DEFAULT_VERSIONS_URL
        );
        assertEquals(
                "https://modrinth.com/mod/lazyballer/version/Ab12_x-Y",
                UpdateInfo.buildDownloadUrl("lazyballer", "Ab12_x-Y")
        );
        assertEquals(
                "https://modrinth.com/mod/other_mod-1/version/Ver_9",
                UpdateInfo.buildDownloadUrl("other_mod-1", "Ver_9")
        );
        assertEquals(
                "https://modrinth.com/mod/other_mod-1/versions",
                UpdateInfo.buildDownloadUrl("other_mod-1", "../evil")
        );
        assertEquals(
                "https://modrinth.com/mod/lazyballer/version/Ab12_x-Y",
                UpdateInfo.buildDownloadUrl(null, "Ab12_x-Y")
        );
        assertEquals(
                "https://modrinth.com/mod/lazyballer/version/Ab12_x-Y",
                UpdateInfo.buildDownloadUrl("", "Ab12_x-Y")
        );
        assertEquals(
                "https://modrinth.com/mod/lazyballer/version/Ab12_x-Y",
                UpdateInfo.buildDownloadUrl("   ", "Ab12_x-Y")
        );
        assertEquals(
                "https://modrinth.com/mod/lazyballer/version/Ab12_x-Y",
                UpdateInfo.buildDownloadUrl("  ../bad  ", "Ab12_x-Y")
        );
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "../evil",
            "a b",
            "   ",
            "id/sub",
            "id?q=1",
            "id#frag",
            "id\n",
            "id\u00e9"
    })
    void rejectsUnsafeOrEmptyVersionIdsInDownloadUrl(String unsafeVersionId) {
        assertEquals(
                "https://modrinth.com/mod/lazyballer/versions",
                UpdateInfo.buildDownloadUrl("lazyballer", unsafeVersionId)
        );
    }

    @Test
    void detectsPreReleaseFromChannelTypeOrSemVerSuffix() {
        assertFalse(new UpdateInfo("0.2.0", "release", "id1", UpdateInfo.DEFAULT_VERSIONS_URL).isPreRelease());
        assertFalse(new UpdateInfo("0.2.0", "RELEASE", "id2", UpdateInfo.DEFAULT_VERSIONS_URL).isPreRelease());
        assertTrue(new UpdateInfo("0.2.0-rc.1", "release", "id3", UpdateInfo.DEFAULT_VERSIONS_URL).isPreRelease());
        assertTrue(new UpdateInfo("0.1.1", "beta", "id4", UpdateInfo.DEFAULT_VERSIONS_URL).isPreRelease());
        assertTrue(new UpdateInfo("0.2.0-beta.1", "BETA", "id5", UpdateInfo.DEFAULT_VERSIONS_URL).isPreRelease());
        assertTrue(new UpdateInfo("0.2.0-alpha.1", "alpha", "id6", UpdateInfo.DEFAULT_VERSIONS_URL).isPreRelease());
        assertTrue(new UpdateInfo("0.2.0", null, "id7", UpdateInfo.DEFAULT_VERSIONS_URL).isPreRelease());
    }

    @Test
    void stableUserWithoutBetaOptInPicksReleaseAndIgnoresBetaAlphaAndBetaTaggedRelease() {
        List<ModrinthVersion> candidates = List.of(
                listedFabric("rel-011", "0.1.1", "release", "26.2"),
                listedFabric("beta-020", "0.2.0-beta.1", "beta", "26.2"),
                listedFabric("beta-nosuffix", "0.1.2", "beta", "26.2"),
                listedFabric("alpha-020", "0.2.0-alpha.1", "alpha", "26.2"),
                listedFabric("rel-rc-pre", "0.2.0-rc.1", "release", "26.2"),
                listedFabric("rel-alpha-pre", "0.2.0-alpha.2", "release", "26.2")
        );

        Optional<UpdateInfo> resolved = UpdateResolver.resolveLatestUpdate("0.1.0", "26.2", false, candidates);

        assertEquals(
                Optional.of(new UpdateInfo(
                        "0.1.1",
                        "release",
                        "rel-011",
                        "https://modrinth.com/mod/lazyballer/version/rel-011"
                )),
                resolved
        );
        assertFalse(resolved.orElseThrow().isPreRelease());
    }

    @Test
    void stableUserWithBetaOptInPicksHighestBetaOverLowerBetaAndIgnoresAlpha() {
        List<ModrinthVersion> candidates = List.of(
                listedFabric("beta-1", "0.2.0-beta.1", "beta", "26.2"),
                listedFabric("beta-2", "0.2.0-beta.2", "beta", "26.2"),
                listedFabric("alpha-5", "0.2.0-alpha.5", "alpha", "26.2"),
                listedFabric("mislabeled-alpha", "0.2.0-alpha.9", "beta", "26.2")
        );

        Optional<UpdateInfo> resolved = UpdateResolver.resolveLatestUpdate("0.1.1", "26.2", true, candidates);

        assertEquals(
                Optional.of(new UpdateInfo(
                        "0.2.0-beta.2",
                        "beta",
                        "beta-2",
                        "https://modrinth.com/mod/lazyballer/version/beta-2"
                )),
                resolved
        );
        assertTrue(resolved.orElseThrow().isPreRelease());
    }

    @Test
    void stableUserWithBetaOptInPicksReleaseOverBetaPreReleaseAndAllowsNonAlphaReleasePreRelease() {
        List<ModrinthVersion> withStableRelease = List.of(
                listedFabric("beta-10", "0.2.0-beta.10", "beta", "26.2"),
                listedFabric("rel-020", "0.2.0", "release", "26.2"),
                listedFabric("alpha-99", "0.3.0-alpha.1", "alpha", "26.2")
        );

        Optional<UpdateInfo> resolvedStable = UpdateResolver.resolveLatestUpdate("0.1.1", "26.2", true, withStableRelease);
        assertEquals(
                Optional.of(new UpdateInfo(
                        "0.2.0",
                        "release",
                        "rel-020",
                        "https://modrinth.com/mod/lazyballer/version/rel-020"
                )),
                resolvedStable
        );

        List<ModrinthVersion> onlyReleaseTaggedRc = List.of(
                listedFabric("rc-1", "0.2.0-rc.1", "release", "26.2")
        );
        Optional<UpdateInfo> resolvedRcForBetaOptIn = UpdateResolver.resolveLatestUpdate("0.1.1", "26.2", true, onlyReleaseTaggedRc);
        assertTrue(resolvedRcForBetaOptIn.isPresent());
        assertEquals("0.2.0-rc.1", resolvedRcForBetaOptIn.get().versionNumber());
        assertTrue(resolvedRcForBetaOptIn.get().isPreRelease());
        assertEquals(Optional.empty(), UpdateResolver.resolveLatestUpdate("0.1.1", "26.2", false, onlyReleaseTaggedRc));
    }

    @Test
    void betaUserAutomaticallySeesBetaAndReleaseEvenWithNotifyBetaFalse() {
        List<ModrinthVersion> betaAndAlpha = List.of(
                listedFabric("beta-2", "0.2.0-beta.2", "beta", "26.2"),
                listedFabric("alpha-3", "0.3.0-alpha.1", "alpha", "26.2"),
                listedFabric("beta-mislabeled-alpha", "0.3.0-alpha.2", "beta", "26.2")
        );

        Optional<UpdateInfo> resolvedBeta = UpdateResolver.resolveLatestUpdate("0.2.0-beta.1", "26.2", false, betaAndAlpha);
        assertEquals(
                Optional.of(new UpdateInfo(
                        "0.2.0-beta.2",
                        "beta",
                        "beta-2",
                        "https://modrinth.com/mod/lazyballer/version/beta-2"
                )),
                resolvedBeta
        );

        List<ModrinthVersion> betaReleaseAndAlpha = List.of(
                listedFabric("beta-2", "0.2.0-beta.2", "beta", "26.2"),
                listedFabric("rel-020", "0.2.0", "release", "26.2"),
                listedFabric("alpha-3", "0.3.0-alpha.1", "alpha", "26.2")
        );
        Optional<UpdateInfo> resolvedRelease = UpdateResolver.resolveLatestUpdate("0.2.0-beta.1", "26.2", false, betaReleaseAndAlpha);
        assertEquals("0.2.0", resolvedRelease.orElseThrow().versionNumber());
        assertEquals("release", resolvedRelease.orElseThrow().versionType());
    }

    @Test
    void alphaUserSeesAlphaBetaAndReleaseEvenWithNotifyBetaFalse() {
        List<ModrinthVersion> onlyAlpha = List.of(
                listedFabric("alpha-2", "0.2.0-alpha.2", "alpha", "26.2")
        );
        Optional<UpdateInfo> resolvedAlpha = UpdateResolver.resolveLatestUpdate("0.2.0-alpha.1", "26.2", false, onlyAlpha);
        assertEquals(
                Optional.of(new UpdateInfo(
                        "0.2.0-alpha.2",
                        "alpha",
                        "alpha-2",
                        "https://modrinth.com/mod/lazyballer/version/alpha-2"
                )),
                resolvedAlpha
        );

        List<ModrinthVersion> alphaAndBeta = List.of(
                listedFabric("alpha-2", "0.2.0-alpha.2", "alpha", "26.2"),
                listedFabric("beta-1", "0.2.0-beta.1", "beta", "26.2")
        );
        Optional<UpdateInfo> resolvedBeta = UpdateResolver.resolveLatestUpdate("0.2.0-alpha.1", "26.2", false, alphaAndBeta);
        assertEquals("0.2.0-beta.1", resolvedBeta.orElseThrow().versionNumber());

        List<ModrinthVersion> allChannels = List.of(
                listedFabric("alpha-2", "0.2.0-alpha.2", "alpha", "26.2"),
                listedFabric("beta-1", "0.2.0-beta.1", "beta", "26.2"),
                listedFabric("rel-020", "0.2.0", "release", "26.2")
        );
        Optional<UpdateInfo> resolvedRelease = UpdateResolver.resolveLatestUpdate("0.2.0-alpha.1", "26.2", false, allChannels);
        assertEquals("0.2.0", resolvedRelease.orElseThrow().versionNumber());

        List<ModrinthVersion> alphaTypeWithoutSuffix = List.of(
                listedFabric("alpha-plain", "0.3.0", "alpha", "26.2")
        );
        assertEquals(Optional.empty(), UpdateResolver.resolveLatestUpdate("0.2.0-beta.1", "26.2", true, alphaTypeWithoutSuffix));
        assertTrue(UpdateResolver.resolveLatestUpdate("0.2.0-alpha.1", "26.2", false, alphaTypeWithoutSuffix).isPresent());
    }

    @Test
    void filtersOutUnlistedWrongLoaderWrongMcVersionEqualOlderAndInvalidCandidates() {
        List<ModrinthVersion> candidates = Arrays.asList(
                null,
                new ModrinthVersion("archived", "0.9.0", "release", "archived", List.of("fabric"), List.of("26.2")),
                new ModrinthVersion("draft", "0.9.0", "release", "draft", List.of("fabric"), List.of("26.2")),
                new ModrinthVersion("unlisted", "0.9.0", "release", "unlisted", List.of("fabric"), List.of("26.2")),
                new ModrinthVersion("blank-status", "0.9.0", "release", "", List.of("fabric"), List.of("26.2")),
                new ModrinthVersion("quilt-only", "0.9.0", "release", "listed", List.of("quilt", "fabric-loader"), List.of("26.2")),
                new ModrinthVersion("mc-263", "0.9.0", "release", "listed", List.of("fabric"), List.of("26.3", "26.2.1")),
                listedFabric("same-build", "v0.2.0+build.5", "release", "26.2"),
                listedFabric("older", "0.1.9", "release", "26.2"),
                listedFabric("placeholder", "${version}", "release", "26.2"),
                listedFabric("unknown-type", "0.9.0", "nightly", "26.2"),
                listedFabric("blank-type", "0.9.0", "  ", "26.2")
        );

        assertEquals(Optional.empty(), UpdateResolver.resolveLatestUpdate("0.2.0", "26.2", true, candidates));

        List<ModrinthVersion> validCaseInsensitive = List.of(
                new ModrinthVersion(
                        "valid-ci",
                        "v0.2.1+build.9",
                        "RELEASE",
                        "Listed",
                        List.of("Fabric"),
                        List.of("26.1", "26.2")
                )
        );
        Optional<UpdateInfo> resolved = UpdateResolver.resolveLatestUpdate("0.2.0", "26.2", false, validCaseInsensitive);
        assertEquals(
                Optional.of(new UpdateInfo(
                        "0.2.1",
                        "release",
                        "valid-ci",
                        "https://modrinth.com/mod/lazyballer/version/valid-ci"
                )),
                resolved
        );
    }

    @Test
    void tieBreaksEqualSemVerByPreferringReleaseOverBetaOverAlpha() {
        List<ModrinthVersion> betaThenRelease = List.of(
                listedFabric("beta-id", "0.2.0", "beta", "26.2"),
                listedFabric("release-id", "0.2.0", "release", "26.2")
        );
        Optional<UpdateInfo> winner = UpdateResolver.resolveLatestUpdate("0.1.0", "26.2", true, betaThenRelease);
        assertEquals("release-id", winner.orElseThrow().versionId());
        assertEquals("release", winner.orElseThrow().versionType());

        List<ModrinthVersion> alphaThenBeta = List.of(
                listedFabric("alpha-id", "0.2.0-beta.1", "alpha", "26.2"),
                listedFabric("beta-id", "0.2.0-beta.1", "beta", "26.2")
        );
        Optional<UpdateInfo> betaWinner = UpdateResolver.resolveLatestUpdate("0.1.0-alpha.1", "26.2", false, alphaThenBeta);
        assertEquals("beta-id", betaWinner.orElseThrow().versionId());
        assertEquals("beta", betaWinner.orElseThrow().versionType());
    }

    @Test
    void returnsEmptyWhenCurrentVersionMcVersionOrCandidatesAreInvalid() {
        List<ModrinthVersion> validCandidate = List.of(listedFabric("rel-1", "0.2.0", "release", "26.2"));

        assertEquals(Optional.empty(), UpdateResolver.resolveLatestUpdate(null, "26.2", false, validCandidate));
        assertEquals(Optional.empty(), UpdateResolver.resolveLatestUpdate("${version}", "26.2", false, validCandidate));
        assertEquals(Optional.empty(), UpdateResolver.resolveLatestUpdate("not-semver", "26.2", false, validCandidate));
        assertEquals(Optional.empty(), UpdateResolver.resolveLatestUpdate("0.1.0", null, false, validCandidate));
        assertEquals(Optional.empty(), UpdateResolver.resolveLatestUpdate("0.1.0", "  ", false, validCandidate));
        assertEquals(Optional.empty(), UpdateResolver.resolveLatestUpdate("0.1.0", "26.2", false, null));
        assertEquals(Optional.empty(), UpdateResolver.resolveLatestUpdate("0.1.0", "26.2", false, List.of()));
    }

    private static ModrinthVersion listedFabric(String id, String versionNumber, String versionType, String mcVersion) {
        return new ModrinthVersion(
                id,
                versionNumber,
                versionType,
                "listed",
                List.of("fabric"),
                List.of(mcVersion)
        );
    }
}
