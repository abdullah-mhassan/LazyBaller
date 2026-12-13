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

package com.odba.lazyballer.gui;

import com.odba.lazyballer.core.market.LowballCalculator;
import org.junit.jupiter.api.Test;

import java.util.function.BiFunction;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TradeOverlayRendererTest {

    private static final ToIntFunction<String> MONOSPACE_WIDTH = s -> s == null ? 0 : s.length();
    private static final BiFunction<String, Integer, String> MONOSPACE_SUBSTR = (s, max) -> {
        if (s == null || max <= 0) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max);
    };

    @Test
    void selectsMagnitudePreservingOfferChipLabelAcrossWidths() {
        LowballCalculator.OfferTier tier = new LowballCalculator.OfferTier(
                10,
                95_850_000L,
                10_650_000L,
                "95.85M",
                "I can do 95.85M for that"
        );

        // "-10% 95.85M" is 11 chars
        assertEquals(
                "-10% 95.85M",
                TradeOverlayRenderer.selectOfferChipLabel(tier, 11, MONOSPACE_WIDTH, MONOSPACE_SUBSTR)
        );

        // "-10%95.85M" is 10 chars -> drops space instead of truncating 'M'
        assertEquals(
                "-10%95.85M",
                TradeOverlayRenderer.selectOfferChipLabel(tier, 10, MONOSPACE_WIDTH, MONOSPACE_SUBSTR)
        );

        // "95.85M" is 6 chars -> drops margin instead of truncating 'M'
        assertEquals(
                "95.85M",
                TradeOverlayRenderer.selectOfferChipLabel(tier, 8, MONOSPACE_WIDTH, MONOSPACE_SUBSTR)
        );
        assertEquals(
                "95.85M",
                TradeOverlayRenderer.selectOfferChipLabel(tier, 6, MONOSPACE_WIDTH, MONOSPACE_SUBSTR)
        );

        // Only if even offerOnly exceeds width, falls back to substring of offerOnly
        assertEquals(
                "95.8",
                TradeOverlayRenderer.selectOfferChipLabel(tier, 4, MONOSPACE_WIDTH, MONOSPACE_SUBSTR)
        );
    }
}
