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

import com.odba.lazyballer.core.market.LowballCalculator.ItemValuation;
import com.odba.lazyballer.core.market.LowballCalculator.OfferTier;
import com.odba.lazyballer.core.market.LowballCalculator.PriceSource;
import com.odba.lazyballer.core.market.LowballCalculator.TradeValuation;
import com.odba.lazyballer.core.market.ManipulationDetector.MarketRisk;
import com.odba.lazyballer.core.trade.SkyBlockItemData;
import com.odba.lazyballer.core.trade.TradeItemSnapshot;
import com.odba.lazyballer.core.trade.TradeMenuSnapshot;
import com.odba.lazyballer.core.trade.TradeSideSnapshot;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LowballCalculatorTest {

    @Test
    void calculatesAhTaxAcrossAllHypixelTiers() {
        assertEquals(0L, LowballCalculator.calculateAhTax(0L));
        assertEquals(0L, LowballCalculator.calculateAhTax(-500_000L));

        // < 1M: 1% listing fee only
        assertEquals(5_000L, LowballCalculator.calculateAhTax(500_000L));
        assertEquals(10_000L, LowballCalculator.calculateAhTax(999_999L));

        // 1M .. < 10M: 1% listing + 1% claim = 2%
        assertEquals(20_000L, LowballCalculator.calculateAhTax(1_000_000L));
        assertEquals(100_000L, LowballCalculator.calculateAhTax(5_000_000L));

        // 10M .. < 100M: 2% listing + 1% claim = 3%
        assertEquals(300_000L, LowballCalculator.calculateAhTax(10_000_000L));
        assertEquals(1_500_000L, LowballCalculator.calculateAhTax(50_000_000L));

        // >= 100M: 2.5% listing + 1% claim = 3.5%
        assertEquals(3_500_000L, LowballCalculator.calculateAhTax(100_000_000L));
        assertEquals(35_000_000L, LowballCalculator.calculateAhTax(1_000_000_000L));
    }

    @Test
    void estimatesLowestBinItemWithUpgradesAtSeventyPercent() {
        MarketSnapshot snapshot = new MarketSnapshot(
                Map.of(
                        "HYPERION", 1_500_000_000.0,
                        "FOURTH_MASTER_STAR", 40_000_000.0
                ),
                Map.of("HYPERION", new AuctionAverage(1_450_000_000.0, 12.0)),
                Map.of(
                        "RECOMBOBULATOR_3000", new BazaarPrice(8_200_000.0, 8_000_000.0, 500L, 500L),
                        "FUMING_POTATO_BOOK", new BazaarPrice(1_100_000.0, 1_000_000.0, 500L, 500L),
                        "THE_ART_OF_WAR", new BazaarPrice(12_500_000.0, 12_000_000.0, 200L, 200L),
                        "FIRST_MASTER_STAR", new BazaarPrice(10_500_000.0, 10_000_000.0, 100L, 100L),
                        "SECOND_MASTER_STAR", new BazaarPrice(21_000_000.0, 20_000_000.0, 100L, 100L),
                        "THIRD_MASTER_STAR", new BazaarPrice(31_000_000.0, 30_000_000.0, 100L, 100L)
                ),
                1_000L,
                false,
                "test"
        );

        // 1 recomb (8M) + 5 fumings (17-10 capped to 5 => 5M) + AoW (12M) + 4 master stars (10M+20M+30M+40M = 100M)
        // Raw upgrades = 125M * 0.70 = 87.5M
        SkyBlockItemData hyperion = SkyBlockItemData.builder()
                .displayName("§6Heroic Hyperion §6✪✪✪✪✪§c➍")
                .skyblockId("HYPERION")
                .rarityUpgrades(1)
                .hotPotatoCount(17)
                .artOfWarCount(1)
                .upgradeLevel(9)
                .build();

        ItemValuation valuation = LowballCalculator.estimateItemValue(hyperion, snapshot);

        assertEquals("Heroic Hyperion ✪✪✪✪✪➍", valuation.displayName());
        assertEquals(1, valuation.count());
        assertEquals(1_500_000_000L, valuation.baseValue());
        assertEquals(87_500_000L, valuation.upgradeValue());
        assertEquals(1_587_500_000L, valuation.totalValue());
        assertEquals(PriceSource.LOWEST_BIN, valuation.source());
        assertEquals(MarketRisk.CLEAN, valuation.risk().risk());
    }

    @Test
    void estimatesWitherScrollsOnBladeAtSeventyPercentAndDeduplicates() {
        MarketSnapshot snapshot = new MarketSnapshot(
                Map.of(
                        "HYPERION", 1_000_000_000.0,
                        "SHADOW_WARP_SCROLL", 100_000_000.0,
                        "FALLBACK_ITEM", 10_000_000.0
                ),
                Map.of(),
                Map.of(
                        "IMPLOSION_SCROLL", new BazaarPrice(210_000_000.0, 200_000_000.0, 50L, 50L),
                        "WITHER_SHIELD_SCROLL", new BazaarPrice(155_000_000.0, 150_000_000.0, 50L, 50L)
                ),
                1_000L,
                false,
                "test"
        );

        SkyBlockItemData scrolledHype = SkyBlockItemData.builder()
                .displayName("§6Heroic Hyperion")
                .skyblockId("HYPERION")
                .abilityScrolls(List.of("implosion", "IMPLOSION", "WITHER_SHIELD_SCROLL", "SHADOW_WARP", "   "))
                .build();

        // 200M (Bazaar IMPLOSION_SCROLL) + 150M (Bazaar WITHER_SHIELD_SCROLL) + 100M (LBIN SHADOW_WARP_SCROLL) = 450M
        // 450M * 0.70 = 315M
        ItemValuation valuation = LowballCalculator.estimateItemValue(scrolledHype, snapshot);
        assertEquals(1_000_000_000L, valuation.baseValue());
        assertEquals(315_000_000L, valuation.upgradeValue());
        assertEquals(1_315_000_000L, valuation.totalValue());

        // Fallback resolution: *_SCROLL -> stripped ID when *_SCROLL is missing
        SkyBlockItemData fallbackScroll = SkyBlockItemData.builder()
                .displayName("§6Heroic Hyperion")
                .skyblockId("HYPERION")
                .abilityScrolls(List.of("FALLBACK_ITEM_SCROLL"))
                .build();
        ItemValuation fallbackVal = LowballCalculator.estimateItemValue(fallbackScroll, snapshot);
        assertEquals(7_000_000L, fallbackVal.upgradeValue());
    }

    @Test
    void resolvesPetKeyWithRarityAndDefaultsMissingTierToLegendary() {
        MarketSnapshot snapshot = new MarketSnapshot(
                Map.of(
                        "GOLDEN_DRAGON;4", 600_000_000.0,
                        "ENDER_DRAGON;3", 350_000_000.0
                ),
                Map.of("GOLDEN_DRAGON;4", new AuctionAverage(400_000_000.0, 6.0)),
                Map.of(),
                1_000L,
                false,
                "test"
        );

        SkyBlockItemData gdragMissingTier = SkyBlockItemData.builder()
                .displayName("§7[Lvl 200] §6Golden Dragon")
                .skyblockId("PET")
                .petInfoJson("{\"type\":\"GOLDEN_DRAGON\",\"exp\":210000000}")
                .build();
        ItemValuation gdragVal = LowballCalculator.estimateItemValue(gdragMissingTier, snapshot);
        assertEquals(600_000_000L, gdragVal.baseValue());
        assertEquals(PriceSource.LOWEST_BIN, gdragVal.source());
        assertEquals(MarketRisk.LIKELY_MANIPULATED, gdragVal.risk().risk());

        SkyBlockItemData epicEdrag = SkyBlockItemData.builder()
                .displayName("§7[Lvl 100] §5Ender Dragon")
                .skyblockId("PET")
                .petInfoJson("{\"type\":\"ender_dragon\",\"tier\":\"EPIC\"}")
                .build();
        ItemValuation edragVal = LowballCalculator.estimateItemValue(epicEdrag, snapshot);
        assertEquals(350_000_000L, edragVal.baseValue());
        assertEquals(PriceSource.LOWEST_BIN, edragVal.source());
    }

    @Test
    void resolvesHySkyPetKeysByLevelAndFallsBackToMoulberry() {
        // Level >= 180 prefers LVL_200 -> LVL_100 -> LVL_1 -> Moulberry TYPE;ORDINAL
        SkyBlockItemData lvl200Gdrag = SkyBlockItemData.builder()
                .displayName("§7[Lvl 200] §6Golden Dragon")
                .skyblockId("PET")
                .petInfoJson("{\"type\":\"GOLDEN_DRAGON\",\"exp\":210000000}")
                .build();
        MarketSnapshot fullHySkySnapshot = new MarketSnapshot(
                Map.of(
                        "LVL_200_LEGENDARY_GOLDEN_DRAGON", 1_200_000_000.0,
                        "LVL_100_LEGENDARY_GOLDEN_DRAGON", 650_000_000.0,
                        "LVL_1_LEGENDARY_GOLDEN_DRAGON", 550_000_000.0,
                        "GOLDEN_DRAGON;4", 500_000_000.0
                ),
                Map.of("LVL_200_LEGENDARY_GOLDEN_DRAGON", new AuctionAverage(1_150_000_000.0, 8.0)),
                Map.of(),
                1_000L,
                false,
                "hysky"
        );
        ItemValuation lvl200Val = LowballCalculator.estimateItemValue(lvl200Gdrag, fullHySkySnapshot);
        assertEquals(1_200_000_000L, lvl200Val.baseValue());
        assertEquals(PriceSource.LOWEST_BIN, lvl200Val.source());
        assertEquals(MarketRisk.CLEAN, lvl200Val.risk().risk());

        // Level 100 (>= 80) prefers LVL_100 over LVL_200 and falls back to LVL_1
        SkyBlockItemData lvl100Edrag = SkyBlockItemData.builder()
                .displayName("§7[Lvl 100] §6Ender Dragon")
                .skyblockId("PET")
                .petInfoJson("{\"type\":\"ender_dragon\",\"tier\":\"LEGENDARY\"}")
                .build();
        MarketSnapshot lvl100Snapshot = new MarketSnapshot(
                Map.of(
                        "LVL_200_LEGENDARY_ENDER_DRAGON", 999_000_000.0,
                        "LVL_100_LEGENDARY_ENDER_DRAGON", 700_000_000.0,
                        "LVL_1_LEGENDARY_ENDER_DRAGON", 500_000_000.0,
                        "ENDER_DRAGON;4", 450_000_000.0
                ),
                Map.of(),
                Map.of(),
                1_000L,
                false,
                "hysky"
        );
        ItemValuation lvl100Val = LowballCalculator.estimateItemValue(lvl100Edrag, lvl100Snapshot);
        assertEquals(700_000_000L, lvl100Val.baseValue());

        // Level < 80 prefers LVL_1 over LVL_100 and LVL_200
        SkyBlockItemData lvl1Gdrag = SkyBlockItemData.builder()
                .displayName("§7[Lvl 1] §6Golden Dragon")
                .skyblockId("PET")
                .petInfoJson("{\"type\":\"GOLDEN_DRAGON\",\"tier\":\"LEGENDARY\"}")
                .build();
        ItemValuation lvl1Val = LowballCalculator.estimateItemValue(lvl1Gdrag, fullHySkySnapshot);
        assertEquals(550_000_000L, lvl1Val.baseValue());

        // Falls back to auctionAverages when lowestBins has no matching HySky key
        MarketSnapshot avgOnlyHySkySnapshot = new MarketSnapshot(
                Map.of(),
                Map.of("LVL_100_LEGENDARY_ENDER_DRAGON", new AuctionAverage(680_000_000.0, 5.0)),
                Map.of(),
                1_000L,
                false,
                "hysky-avg"
        );
        ItemValuation lvl100AvgVal = LowballCalculator.estimateItemValue(lvl100Edrag, avgOnlyHySkySnapshot);
        assertEquals(680_000_000L, lvl100AvgVal.baseValue());
        assertEquals(PriceSource.LOWEST_BIN, lvl100AvgVal.source());

        // Missing LVL_* keys falls back cleanly to Moulberry TYPE;ORDINAL
        MarketSnapshot moulberryOnlySnapshot = new MarketSnapshot(
                Map.of("GOLDEN_DRAGON;4", 500_000_000.0),
                Map.of(),
                Map.of(),
                1_000L,
                false,
                "moulberry"
        );
        ItemValuation moulberryFallbackVal = LowballCalculator.estimateItemValue(lvl1Gdrag, moulberryOnlySnapshot);
        assertEquals(500_000_000L, moulberryFallbackVal.baseValue());
    }

    @Test
    void estimatesBazaarCommodityTimesStackCountWithCleanRisk() {
        MarketSnapshot snapshot = new MarketSnapshot(
                Map.of("ENCHANTED_DIAMOND_BLOCK", 999_999.0),
                Map.of("ENCHANTED_DIAMOND_BLOCK", new AuctionAverage(100_000.0, 1.0)),
                Map.of("ENCHANTED_DIAMOND_BLOCK", new BazaarPrice(215_000.0, 200_000.0, 10_000L, 9_000L)),
                1_000L,
                false,
                "test"
        );

        SkyBlockItemData stack = SkyBlockItemData.builder()
                .displayName("§9Enchanted Diamond Block")
                .skyblockId("ENCHANTED_DIAMOND_BLOCK")
                .count(16)
                .build();

        ItemValuation valuation = LowballCalculator.estimateItemValue(stack, snapshot);

        assertEquals(16, valuation.count());
        assertEquals(3_200_000L, valuation.baseValue());
        assertEquals(0L, valuation.upgradeValue());
        assertEquals(3_200_000L, valuation.totalValue());
        assertEquals(PriceSource.BAZAAR, valuation.source());
        assertEquals(MarketRisk.CLEAN, valuation.risk().risk());
        assertFalse(valuation.risk().isRisky());
    }

    @Test
    void fallsBackToAveragePriceUnknownItemAndEmptySnapshot() {
        MarketSnapshot snapshot = new MarketSnapshot(
                Map.of(),
                Map.of("NECRON_HANDLE", new AuctionAverage(800_000_000.0, 10.0)),
                Map.of(),
                1_000L,
                false,
                "test"
        );

        SkyBlockItemData handle = SkyBlockItemData.builder()
                .skyblockId("NECRON_HANDLE")
                .build();
        ItemValuation avgFallback = LowballCalculator.estimateItemValue(handle, snapshot);
        assertEquals("NECRON_HANDLE", avgFallback.displayName());
        assertEquals(800_000_000L, avgFallback.baseValue());
        assertEquals(PriceSource.LOWEST_BIN, avgFallback.source());

        SkyBlockItemData unknown = SkyBlockItemData.builder().build();
        ItemValuation unknownVal = LowballCalculator.estimateItemValue(unknown, snapshot);
        assertEquals("Item", unknownVal.displayName());
        assertEquals(0L, unknownVal.totalValue());
        assertEquals(PriceSource.UNKNOWN, unknownVal.source());
        assertEquals(MarketRisk.CLEAN, unknownVal.risk().risk());

        ItemValuation nullSnapshotVal = LowballCalculator.estimateItemValue(handle, null);
        assertEquals(0L, nullSnapshotVal.totalValue());
        assertEquals(PriceSource.UNKNOWN, nullSnapshotVal.source());

        ItemValuation nullItemVal = LowballCalculator.estimateItemValue(null, snapshot);
        assertEquals(0L, nullItemVal.totalValue());
        assertEquals(PriceSource.UNKNOWN, nullItemVal.source());
    }

    @Test
    void calculatesTradeOfferTiersWithTaxAppliedOnlyToItems() {
        MarketSnapshot snapshot = new MarketSnapshot(
                Map.of("GIANT_SWORD", 100_000_000.0),
                Map.of("GIANT_SWORD", new AuctionAverage(100_000_000.0, 15.0)),
                Map.of(),
                1_000L,
                true,
                "stale-cache"
        );

        SkyBlockItemData giantSword = SkyBlockItemData.builder()
                .displayName("§6Giant's Sword")
                .skyblockId("GIANT_SWORD")
                .build();
        TradeMenuSnapshot trade = new TradeMenuSnapshot(
                "Seller",
                new TradeSideSnapshot(List.of(), 0L),
                new TradeSideSnapshot(List.of(new TradeItemSnapshot(30, giantSword)), 10_000_000L),
                2_000L
        );

        // Item value = 100M, AH tax = 3.5% of 100M = 3.5M, otherCoins = 10M (no tax on coins)
        // Net after tax = (100M - 3.5M) + 10M = 106.5M
        TradeValuation valuation = LowballCalculator.calculateTradeOffer(trade, snapshot, List.of(20, 10, 15, 10));

        assertTrue(valuation.dataStale());
        assertEquals(100_000_000L, valuation.totalItemValue());
        assertEquals(10_000_000L, valuation.otherCoins());
        assertEquals(110_000_000L, valuation.totalValue());
        assertEquals(3_500_000L, valuation.ahTax());
        assertEquals(106_500_000L, valuation.netAfterTax());
        assertEquals(1, valuation.items().size());
        assertEquals(3, valuation.offers().size());

        OfferTier tenPercent = valuation.offers().get(0);
        assertEquals(10, tenPercent.marginPercent());
        assertEquals(95_850_000L, tenPercent.offerCoins());
        assertEquals(10_650_000L, tenPercent.expectedProfitCoins());
        assertEquals("95.85M", tenPercent.formattedOffer());
        assertEquals("I can do 95.85M for that", tenPercent.chatDraft());

        OfferTier fifteenPercent = valuation.offers().get(1);
        assertEquals(15, fifteenPercent.marginPercent());
        assertEquals(90_525_000L, fifteenPercent.offerCoins());
        assertEquals(15_975_000L, fifteenPercent.expectedProfitCoins());
        assertEquals("90.53M", fifteenPercent.formattedOffer());
        assertEquals("I can do 90.53M for that", fifteenPercent.chatDraft());

        OfferTier twentyPercent = valuation.offers().get(2);
        assertEquals(20, twentyPercent.marginPercent());
        assertEquals(85_200_000L, twentyPercent.offerCoins());
        assertEquals(21_300_000L, twentyPercent.expectedProfitCoins());
        assertEquals("85.2M", twentyPercent.formattedOffer());
        assertEquals("I can do 85.2M for that", twentyPercent.chatDraft());
    }

    @Test
    void handlesEmptyTradeAndNormalizesOutOfRangeMargins() {
        MarketSnapshot snapshot = new MarketSnapshot(
                Map.of("ASPECT_OF_THE_VOID", 10_000_000.0),
                Map.of(),
                Map.of(),
                1_000L,
                false,
                "live"
        );

        TradeValuation nullTrade = LowballCalculator.calculateTradeOffer(null, snapshot, null);
        assertEquals(0L, nullTrade.totalValue());
        assertEquals(0L, nullTrade.netAfterTax());
        assertTrue(nullTrade.items().isEmpty());
        assertTrue(nullTrade.offers().isEmpty());
        assertFalse(nullTrade.dataStale());

        TradeMenuSnapshot smallTrade = new TradeMenuSnapshot(
                "Seller",
                new TradeSideSnapshot(List.of(), 0L),
                new TradeSideSnapshot(
                        List.of(new TradeItemSnapshot(30, SkyBlockItemData.builder().skyblockId("ASPECT_OF_THE_VOID").build())),
                        0L
                ),
                2_000L
        );

        TradeValuation clamped = LowballCalculator.calculateTradeOffer(smallTrade, snapshot, List.of(-5, 99));
        assertEquals(2, clamped.offers().size());
        assertEquals(1, clamped.offers().get(0).marginPercent());
        assertEquals(75, clamped.offers().get(1).marginPercent());

        TradeValuation defaultMargins = LowballCalculator.calculateTradeOffer(smallTrade, snapshot, List.of());
        assertEquals(List.of(10, 15, 20), defaultMargins.offers().stream().map(OfferTier::marginPercent).toList());
    }
}
