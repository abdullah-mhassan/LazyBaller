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
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeSwapMonitorTest {

    private static TradeMenuSnapshot snapshot(
            String counterparty,
            long timestampMillis,
            List<TradeItemSnapshot> otherItems,
            long otherCoins
    ) {
        return new TradeMenuSnapshot(
                counterparty,
                new TradeSideSnapshot(List.of(), 0L),
                new TradeSideSnapshot(otherItems, otherCoins),
                timestampMillis
        );
    }

    private static SkyBlockItemData hyperionWithScrolls(List<String> scrolls) {
        return SkyBlockItemData.builder()
                .displayName("§dHeroic Hyperion §6✪✪✪✪✪")
                .vanillaItemId("minecraft:iron_sword")
                .skyblockId("HYPERION")
                .abilityScrolls(scrolls)
                .rarityUpgrades(1)
                .upgradeLevel(5)
                .hotPotatoCount(15)
                .artOfWarCount(1)
                .enchantments(Map.of("ultimate_wise", 5))
                .gemstones(Map.of("SAPPHIRE_0", "PERFECT"))
                .build();
    }

    @Test
    void firstSnapshotProducesNoAlertsAndNoClickGuard() {
        TradeSwapMonitor monitor = new TradeSwapMonitor();
        TradeMenuSnapshot first = snapshot(
                "Seller",
                1_000L,
                List.of(new TradeItemSnapshot(5, hyperionWithScrolls(List.of("IMPLOSION", "SHADOW_WARP", "WITHER_SHIELD")))),
                50_000_000L
        );

        TradeSwapMonitor.TradeUpdateResult result = monitor.update(first);

        assertTrue(result.changes().isEmpty());
        assertFalse(result.criticalAlert());
        assertFalse(result.guardTriggered());
        assertFalse(monitor.isAcceptGuarded(1_000L));
        assertEquals(0L, monitor.remainingGuardMillis(1_000L));
        assertTrue(monitor.activeAlerts(1_000L).isEmpty());
    }

    @Test
    void nullSnapshotReturnsEmptyNonCriticalResult() {
        TradeSwapMonitor monitor = new TradeSwapMonitor();
        TradeSwapMonitor.TradeUpdateResult result = monitor.update(null);

        assertTrue(result.changes().isEmpty());
        assertFalse(result.criticalAlert());
        assertFalse(result.guardTriggered());
    }

    @Test
    void itemReplacementTriggersCriticalAlertAndDefault2000msGuard() {
        TradeSwapMonitor monitor = new TradeSwapMonitor();
        SkyBlockItemData hyperion = SkyBlockItemData.builder()
                .displayName("§dHyperion")
                .vanillaItemId("minecraft:iron_sword")
                .skyblockId("HYPERION")
                .build();
        SkyBlockItemData ironSword = SkyBlockItemData.builder()
                .displayName("§fIron Sword")
                .vanillaItemId("minecraft:iron_sword")
                .skyblockId("IRON_SWORD")
                .build();

        monitor.update(snapshot("Scammer", 10_000L, List.of(new TradeItemSnapshot(5, hyperion)), 0L));
        TradeSwapMonitor.TradeUpdateResult result = monitor.update(
                snapshot("Scammer", 10_500L, List.of(new TradeItemSnapshot(5, ironSword)), 0L)
        );

        assertTrue(result.criticalAlert());
        assertTrue(result.guardTriggered());
        assertEquals(1, result.changes().size());
        TradeSwapMonitor.TradeChange change = result.changes().get(0);
        assertEquals(TradeSwapMonitor.ChangeType.ITEM_REPLACED, change.type());
        assertEquals(5, change.slot());
        assertEquals("Replaced: Hyperion -> Iron Sword", change.summary());

        assertTrue(monitor.isAcceptGuarded(10_500L));
        assertEquals(TradeSwapMonitor.DEFAULT_GUARD_DURATION_MS, monitor.remainingGuardMillis(10_500L));
        assertEquals(List.of("Replaced: Hyperion -> Iron Sword"), monitor.activeAlerts(10_500L));
    }

    @Test
    void sneakyIdenticalNameScrollOrPetNbtSwapTriggersItemReplaced() {
        TradeSwapMonitor monitor = new TradeSwapMonitor();
        SkyBlockItemData threeScrollHype = hyperionWithScrolls(List.of("IMPLOSION", "SHADOW_WARP", "WITHER_SHIELD"));
        SkyBlockItemData zeroScrollHype = hyperionWithScrolls(List.of());

        monitor.update(snapshot("Scammer", 1_000L, List.of(new TradeItemSnapshot(5, threeScrollHype)), 0L));
        TradeSwapMonitor.TradeUpdateResult scrollSwap = monitor.update(
                snapshot("Scammer", 2_000L, List.of(new TradeItemSnapshot(5, zeroScrollHype)), 0L)
        );

        assertTrue(scrollSwap.criticalAlert());
        assertTrue(scrollSwap.guardTriggered());
        assertEquals(TradeSwapMonitor.ChangeType.ITEM_REPLACED, scrollSwap.changes().get(0).type());

        monitor.reset();
        SkyBlockItemData lvl200Gdrag = SkyBlockItemData.builder()
                .displayName("§7[Lvl 200] §6Golden Dragon")
                .vanillaItemId("minecraft:player_head")
                .skyblockId("GOLDEN_DRAGON")
                .petInfoJson("{\"type\":\"GOLDEN_DRAGON\",\"exp\":210000000}")
                .build();
        SkyBlockItemData lvl1GdragSameName = SkyBlockItemData.builder()
                .displayName("§7[Lvl 200] §6Golden Dragon")
                .vanillaItemId("minecraft:player_head")
                .skyblockId("GOLDEN_DRAGON")
                .petInfoJson("{\"type\":\"GOLDEN_DRAGON\",\"exp\":0}")
                .build();

        monitor.update(snapshot("Scammer", 3_000L, List.of(new TradeItemSnapshot(6, lvl200Gdrag)), 0L));
        TradeSwapMonitor.TradeUpdateResult petSwap = monitor.update(
                snapshot("Scammer", 4_000L, List.of(new TradeItemSnapshot(6, lvl1GdragSameName)), 0L)
        );

        assertTrue(petSwap.criticalAlert());
        assertTrue(petSwap.guardTriggered());
        assertEquals(TradeSwapMonitor.ChangeType.ITEM_REPLACED, petSwap.changes().get(0).type());
    }

    @Test
    void itemRemovalTriggersItemRemovedAndGuard() {
        TradeSwapMonitor monitor = new TradeSwapMonitor();
        SkyBlockItemData cookie = SkyBlockItemData.builder()
                .displayName("§6Booster Cookie")
                .skyblockId("BOOSTER_COOKIE")
                .build();

        monitor.update(snapshot("Trader", 1_000L, List.of(new TradeItemSnapshot(7, cookie)), 0L));
        TradeSwapMonitor.TradeUpdateResult result = monitor.update(
                snapshot("Trader", 1_200L, List.of(), 0L)
        );

        assertTrue(result.criticalAlert());
        assertTrue(result.guardTriggered());
        assertEquals(1, result.changes().size());
        assertEquals(TradeSwapMonitor.ChangeType.ITEM_REMOVED, result.changes().get(0).type());
        assertEquals(7, result.changes().get(0).slot());
        assertEquals("Removed: Booster Cookie", result.changes().get(0).summary());
        assertTrue(monitor.isAcceptGuarded(1_200L));
    }

    @Test
    void itemCountReductionTriggersItemCountReducedAndGuard() {
        TradeSwapMonitor monitor = new TradeSwapMonitor();
        SkyBlockItemData stack64 = SkyBlockItemData.builder()
                .displayName("§5Summoning Eye")
                .skyblockId("SUMMONING_EYE")
                .count(16)
                .build();
        SkyBlockItemData stack1 = SkyBlockItemData.builder()
                .displayName("§5Summoning Eye")
                .skyblockId("SUMMONING_EYE")
                .count(1)
                .build();

        monitor.update(snapshot("Trader", 1_000L, List.of(new TradeItemSnapshot(5, stack64)), 0L));
        TradeSwapMonitor.TradeUpdateResult result = monitor.update(
                snapshot("Trader", 1_500L, List.of(new TradeItemSnapshot(5, stack1)), 0L)
        );

        assertTrue(result.criticalAlert());
        assertTrue(result.guardTriggered());
        assertEquals(1, result.changes().size());
        assertEquals(TradeSwapMonitor.ChangeType.ITEM_COUNT_REDUCED, result.changes().get(0).type());
        assertEquals(5, result.changes().get(0).slot());
        assertEquals("Count: Summoning Eye (16x -> 1x)", result.changes().get(0).summary());
        assertTrue(monitor.isAcceptGuarded(1_500L));
    }

    @Test
    void coinReductionTriggersCoinsReducedAndGuard() {
        TradeSwapMonitor monitor = new TradeSwapMonitor();

        monitor.update(snapshot("Trader", 1_000L, List.of(), 50_000_000L));
        TradeSwapMonitor.TradeUpdateResult result = monitor.update(
                snapshot("Trader", 2_000L, List.of(), 5_000_000L)
        );

        assertTrue(result.criticalAlert());
        assertTrue(result.guardTriggered());
        assertEquals(1, result.changes().size());
        TradeSwapMonitor.TradeChange change = result.changes().get(0);
        assertEquals(TradeSwapMonitor.ChangeType.COINS_REDUCED, change.type());
        assertEquals(-1, change.slot());
        assertEquals("Coins: 50M -> 5M", change.summary());
        assertTrue(monitor.isAcceptGuarded(2_000L));
    }

    @Test
    void coinIncreaseFromPositiveTriggersNonCriticalCoinsChangedWithoutGuard() {
        TradeSwapMonitor monitor = new TradeSwapMonitor();

        monitor.update(snapshot("Trader", 1_000L, List.of(), 5_000_000L));
        TradeSwapMonitor.TradeUpdateResult result = monitor.update(
                snapshot("Trader", 2_000L, List.of(), 50_000_000L)
        );

        assertFalse(result.criticalAlert());
        assertFalse(result.guardTriggered());
        assertEquals(1, result.changes().size());
        TradeSwapMonitor.TradeChange change = result.changes().get(0);
        assertEquals(TradeSwapMonitor.ChangeType.COINS_CHANGED, change.type());
        assertEquals(-1, change.slot());
        assertEquals("Coins: 5M -> 50M", change.summary());
        assertFalse(monitor.isAcceptGuarded(2_000L));
        assertTrue(monitor.activeAlerts(2_000L).isEmpty());
    }

    @Test
    void coinIncreaseFromZeroProducesNoChanges() {
        TradeSwapMonitor monitor = new TradeSwapMonitor();

        monitor.update(snapshot("Trader", 1_000L, List.of(), 0L));
        TradeSwapMonitor.TradeUpdateResult result = monitor.update(
                snapshot("Trader", 2_000L, List.of(), 50_000_000L)
        );

        assertFalse(result.criticalAlert());
        assertFalse(result.guardTriggered());
        assertTrue(result.changes().isEmpty());
    }

    @Test
    void guardAndActiveAlertsExpireAfterConfiguredDurations() {
        TradeSwapMonitor monitor = new TradeSwapMonitor(2_000L, 6_000L);
        SkyBlockItemData cookie = SkyBlockItemData.builder()
                .displayName("§6Booster Cookie")
                .skyblockId("BOOSTER_COOKIE")
                .build();

        monitor.update(snapshot("Trader", 10_000L, List.of(new TradeItemSnapshot(5, cookie)), 0L));
        monitor.update(snapshot("Trader", 10_500L, List.of(), 0L));

        assertTrue(monitor.isAcceptGuarded(12_499L));
        assertEquals(1L, monitor.remainingGuardMillis(12_499L));
        assertFalse(monitor.isAcceptGuarded(12_500L));
        assertEquals(0L, monitor.remainingGuardMillis(12_500L));

        assertEquals(List.of("Removed: Booster Cookie"), monitor.activeAlerts(16_499L));
        assertTrue(monitor.activeAlerts(16_500L).isEmpty());
    }

    @Test
    void counterpartySwitchAndResetClearPreviousStateAndGuard() {
        TradeSwapMonitor monitor = new TradeSwapMonitor();

        monitor.update(snapshot("Alice", 1_000L, List.of(), 50_000_000L));
        monitor.update(snapshot("alice", 1_500L, List.of(), 5_000_000L));
        assertTrue(monitor.isAcceptGuarded(1_500L));
        assertFalse(monitor.activeAlerts(1_500L).isEmpty());

        TradeSwapMonitor.TradeUpdateResult switched = monitor.update(
                snapshot("Bob", 1_600L, List.of(), 1_000_000L)
        );
        assertFalse(switched.criticalAlert());
        assertFalse(switched.guardTriggered());
        assertTrue(switched.changes().isEmpty());
        assertFalse(monitor.isAcceptGuarded(1_600L));
        assertTrue(monitor.activeAlerts(1_600L).isEmpty());

        monitor.update(snapshot("Bob", 1_700L, List.of(), 500_000L));
        assertTrue(monitor.isAcceptGuarded(1_700L));
        monitor.reset();
        assertFalse(monitor.isAcceptGuarded(1_700L));
        assertEquals(0L, monitor.remainingGuardMillis(1_700L));
        assertTrue(monitor.activeAlerts(1_700L).isEmpty());
    }

    @Test
    void zeroGuardDurationAndDefensiveResultCopyWorkCleanly() {
        TradeSwapMonitor monitor = new TradeSwapMonitor(-100L, -50L);
        monitor.update(snapshot("Trader", 1_000L, List.of(), 10_000_000L));
        TradeSwapMonitor.TradeUpdateResult result = monitor.update(
                snapshot("Trader", 1_500L, List.of(), 1_000_000L)
        );

        assertTrue(result.criticalAlert());
        assertFalse(result.guardTriggered());
        assertFalse(monitor.isAcceptGuarded(1_500L));
        assertTrue(monitor.activeAlerts(1_500L).isEmpty());

        TradeSwapMonitor.TradeUpdateResult nullChanges = new TradeSwapMonitor.TradeUpdateResult(null, false, false);
        assertTrue(nullChanges.changes().isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> result.changes().add(null));
    }

    @Test
    void changesAreOrderedByAscendingSlotThenCoins() {
        TradeSwapMonitor monitor = new TradeSwapMonitor();
        SkyBlockItemData itemA = SkyBlockItemData.builder().displayName("Item A").skyblockId("A").build();
        SkyBlockItemData itemB = SkyBlockItemData.builder().displayName("Item B").skyblockId("B").build();

        monitor.update(snapshot(
                "Trader",
                1_000L,
                List.of(new TradeItemSnapshot(14, itemB), new TradeItemSnapshot(5, itemA)),
                10_000_000L
        ));
        TradeSwapMonitor.TradeUpdateResult result = monitor.update(
                snapshot("Trader", 2_000L, List.of(), 1_000_000L)
        );

        assertEquals(3, result.changes().size());
        assertEquals(5, result.changes().get(0).slot());
        assertEquals(14, result.changes().get(1).slot());
        assertEquals(-1, result.changes().get(2).slot());
        assertEquals(TradeSwapMonitor.ChangeType.COINS_REDUCED, result.changes().get(2).type());
    }

    @Test
    void swappingFullContainerForEmptyContainerTriggersItemReplacedAndGuard() {
        TradeSwapMonitor monitor = new TradeSwapMonitor();
        SkyBlockItemData fullCakeBag = SkyBlockItemData.builder()
                .displayName("§dNew Year Cake Bag")
                .vanillaItemId("minecraft:player_head")
                .skyblockId("NEW_YEAR_CAKE_BAG")
                .containerEmpty(false)
                .loreLines(List.of("§7Cakes: §a54/54"))
                .build();
        SkyBlockItemData emptyCakeBag = SkyBlockItemData.builder()
                .displayName("§dNew Year Cake Bag")
                .vanillaItemId("minecraft:player_head")
                .skyblockId("NEW_YEAR_CAKE_BAG")
                .containerEmpty(true)
                .loreLines(List.of("§7Cakes: §e0/54"))
                .build();

        monitor.update(snapshot("Scammer", 1_000L, List.of(new TradeItemSnapshot(5, fullCakeBag)), 0L));
        TradeSwapMonitor.TradeUpdateResult result = monitor.update(
                snapshot("Scammer", 2_000L, List.of(new TradeItemSnapshot(5, emptyCakeBag)), 0L)
        );

        assertTrue(result.criticalAlert());
        assertTrue(result.guardTriggered());
        assertEquals(1, result.changes().size());
        assertEquals(TradeSwapMonitor.ChangeType.ITEM_REPLACED, result.changes().get(0).type());
        assertTrue(monitor.isAcceptGuarded(2_000L));
    }

    @Test
    void swappingForSoulboundRunedUnauctionableOrDifferentLoreTriggersItemReplaced() {
        TradeSwapMonitor monitor = new TradeSwapMonitor();
        SkyBlockItemData cleanHyperion = SkyBlockItemData.builder()
                .displayName("§dHyperion")
                .skyblockId("HYPERION")
                .loreLines(List.of("§7Damage: +260"))
                .build();
        SkyBlockItemData soulboundHyperion = SkyBlockItemData.builder()
                .displayName("§dHyperion")
                .skyblockId("HYPERION")
                .soulbound(true)
                .loreLines(List.of("§7Damage: +260"))
                .build();

        monitor.update(snapshot("Scammer", 1_000L, List.of(new TradeItemSnapshot(5, cleanHyperion)), 0L));
        TradeSwapMonitor.TradeUpdateResult soulboundResult = monitor.update(
                snapshot("Scammer", 2_000L, List.of(new TradeItemSnapshot(5, soulboundHyperion)), 0L)
        );
        assertTrue(soulboundResult.criticalAlert());
        assertTrue(soulboundResult.guardTriggered());
        assertEquals(TradeSwapMonitor.ChangeType.ITEM_REPLACED, soulboundResult.changes().get(0).type());
        assertTrue(monitor.isAcceptGuarded(2_000L));

        monitor.reset();
        SkyBlockItemData originalLore = SkyBlockItemData.builder()
                .displayName("§6Terminator")
                .skyblockId("TERMINATOR")
                .loreLines(List.of("§7Line 1", "§7Line 2"))
                .build();
        SkyBlockItemData differentLore = SkyBlockItemData.builder()
                .displayName("§6Terminator")
                .skyblockId("TERMINATOR")
                .loreLines(List.of("§7Line 1", "§cDifferent Line 2"))
                .build();

        monitor.update(snapshot("Scammer", 3_000L, List.of(new TradeItemSnapshot(6, originalLore)), 0L));
        TradeSwapMonitor.TradeUpdateResult loreResult = monitor.update(
                snapshot("Scammer", 4_000L, List.of(new TradeItemSnapshot(6, differentLore)), 0L)
        );
        assertTrue(loreResult.criticalAlert());
        assertTrue(loreResult.guardTriggered());
        assertEquals(TradeSwapMonitor.ChangeType.ITEM_REPLACED, loreResult.changes().get(0).type());
        assertTrue(monitor.isAcceptGuarded(4_000L));

        monitor.reset();
        SkyBlockItemData noExtraFlags = SkyBlockItemData.builder()
                .displayName("§6Armor")
                .skyblockId("NECRON_CHESTPLATE")
                .build();
        SkyBlockItemData runedCoopUnauctionable = SkyBlockItemData.builder()
                .displayName("§6Armor")
                .skyblockId("NECRON_CHESTPLATE")
                .hasRunes(true)
                .coopSoulbound(true)
                .unauctionable(true)
                .build();
        monitor.update(snapshot("Scammer", 5_000L, List.of(new TradeItemSnapshot(7, noExtraFlags)), 0L));
        TradeSwapMonitor.TradeUpdateResult flagResult = monitor.update(
                snapshot("Scammer", 6_000L, List.of(new TradeItemSnapshot(7, runedCoopUnauctionable)), 0L)
        );
        assertTrue(flagResult.criticalAlert());
        assertEquals(TradeSwapMonitor.ChangeType.ITEM_REPLACED, flagResult.changes().get(0).type());
    }

    @Test
    void formattingOnlyLoreDifferenceDoesNotTriggerSwapAlert() {
        TradeSwapMonitor monitor = new TradeSwapMonitor();
        SkyBlockItemData itemA = SkyBlockItemData.builder()
                .displayName("§dHyperion")
                .skyblockId("HYPERION")
                .loreLines(List.of("§7Damage: §c+260"))
                .build();
        SkyBlockItemData itemB = SkyBlockItemData.builder()
                .displayName("§dHyperion")
                .skyblockId("HYPERION")
                .loreLines(List.of("  §7Damage: §a+260  "))
                .build();

        monitor.update(snapshot("Trader", 1_000L, List.of(new TradeItemSnapshot(5, itemA)), 0L));
        TradeSwapMonitor.TradeUpdateResult result = monitor.update(
                snapshot("Trader", 2_000L, List.of(new TradeItemSnapshot(5, itemB)), 0L)
        );

        assertFalse(result.criticalAlert());
        assertFalse(result.guardTriggered());
        assertTrue(result.changes().isEmpty());
    }
}
