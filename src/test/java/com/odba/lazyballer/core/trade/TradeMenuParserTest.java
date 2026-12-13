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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeMenuParserTest {

    @ParameterizedTest
    @CsvSource({
            "'You                  Steve', Steve",
            "'§8You        §aNotch_123', Notch_123",
            "'  You  A  ', A",
            "'You   Player_123456789', Player_123456789"
    })
    void parseCounterpartyNameExtractsValidPlayerNames(String rawTitle, String expectedName) {
        assertEquals(Optional.of(expectedName), TradeMenuParser.parseCounterpartyName(rawTitle));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "   ",
            "You Steve",
            "Trade Menu",
            "Chest",
            "You  TooLongUsername17",
            "You  Bad-Name",
            "Other  Steve"
    })
    void parseCounterpartyNameRejectsNonTradeTitles(String rawTitle) {
        assertEquals(Optional.empty(), TradeMenuParser.parseCounterpartyName(rawTitle));
    }

    @Test
    void identifiesSelfAndOtherTradeSlotsCorrectly() {
        for (int row = 0; row < 4; row++) {
            int base = row * 9;
            for (int col = 0; col < 4; col++) {
                assertTrue(TradeMenuParser.isSelfTradeSlot(base + col));
                assertFalse(TradeMenuParser.isOtherTradeSlot(base + col));
            }
            assertFalse(TradeMenuParser.isSelfTradeSlot(base + 4));
            assertFalse(TradeMenuParser.isOtherTradeSlot(base + 4));
            for (int col = 5; col < 9; col++) {
                assertFalse(TradeMenuParser.isSelfTradeSlot(base + col));
                assertTrue(TradeMenuParser.isOtherTradeSlot(base + col));
            }
        }
        assertFalse(TradeMenuParser.isSelfTradeSlot(-1));
        assertFalse(TradeMenuParser.isOtherTradeSlot(-1));
        assertFalse(TradeMenuParser.isSelfTradeSlot(36));
        assertFalse(TradeMenuParser.isOtherTradeSlot(36));
        assertFalse(TradeMenuParser.isSelfTradeSlot(39));
        assertFalse(TradeMenuParser.isOtherTradeSlot(39));
    }

    @Test
    void isAcceptSlotValidatesSlot39AndKeywordsFailSafely() {
        assertEquals(39, TradeMenuParser.ACCEPT_SLOT);
        assertFalse(TradeMenuParser.isAcceptSlot(38, "Click to trade!"));
        assertFalse(TradeMenuParser.isAcceptSlot(40, "Deal!"));

        assertTrue(TradeMenuParser.isAcceptSlot(39, null));
        assertTrue(TradeMenuParser.isAcceptSlot(39, ""));
        assertTrue(TradeMenuParser.isAcceptSlot(39, "   "));
        assertTrue(TradeMenuParser.isAcceptSlot(39, "§a§lClick to trade!"));
        assertTrue(TradeMenuParser.isAcceptSlot(39, "§eDeal!"));
        assertTrue(TradeMenuParser.isAcceptSlot(39, "§cWarning!"));
        assertTrue(TradeMenuParser.isAcceptSlot(39, "§aClick to confirm!"));
        assertTrue(TradeMenuParser.isAcceptSlot(39, "§eTrading..."));

        assertFalse(TradeMenuParser.isAcceptSlot(39, "§cWaiting for other player..."));
        assertFalse(TradeMenuParser.isAcceptSlot(39, "§7Cancel"));
    }

    @Test
    void skyBlockItemDataNormalizesNullsClampsCountAndCopiesCollections() {
        SkyBlockItemData defaults = SkyBlockItemData.builder().build();
        assertEquals("", defaults.displayName());
        assertEquals(1, defaults.count());
        assertEquals("", defaults.vanillaItemId());
        assertEquals("", defaults.skyblockId());
        assertTrue(defaults.loreLines().isEmpty());
        assertNull(defaults.dyedColorRgb());
        assertNull(defaults.petInfoJson());
        assertTrue(defaults.abilityScrolls().isEmpty());
        assertTrue(defaults.enchantments().isEmpty());
        assertTrue(defaults.gemstones().isEmpty());
        assertNull(defaults.containerEmpty());
        assertNull(defaults.skinId());
        assertNull(defaults.dyeId());
        assertFalse(defaults.hasRunes());
        assertFalse(defaults.soulbound());
        assertFalse(defaults.coopSoulbound());
        assertFalse(defaults.unauctionable());

        SkyBlockItemData normalized = new SkyBlockItemData(
                null, 0, null, null, null,
                0xFF00FF, "{\"type\":\"ENDER_DRAGON\"}", List.of("IMPLOSION"),
                15, 5, 1, 5, Map.of("ultimate_wise", 5), Map.of("SAPPHIRE_0", "PERFECT"),
                true, "ENDER_DRAGON_PASTEL", "DYE_PURE_WHITE",
                true, true, false, true
        );
        assertEquals("", normalized.displayName());
        assertEquals(1, normalized.count());
        assertEquals("", normalized.vanillaItemId());
        assertEquals("", normalized.skyblockId());
        assertTrue(normalized.loreLines().isEmpty());
        assertEquals(0xFF00FF, normalized.dyedColorRgb());
        assertThrows(UnsupportedOperationException.class, () -> normalized.abilityScrolls().add("X"));
        assertThrows(UnsupportedOperationException.class, () -> normalized.enchantments().put("a", 1));
        assertThrows(UnsupportedOperationException.class, () -> normalized.gemstones().put("a", "b"));
    }

    @Test
    void tradeSnapshotModelsEnforceNullSafetyAndBounds() {
        assertThrows(NullPointerException.class, () -> new TradeItemSnapshot(0, null));

        TradeSideSnapshot side = new TradeSideSnapshot(null, -500L);
        assertTrue(side.items().isEmpty());
        assertEquals(0L, side.coins());
    }

    @Test
    void parseSeparatesSelfAndOtherItemsAndCoinsSortedBySlot() {
        SkyBlockItemData selfSword = SkyBlockItemData.builder()
                .displayName("§dHyperion")
                .skyblockId("HYPERION")
                .build();
        SkyBlockItemData selfCoins = SkyBlockItemData.builder()
                .displayName("§650M Coins")
                .vanillaItemId("minecraft:player_head")
                .build();
        SkyBlockItemData otherCoinsByLore = SkyBlockItemData.builder()
                .displayName("§6Coin Offer")
                .loreLines(List.of("§7Lump-sum coins transaction", "§6250M Coins"))
                .build();
        SkyBlockItemData otherCookie = SkyBlockItemData.builder()
                .displayName("§6Booster Cookie")
                .skyblockId("BOOSTER_COOKIE")
                .count(2)
                .build();
        SkyBlockItemData divider = SkyBlockItemData.builder()
                .displayName(" ")
                .vanillaItemId("minecraft:gray_stained_glass_pane")
                .build();
        SkyBlockItemData acceptButton = SkyBlockItemData.builder()
                .displayName("§aClick to trade!")
                .build();

        Map<Integer, SkyBlockItemData> slots = new LinkedHashMap<>();
        slots.put(10, selfSword);
        slots.put(0, selfCoins);
        slots.put(4, divider);
        slots.put(39, acceptButton);
        slots.put(14, otherCookie);
        slots.put(5, otherCoinsByLore);
        slots.put(1, null);

        TradeMenuSnapshot snapshot = TradeMenuParser.parse("Notch", slots, 123456789L);

        assertEquals("Notch", snapshot.counterpartyName());
        assertEquals(123456789L, snapshot.timestampMillis());

        assertEquals(50_000_000L, snapshot.selfSide().coins());
        assertEquals(1, snapshot.selfSide().items().size());
        assertEquals(10, snapshot.selfSide().items().get(0).slot());
        assertEquals("HYPERION", snapshot.selfSide().items().get(0).item().skyblockId());

        assertEquals(250_000_000L, snapshot.otherSide().coins());
        assertEquals(1, snapshot.otherSide().items().size());
        assertEquals(14, snapshot.otherSide().items().get(0).slot());
        assertEquals("BOOSTER_COOKIE", snapshot.otherSide().items().get(0).item().skyblockId());
    }

    @Test
    void parseSaturatesHugeCoinTotalsAtLongMaxValue() {
        SkyBlockItemData maxCoins1 = SkyBlockItemData.builder()
                .displayName("§69000000t Coins")
                .build();
        SkyBlockItemData maxCoins2 = SkyBlockItemData.builder()
                .displayName("§69000000t Coins")
                .build();

        Map<Integer, SkyBlockItemData> slots = Map.of(
                5, maxCoins1,
                6, maxCoins2
        );

        TradeMenuSnapshot snapshot = TradeMenuParser.parse("Scammer", slots, 100L);
        assertEquals(Long.MAX_VALUE, snapshot.otherSide().coins());
    }

    @Test
    void parseHandlesNullSlotsGracefully() {
        TradeMenuSnapshot snapshot = TradeMenuParser.parse("Steve", null, 42L);
        assertEquals("Steve", snapshot.counterpartyName());
        assertEquals(42L, snapshot.timestampMillis());
        assertTrue(snapshot.selfSide().items().isEmpty());
        assertEquals(0L, snapshot.selfSide().coins());
        assertTrue(snapshot.otherSide().items().isEmpty());
        assertEquals(0L, snapshot.otherSide().coins());
    }
}
