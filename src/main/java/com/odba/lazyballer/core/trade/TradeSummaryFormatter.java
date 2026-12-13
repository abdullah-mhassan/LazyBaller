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

import com.odba.lazyballer.core.VisitorMessageParser;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class TradeSummaryFormatter {

    public record InspectedTradeItem(
            String displayName,
            int count,
            List<String> upgradeTags,
            List<ItemFlag> flags
    ) {
        public InspectedTradeItem {
            displayName = displayName == null ? "" : displayName;
            count = Math.max(1, count);
            upgradeTags = upgradeTags == null ? List.of() : List.copyOf(upgradeTags);
            flags = flags == null ? List.of() : List.copyOf(flags);
        }
    }

    public record TradeOverlayModel(
            String counterpartyName,
            boolean blacklisted,
            List<String> swapAlerts,
            long acceptGuardRemainingMs,
            String budgetWarning,
            String youPayFormatted,
            String youReceiveFormatted,
            List<InspectedTradeItem> otherItems
    ) {
        public TradeOverlayModel {
            counterpartyName = counterpartyName == null ? "" : counterpartyName;
            swapAlerts = swapAlerts == null ? List.of() : List.copyOf(swapAlerts);
            acceptGuardRemainingMs = Math.max(0L, acceptGuardRemainingMs);
            budgetWarning = budgetWarning == null ? "" : budgetWarning;
            youPayFormatted = youPayFormatted == null ? "" : youPayFormatted;
            youReceiveFormatted = youReceiveFormatted == null ? "" : youReceiveFormatted;
            otherItems = otherItems == null ? List.of() : List.copyOf(otherItems);
        }

        public boolean hasUrgentWarning() {
            return blacklisted
                    || !swapAlerts.isEmpty()
                    || acceptGuardRemainingMs > 0L
                    || !budgetWarning.isEmpty()
                    || otherItems.stream().anyMatch(
                            item -> item.flags().stream().anyMatch(f -> f.severity() == ItemFlag.Severity.DANGER)
                    );
        }
    }

    private TradeSummaryFormatter() {
    }

    public static TradeOverlayModel build(
            TradeMenuSnapshot snapshot,
            boolean blacklisted,
            List<String> swapAlerts,
            long acceptGuardRemainingMs,
            Optional<BudgetGuard.BudgetWarning> budgetWarning,
            boolean inspectItems
    ) {
        String budgetWarningText = (budgetWarning != null && budgetWarning.isPresent())
                ? budgetWarning.get().message()
                : "";

        if (snapshot == null) {
            return new TradeOverlayModel(
                    "",
                    blacklisted,
                    swapAlerts,
                    acceptGuardRemainingMs,
                    budgetWarningText,
                    "0",
                    "0",
                    List.of()
            );
        }

        String youPayFormatted = CoinFormat.formatCoins(snapshot.selfSide().coins());
        String youReceiveFormatted = CoinFormat.formatCoins(snapshot.otherSide().coins());

        List<TradeItemSnapshot> sideItems = snapshot.otherSide().items();
        List<InspectedTradeItem> otherItems = new ArrayList<>(sideItems.size());
        for (TradeItemSnapshot entry : sideItems) {
            SkyBlockItemData item = entry.item();
            String displayName = resolveDisplayName(item);
            if (inspectItems) {
                ItemInspectionResult inspection = ItemInspector.inspect(item);
                otherItems.add(new InspectedTradeItem(
                        displayName,
                        item.count(),
                        inspection.upgradeTags(),
                        inspection.flags()
                ));
            } else {
                otherItems.add(new InspectedTradeItem(
                        displayName,
                        item.count(),
                        List.of(),
                        List.of()
                ));
            }
        }

        return new TradeOverlayModel(
                snapshot.counterpartyName(),
                blacklisted,
                swapAlerts,
                acceptGuardRemainingMs,
                budgetWarningText,
                youPayFormatted,
                youReceiveFormatted,
                otherItems
        );
    }

    private static String resolveDisplayName(SkyBlockItemData item) {
        String stripped = VisitorMessageParser.stripFormatting(item.displayName()).trim();
        if (!stripped.isEmpty()) {
            return stripped;
        }
        String skyblockId = item.skyblockId().trim();
        if (!skyblockId.isEmpty()) {
            return skyblockId;
        }
        return "Item";
    }
}
