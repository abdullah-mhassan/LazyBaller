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

import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;

public final class BudgetGuard {

    public record BudgetWarning(
            long tradeCoins,
            long budgetCoins,
            double percentOfBudget,
            int maxSpendPercent,
            String message
    ) {
    }

    private BudgetGuard() {
    }

    public static Optional<BudgetWarning> evaluate(
            long selfOfferedCoins,
            String rawBudget,
            int maxSpendPercent,
            boolean enabled
    ) {
        if (!enabled || selfOfferedCoins <= 0L || maxSpendPercent >= 100) {
            return Optional.empty();
        }

        OptionalLong parsedBudget = CoinFormat.parseCoins(rawBudget);
        if (parsedBudget.isEmpty()) {
            return Optional.empty();
        }

        long budgetCoins = parsedBudget.getAsLong();
        if (budgetCoins <= 0L) {
            return Optional.empty();
        }

        int limit = Math.clamp(maxSpendPercent, 5, 100);
        double percent = (selfOfferedCoins * 100.0) / budgetCoins;
        if (percent > limit) {
            String message = String.format(
                    Locale.ROOT,
                    "Budget: %s is %d%% of %s (limit %d%%)",
                    CoinFormat.formatCoins(selfOfferedCoins),
                    Math.round(percent),
                    CoinFormat.formatCoins(budgetCoins),
                    limit
            );
            return Optional.of(new BudgetWarning(selfOfferedCoins, budgetCoins, percent, limit, message));
        }

        return Optional.empty();
    }
}
