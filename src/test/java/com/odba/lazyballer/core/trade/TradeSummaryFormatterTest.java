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

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeSummaryFormatterTest {

    @Test
    void buildsModelWithFormattedCoinsWarningsAndInspectedItems() {
        SkyBlockItemData witherBlade = SkyBlockItemData.builder()
                .displayName("§6Heroic Hyperion §6✪✪✪✪✪")
                .skyblockId("HYPERION")
                .count(1)
                .upgradeLevel(5)
                .rarityUpgrades(1)
                .abilityScrolls(List.of("IMPLOSION_SCROLL", "WITHER_SHIELD_SCROLL"))
                .build();

        SkyBlockItemData recombStack = SkyBlockItemData.builder()
                .displayName("§6Recombobulator 3000")
                .skyblockId("RECOMBOBULATOR_3000")
                .count(2)
                .build();

        TradeMenuSnapshot snapshot = new TradeMenuSnapshot(
                "Counterparty",
                new TradeSideSnapshot(List.of(), 50_000_000L),
                new TradeSideSnapshot(
                        List.of(
                                new TradeItemSnapshot(5, witherBlade),
                                new TradeItemSnapshot(6, recombStack)
                        ),
                        500_000_000L
                ),
                1_000L
        );

        BudgetGuard.BudgetWarning warning = new BudgetGuard.BudgetWarning(
                50_000_000L,
                100_000_000L,
                50.0,
                40,
                "Budget: 50M is 50% of 100M (limit 40%)"
        );

        TradeSummaryFormatter.TradeOverlayModel model = TradeSummaryFormatter.build(
                snapshot,
                true,
                List.of("Coins: 600M -> 500M"),
                1_500L,
                Optional.of(warning),
                true
        );

        assertEquals("Counterparty", model.counterpartyName());
        assertTrue(model.blacklisted());
        assertEquals(List.of("Coins: 600M -> 500M"), model.swapAlerts());
        assertEquals(1_500L, model.acceptGuardRemainingMs());
        assertEquals("Budget: 50M is 50% of 100M (limit 40%)", model.budgetWarning());
        assertEquals("50M", model.youPayFormatted());
        assertEquals("500M", model.youReceiveFormatted());
        assertEquals(2, model.otherItems().size());

        TradeSummaryFormatter.InspectedTradeItem first = model.otherItems().get(0);
        assertEquals("Heroic Hyperion ✪✪✪✪✪", first.displayName());
        assertEquals(1, first.count());
        assertTrue(first.upgradeTags().contains("2/3 Scrolls"));
        assertTrue(first.upgradeTags().contains("5★"));
        assertTrue(first.upgradeTags().contains("Recomb"));
        assertTrue(first.flags().stream().anyMatch(f -> f.severity() == ItemFlag.Severity.DANGER));

        TradeSummaryFormatter.InspectedTradeItem second = model.otherItems().get(1);
        assertEquals("Recombobulator 3000", second.displayName());
        assertEquals(2, second.count());
        assertTrue(second.upgradeTags().isEmpty());
        assertTrue(second.flags().isEmpty());

        assertTrue(model.hasUrgentWarning());
    }

    @Test
    void omitsInspectionTagsAndFlagsWhenInspectItemsIsFalse() {
        SkyBlockItemData soulboundBlade = SkyBlockItemData.builder()
                .displayName("§dHyperion")
                .skyblockId("HYPERION")
                .count(3)
                .upgradeLevel(5)
                .soulbound(true)
                .build();

        TradeMenuSnapshot snapshot = new TradeMenuSnapshot(
                "Trader",
                new TradeSideSnapshot(List.of(), 0L),
                new TradeSideSnapshot(List.of(new TradeItemSnapshot(5, soulboundBlade)), 0L),
                2_000L
        );

        TradeSummaryFormatter.TradeOverlayModel model = TradeSummaryFormatter.build(
                snapshot,
                false,
                List.of(),
                0L,
                Optional.empty(),
                false
        );

        assertEquals(1, model.otherItems().size());
        TradeSummaryFormatter.InspectedTradeItem item = model.otherItems().get(0);
        assertEquals("Hyperion", item.displayName());
        assertEquals(3, item.count());
        assertTrue(item.upgradeTags().isEmpty());
        assertTrue(item.flags().isEmpty());
        assertFalse(model.hasUrgentWarning());
    }

    @Test
    void fallsBackToSkyblockIdThenItemWhenDisplayNameIsBlank() {
        SkyBlockItemData idOnly = SkyBlockItemData.builder()
                .displayName("§r   ")
                .skyblockId("ENCHANTED_DIAMOND_BLOCK")
                .count(4)
                .build();
        SkyBlockItemData completelyBlank = SkyBlockItemData.builder()
                .displayName("")
                .skyblockId(" ")
                .count(1)
                .build();

        TradeMenuSnapshot snapshot = new TradeMenuSnapshot(
                "Seller",
                new TradeSideSnapshot(List.of(), 0L),
                new TradeSideSnapshot(
                        List.of(
                                new TradeItemSnapshot(5, idOnly),
                                new TradeItemSnapshot(6, completelyBlank)
                        ),
                        0L
                ),
                3_000L
        );

        TradeSummaryFormatter.TradeOverlayModel model = TradeSummaryFormatter.build(
                snapshot,
                false,
                List.of(),
                0L,
                Optional.empty(),
                false
        );

        assertEquals("ENCHANTED_DIAMOND_BLOCK", model.otherItems().get(0).displayName());
        assertEquals("Item", model.otherItems().get(1).displayName());
    }

    @Test
    void handlesNullSnapshotAndNullOptionalGracefully() {
        TradeSummaryFormatter.TradeOverlayModel model = TradeSummaryFormatter.build(
                null,
                true,
                List.of("Alert"),
                -50L,
                null,
                true
        );

        assertEquals("", model.counterpartyName());
        assertTrue(model.blacklisted());
        assertEquals(List.of("Alert"), model.swapAlerts());
        assertEquals(0L, model.acceptGuardRemainingMs());
        assertEquals("", model.budgetWarning());
        assertEquals("0", model.youPayFormatted());
        assertEquals("0", model.youReceiveFormatted());
        assertTrue(model.otherItems().isEmpty());
        assertTrue(model.hasUrgentWarning());
    }

    @Test
    void hasUrgentWarningMatchesEachUrgentConditionAndReturnsFalseForCleanOrWarningOnlyTrade() {
        TradeSummaryFormatter.InspectedTradeItem warningOnlyItem = new TradeSummaryFormatter.InspectedTradeItem(
                "Pet Skin",
                1,
                List.of(),
                List.of(new ItemFlag(ItemFlag.Severity.WARNING, "Skin", "Cosmetic skin item"))
        );
        TradeSummaryFormatter.InspectedTradeItem dangerItem = new TradeSummaryFormatter.InspectedTradeItem(
                "Soulbound Sword",
                1,
                List.of(),
                List.of(new ItemFlag(ItemFlag.Severity.DANGER, "Soulbound", "Soulbound item"))
        );

        assertFalse(new TradeSummaryFormatter.TradeOverlayModel(
                "CleanUser", false, List.of(), 0L, "", "10M", "0", List.of(warningOnlyItem)
        ).hasUrgentWarning());

        assertTrue(new TradeSummaryFormatter.TradeOverlayModel(
                "Blacklisted", true, List.of(), 0L, "", "0", "0", List.of()
        ).hasUrgentWarning());

        assertTrue(new TradeSummaryFormatter.TradeOverlayModel(
                "Swap", false, List.of("Removed: Hyperion"), 0L, "", "0", "0", List.of()
        ).hasUrgentWarning());

        assertTrue(new TradeSummaryFormatter.TradeOverlayModel(
                "Guard", false, List.of(), 1L, "", "0", "0", List.of()
        ).hasUrgentWarning());

        assertTrue(new TradeSummaryFormatter.TradeOverlayModel(
                "Budget", false, List.of(), 0L, "Budget warning", "0", "0", List.of()
        ).hasUrgentWarning());

        assertTrue(new TradeSummaryFormatter.TradeOverlayModel(
                "DangerItem", false, List.of(), 0L, "", "0", "0", List.of(dangerItem)
        ).hasUrgentWarning());
    }

    @Test
    void recordsNormalizeNullFieldsAndInvalidCounts() {
        TradeSummaryFormatter.InspectedTradeItem item = new TradeSummaryFormatter.InspectedTradeItem(
                null,
                0,
                null,
                null
        );
        assertEquals("", item.displayName());
        assertEquals(1, item.count());
        assertTrue(item.upgradeTags().isEmpty());
        assertTrue(item.flags().isEmpty());

        TradeSummaryFormatter.TradeOverlayModel model = new TradeSummaryFormatter.TradeOverlayModel(
                null,
                false,
                null,
                -100L,
                null,
                null,
                null,
                null
        );
        assertEquals("", model.counterpartyName());
        assertTrue(model.swapAlerts().isEmpty());
        assertEquals(0L, model.acceptGuardRemainingMs());
        assertEquals("", model.budgetWarning());
        assertEquals("", model.youPayFormatted());
        assertEquals("", model.youReceiveFormatted());
        assertTrue(model.otherItems().isEmpty());
    }
}
