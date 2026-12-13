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

package com.odba.lazyballer.core.trade;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BudgetGuardTest {

    @Test
    void disabledReturnsEmpty() {
        assertEquals(
                Optional.empty(),
                BudgetGuard.evaluate(400_000_000L, "500M", 40, false)
        );
    }

    @Test
    void zeroOrNegativeOfferedCoinsReturnsEmpty() {
        assertEquals(Optional.empty(), BudgetGuard.evaluate(0L, "500M", 40, true));
        assertEquals(Optional.empty(), BudgetGuard.evaluate(-1_000_000L, "500M", 40, true));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "0", "-50M", "not-a-number", "coins"})
    void unparseableOrZeroBudgetReturnsEmpty(String rawBudget) {
        assertEquals(
                Optional.empty(),
                BudgetGuard.evaluate(100_000_000L, rawBudget, 40, true)
        );
    }

    @Test
    void atOrBelowLimitReturnsEmpty() {
        assertEquals(
                Optional.empty(),
                BudgetGuard.evaluate(200_000_000L, "500M", 40, true)
        );
        assertEquals(
                Optional.empty(),
                BudgetGuard.evaluate(150_000_000L, "500M", 40, true)
        );
    }

    @Test
    void aboveLimitReturnsWarningWithExactFormattedMessage() {
        Optional<BudgetGuard.BudgetWarning> result = BudgetGuard.evaluate(
                250_000_000L,
                "500M",
                40,
                true
        );

        assertTrue(result.isPresent());
        BudgetGuard.BudgetWarning warning = result.get();
        assertEquals(250_000_000L, warning.tradeCoins());
        assertEquals(500_000_000L, warning.budgetCoins());
        assertEquals(50.0, warning.percentOfBudget(), 0.0001);
        assertEquals(40, warning.maxSpendPercent());
        assertEquals("Budget: 250M is 50% of 500M (limit 40%)", warning.message());
    }

    @Test
    void limit100PercentReturnsEmptyEvenAtOrAbove100PercentSpend() {
        assertEquals(
                Optional.empty(),
                BudgetGuard.evaluate(500_000_000L, "500M", 100, true)
        );
        assertEquals(
                Optional.empty(),
                BudgetGuard.evaluate(600_000_000L, "500M", 120, true)
        );
    }

    @Test
    void clampsMinimumLimitTo5PercentAndParsesFormattedBudget() {
        assertEquals(
                Optional.empty(),
                BudgetGuard.evaluate(4_000_000L, "§6100m coins", 1, true)
        );

        Optional<BudgetGuard.BudgetWarning> warning = BudgetGuard.evaluate(
                6_000_000L,
                "§6100m coins",
                1,
                true
        );
        assertTrue(warning.isPresent());
        assertEquals(5, warning.get().maxSpendPercent());
        assertEquals("Budget: 6M is 6% of 100M (limit 5%)", warning.get().message());
    }
}
