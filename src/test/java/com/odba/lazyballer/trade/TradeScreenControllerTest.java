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

package com.odba.lazyballer.trade;

import com.odba.lazyballer.core.market.LowballCalculator;
import com.odba.lazyballer.core.market.ManipulationDetector;
import com.odba.lazyballer.core.trade.TradeSummaryFormatter;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeScreenControllerTest {

    @Test
    void detectsManipulationRiskFromTradeValuation() {
        ManipulationDetector.ManipulationAssessment cleanRisk = new ManipulationDetector.ManipulationAssessment(
                ManipulationDetector.MarketRisk.CLEAN,
                100.0,
                100.0,
                1.0,
                20.0,
                List.of()
        );
        ManipulationDetector.ManipulationAssessment manipulatedRisk = new ManipulationDetector.ManipulationAssessment(
                ManipulationDetector.MarketRisk.LIKELY_MANIPULATED,
                200.0,
                100.0,
                2.0,
                10.0,
                List.of("LIKELY MANIPULATED")
        );

        LowballCalculator.TradeValuation cleanValuation = new LowballCalculator.TradeValuation(
                100L, 0L, 100L, 0L, 100L,
                List.of(new LowballCalculator.ItemValuation(
                        "Item", 1, 100L, 0L, 100L, LowballCalculator.PriceSource.LOWEST_BIN, cleanRisk)),
                List.of(),
                false
        );
        LowballCalculator.TradeValuation riskyValuation = new LowballCalculator.TradeValuation(
                200L, 0L, 200L, 0L, 200L,
                List.of(new LowballCalculator.ItemValuation(
                        "Manipulated Item", 1, 200L, 0L, 200L, LowballCalculator.PriceSource.LOWEST_BIN, manipulatedRisk)),
                List.of(),
                false
        );

        assertFalse(TradeScreenController.hasManipulationRisk(null));
        assertFalse(TradeScreenController.hasManipulationRisk(cleanValuation));
        assertTrue(TradeScreenController.hasManipulationRisk(riskyValuation));
    }

    @Test
    void rendersOverlayForManipulationRiskEvenWhenTradeSummaryOverlayDisabled() {
        TradeSummaryFormatter.TradeOverlayModel calmModel = new TradeSummaryFormatter.TradeOverlayModel(
                "Seller",
                false,
                List.of(),
                0L,
                "",
                "0",
                "0",
                List.of()
        );
        TradeSummaryFormatter.TradeOverlayModel urgentModel = new TradeSummaryFormatter.TradeOverlayModel(
                "Seller",
                true,
                List.of(),
                0L,
                "",
                "0",
                "0",
                List.of()
        );
        ManipulationDetector.ManipulationAssessment manipulatedRisk = new ManipulationDetector.ManipulationAssessment(
                ManipulationDetector.MarketRisk.LIKELY_MANIPULATED,
                200.0,
                100.0,
                2.0,
                10.0,
                List.of("LIKELY MANIPULATED")
        );
        LowballCalculator.TradeValuation riskyValuation = new LowballCalculator.TradeValuation(
                200L, 0L, 200L, 0L, 200L,
                List.of(new LowballCalculator.ItemValuation(
                        "Manipulated Item", 1, 200L, 0L, 200L, LowballCalculator.PriceSource.LOWEST_BIN, manipulatedRisk)),
                List.of(),
                false
        );

        assertFalse(TradeScreenController.shouldRenderOverlay(true, null, true, true, riskyValuation));
        assertTrue(TradeScreenController.shouldRenderOverlay(true, calmModel, false, false, null));
        assertTrue(TradeScreenController.shouldRenderOverlay(false, urgentModel, false, false, null));
        assertTrue(TradeScreenController.shouldRenderOverlay(false, calmModel, true, true, riskyValuation));
        assertFalse(TradeScreenController.shouldRenderOverlay(false, calmModel, true, false, riskyValuation));
        assertFalse(TradeScreenController.shouldRenderOverlay(false, calmModel, false, true, riskyValuation));
    }
}
