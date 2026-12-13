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

import com.odba.lazyballer.core.market.ManipulationDetector.ManipulationAssessment;
import com.odba.lazyballer.core.market.ManipulationDetector.MarketRisk;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ManipulationDetectorTest {

    @Test
    void cleanItemWithHealthyRatioAndVolume() {
        ManipulationAssessment result = ManipulationDetector.assess(
                110_000_000.0,
                new AuctionAverage(100_000_000.0, 20.0)
        );

        assertEquals(MarketRisk.CLEAN, result.risk());
        assertFalse(result.isRisky());
        assertEquals(110_000_000.0, result.lowestBin());
        assertEquals(100_000_000.0, result.averagePrice());
        assertEquals(1.1, result.ratioToAverage(), 1e-9);
        assertEquals(20.0, result.dailyVolume());
        assertTrue(result.flags().isEmpty());
    }

    @Test
    void likelyManipulatedAtOrAboveOnePointFourFiveRatioWithHighVolume() {
        ManipulationAssessment result = ManipulationDetector.assess(
                145_000_000.0,
                new AuctionAverage(100_000_000.0, 40.0)
        );

        assertEquals(MarketRisk.LIKELY_MANIPULATED, result.risk());
        assertTrue(result.isRisky());
        assertEquals(1.45, result.ratioToAverage(), 1e-9);
        assertEquals(List.of("LIKELY MANIPULATED"), result.flags());
    }

    @Test
    void manipulatedBorderlineOnlyFlagsWhenVolumeBelowFive() {
        ManipulationAssessment borderlineLowVol = ManipulationDetector.assess(
                130_000_000.0,
                new AuctionAverage(100_000_000.0, 4.9)
        );
        assertEquals(MarketRisk.LIKELY_MANIPULATED, borderlineLowVol.risk());
        assertTrue(borderlineLowVol.isRisky());
        assertEquals(List.of("LIKELY MANIPULATED"), borderlineLowVol.flags());

        ManipulationAssessment borderlineNormalVol = ManipulationDetector.assess(
                130_000_000.0,
                new AuctionAverage(100_000_000.0, 5.0)
        );
        assertEquals(MarketRisk.CLEAN, borderlineNormalVol.risk());
        assertFalse(borderlineNormalVol.isRisky());
        assertTrue(borderlineNormalVol.flags().isEmpty());
    }

    @Test
    void veryLowVolumeWithNormalPrice() {
        ManipulationAssessment lowVol = ManipulationDetector.assess(
                105_000_000.0,
                new AuctionAverage(100_000_000.0, 2.9)
        );
        assertEquals(MarketRisk.VERY_LOW_VOLUME, lowVol.risk());
        assertTrue(lowVol.isRisky());
        assertEquals(List.of("VERY LOW VOLUME"), lowVol.flags());

        ManipulationAssessment boundaryVol = ManipulationDetector.assess(
                105_000_000.0,
                new AuctionAverage(100_000_000.0, 3.0)
        );
        assertEquals(MarketRisk.CLEAN, boundaryVol.risk());
        assertFalse(boundaryVol.isRisky());
    }

    @Test
    void manipulatedAndVeryLowVolumeCombinesBothFlags() {
        ManipulationAssessment both = ManipulationDetector.assess(
                135_000_000.0,
                new AuctionAverage(100_000_000.0, 1.5)
        );

        assertEquals(MarketRisk.MANIPULATED_AND_LOW_VOLUME, both.risk());
        assertTrue(both.isRisky());
        assertEquals(List.of("LIKELY MANIPULATED", "VERY LOW VOLUME"), both.flags());
    }

    @Test
    void unknownVolumeDoesNotFalseFlagLowVolumeOrBorderlineRatio() {
        ManipulationAssessment normalUnknownVol = ManipulationDetector.assess(
                110_000_000.0,
                new AuctionAverage(100_000_000.0, -1.0)
        );
        assertEquals(MarketRisk.CLEAN, normalUnknownVol.risk());
        assertFalse(normalUnknownVol.isRisky());
        assertEquals(-1.0, normalUnknownVol.dailyVolume());
        assertTrue(normalUnknownVol.flags().isEmpty());

        ManipulationAssessment borderlineUnknownVol = ManipulationDetector.assess(
                135_000_000.0,
                new AuctionAverage(100_000_000.0, -1.0)
        );
        assertEquals(MarketRisk.CLEAN, borderlineUnknownVol.risk());
        assertFalse(borderlineUnknownVol.isRisky());

        ManipulationAssessment highRatioUnknownVol = ManipulationDetector.assess(
                150_000_000.0,
                new AuctionAverage(100_000_000.0, -1.0)
        );
        assertEquals(MarketRisk.LIKELY_MANIPULATED, highRatioUnknownVol.risk());
        assertEquals(List.of("LIKELY MANIPULATED"), highRatioUnknownVol.flags());
    }

    @Test
    void handlesMissingAverageInvalidLowestBinAndDefensiveFlags() {
        ManipulationAssessment nullAvg = ManipulationDetector.assess(50_000_000.0, null);
        assertEquals(MarketRisk.CLEAN, nullAvg.risk());
        assertEquals(50_000_000.0, nullAvg.lowestBin());
        assertEquals(0.0, nullAvg.averagePrice());
        assertEquals(0.0, nullAvg.ratioToAverage());
        assertEquals(-1.0, nullAvg.dailyVolume());
        assertTrue(nullAvg.flags().isEmpty());

        ManipulationAssessment nanBin = ManipulationDetector.assess(Double.NaN, new AuctionAverage(100.0, 1.0));
        assertEquals(MarketRisk.CLEAN, nanBin.risk());
        assertEquals(0.0, nanBin.lowestBin());
        assertEquals(-1.0, nanBin.dailyVolume());

        ManipulationAssessment zeroBin = ManipulationDetector.assess(0.0, new AuctionAverage(100.0, 1.0));
        assertEquals(MarketRisk.CLEAN, zeroBin.risk());
        assertEquals(0.0, zeroBin.lowestBin());

        List<String> mutable = new ArrayList<>();
        mutable.add("FLAG");
        ManipulationAssessment defensive = new ManipulationAssessment(MarketRisk.LIKELY_MANIPULATED, 10.0, 5.0, 2.0, 1.0, mutable);
        mutable.clear();
        assertEquals(List.of("FLAG"), defensive.flags());
        assertThrows(UnsupportedOperationException.class, () -> defensive.flags().add("OTHER"));
        assertTrue(new ManipulationAssessment(MarketRisk.CLEAN, 0, 0, 0, -1, null).flags().isEmpty());
    }
}
