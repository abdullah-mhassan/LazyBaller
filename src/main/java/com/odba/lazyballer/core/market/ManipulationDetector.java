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

package com.odba.lazyballer.core.market;

import java.util.ArrayList;
import java.util.List;

public final class ManipulationDetector {

    public enum MarketRisk {
        CLEAN,
        LIKELY_MANIPULATED,
        VERY_LOW_VOLUME,
        MANIPULATED_AND_LOW_VOLUME
    }

    public record ManipulationAssessment(
            MarketRisk risk,
            double lowestBin,
            double averagePrice,
            double ratioToAverage,
            double dailyVolume,
            List<String> flags
    ) {

        public ManipulationAssessment {
            risk = risk == null ? MarketRisk.CLEAN : risk;
            flags = flags == null ? List.of() : List.copyOf(flags);
        }

        public boolean isRisky() {
            return risk != MarketRisk.CLEAN;
        }
    }

    private ManipulationDetector() {
    }

    public static ManipulationAssessment assess(double lowestBin, AuctionAverage average) {
        if (average == null || lowestBin <= 0.0 || !Double.isFinite(lowestBin)) {
            return new ManipulationAssessment(
                    MarketRisk.CLEAN,
                    Math.max(0.0, Double.isFinite(lowestBin) ? lowestBin : 0.0),
                    0.0,
                    0.0,
                    -1.0,
                    List.of()
            );
        }

        double avgPrice = average.averagePrice();
        double dailyVol = average.dailyVolume();
        double ratio = avgPrice > 0.0 ? lowestBin / avgPrice : 0.0;
        boolean manipulated = avgPrice > 0.0
                && (ratio >= 1.45 || (ratio >= 1.30 && dailyVol >= 0.0 && dailyVol < 5.0));
        boolean lowVolume = dailyVol >= 0.0 && dailyVol < 3.0;

        List<String> flags = new ArrayList<>(2);
        if (manipulated) {
            flags.add("LIKELY MANIPULATED");
        }
        if (lowVolume) {
            flags.add("VERY LOW VOLUME");
        }

        MarketRisk risk;
        if (manipulated && lowVolume) {
            risk = MarketRisk.MANIPULATED_AND_LOW_VOLUME;
        } else if (manipulated) {
            risk = MarketRisk.LIKELY_MANIPULATED;
        } else if (lowVolume) {
            risk = MarketRisk.VERY_LOW_VOLUME;
        } else {
            risk = MarketRisk.CLEAN;
        }

        return new ManipulationAssessment(risk, lowestBin, avgPrice, ratio, dailyVol, flags);
    }
}
