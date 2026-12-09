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
import java.util.Optional;

public final class UpdateResolver {

    private static final String PROJECT_SLUG = "lazyballer";

    private UpdateResolver() {
    }

    public static Optional<UpdateInfo> resolveLatestUpdate(
            String currentVersionRaw,
            String minecraftVersion,
            boolean notifyBetaUpdates,
            List<ModrinthVersion> candidates
    ) {
        Optional<SemanticVersion> parsedCurrent = SemanticVersion.parse(currentVersionRaw);
        if (parsedCurrent.isEmpty()
                || minecraftVersion == null
                || minecraftVersion.isBlank()
                || candidates == null
                || candidates.isEmpty()) {
            return Optional.empty();
        }

        SemanticVersion current = parsedCurrent.get();
        boolean allowBeta = notifyBetaUpdates || current.isPreRelease();
        boolean allowAlpha = current.isAlpha();

        ModrinthVersion bestCandidate = null;
        SemanticVersion bestSemVer = null;
        String bestType = null;
        int bestEffectiveRank = -1;
        int bestRawRank = -1;

        for (ModrinthVersion candidate : candidates) {
            if (candidate == null || !candidate.isListed()) {
                continue;
            }
            if (!supportsFabric(candidate) || !candidate.gameVersions().contains(minecraftVersion)) {
                continue;
            }

            Optional<SemanticVersion> parsedCandidate = SemanticVersion.parse(candidate.versionNumber());
            if (parsedCandidate.isEmpty()) {
                continue;
            }
            SemanticVersion candidateSemVer = parsedCandidate.get();
            if (candidateSemVer.compareTo(current) <= 0) {
                continue;
            }

            String rawType = candidate.versionType();
            String normalizedType;
            int rawChannelRank;
            if ("release".equalsIgnoreCase(rawType)) {
                normalizedType = "release";
                rawChannelRank = 3;
            } else if ("beta".equalsIgnoreCase(rawType)) {
                normalizedType = "beta";
                rawChannelRank = 2;
            } else if ("alpha".equalsIgnoreCase(rawType)) {
                normalizedType = "alpha";
                rawChannelRank = 1;
            } else {
                continue;
            }

            int effectiveChannelRank;
            boolean eligible;
            if ("alpha".equals(normalizedType) || candidateSemVer.isAlpha()) {
                effectiveChannelRank = 1;
                eligible = allowAlpha;
            } else if ("beta".equals(normalizedType) || candidateSemVer.isPreRelease()) {
                effectiveChannelRank = 2;
                eligible = allowBeta;
            } else {
                effectiveChannelRank = 3;
                eligible = true;
            }

            if (!eligible) {
                continue;
            }

            boolean isBetter;
            if (bestCandidate == null) {
                isBetter = true;
            } else {
                int semVerComparison = candidateSemVer.compareTo(bestSemVer);
                if (semVerComparison > 0) {
                    isBetter = true;
                } else if (semVerComparison < 0) {
                    isBetter = false;
                } else if (effectiveChannelRank != bestEffectiveRank) {
                    isBetter = effectiveChannelRank > bestEffectiveRank;
                } else {
                    isBetter = rawChannelRank > bestRawRank;
                }
            }

            if (isBetter) {
                bestCandidate = candidate;
                bestSemVer = candidateSemVer;
                bestType = normalizedType;
                bestEffectiveRank = effectiveChannelRank;
                bestRawRank = rawChannelRank;
            }
        }

        if (bestCandidate == null) {
            return Optional.empty();
        }

        String downloadUrl = UpdateInfo.buildDownloadUrl(PROJECT_SLUG, bestCandidate.id());
        return Optional.of(new UpdateInfo(
                bestSemVer.normalized(),
                bestType,
                bestCandidate.id(),
                downloadUrl
        ));
    }

    private static boolean supportsFabric(ModrinthVersion candidate) {
        for (String loader : candidate.loaders()) {
            if ("fabric".equalsIgnoreCase(loader)) {
                return true;
            }
        }
        return false;
    }
}
