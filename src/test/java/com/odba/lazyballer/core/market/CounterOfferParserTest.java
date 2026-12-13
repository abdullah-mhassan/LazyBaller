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

import com.odba.lazyballer.core.market.CounterOfferParser.CounterOfferResult;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.OptionalLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CounterOfferParserTest {

    @Test
    void extractsCoinAmountsFromPlayerChatAndTakesLastCounterOffer() {
        assertEquals(OptionalLong.of(95_000_000L), CounterOfferParser.extractPriceFromChat("can you do 95m?"));
        assertEquals(
                OptionalLong.of(95_000_000L),
                CounterOfferParser.extractPriceFromChat("§b[MVP+] Seller§f: lowest bin is 110m can you do 95m?")
        );
        assertEquals(OptionalLong.of(1_200_000_000L), CounterOfferParser.extractPriceFromChat("From Bob: 1.2b?"));
        assertEquals(OptionalLong.of(500_000L), CounterOfferParser.extractPriceFromChat("500,000 coins"));
        assertEquals(OptionalLong.of(85_500_000L), CounterOfferParser.extractPriceFromChat("85.5m"));
        assertEquals(OptionalLong.of(250_000L), CounterOfferParser.extractPriceFromChat("§7[VIP] Buyer§f: 250K"));
    }

    @Test
    void ignoresPlainNumbersOwnMessagesSystemLinesAndBlankInputs() {
        assertEquals(OptionalLong.empty(), CounterOfferParser.extractPriceFromChat("I have 3 scrolls"));
        assertEquals(OptionalLong.empty(), CounterOfferParser.extractPriceFromChat("lvl 200"));
        assertEquals(OptionalLong.empty(), CounterOfferParser.extractPriceFromChat("Seller: I have 3 scrolls lvl 200"));
        assertEquals(OptionalLong.empty(), CounterOfferParser.extractPriceFromChat("[LazyBaller] Counter 95M vs Est. 110M"));
        assertEquals(OptionalLong.empty(), CounterOfferParser.extractPriceFromChat("[LazyBaller] Offer: 95m"));
        assertEquals(OptionalLong.empty(), CounterOfferParser.extractPriceFromChat("[SkyBlock] Something 50m"));
        assertEquals(OptionalLong.empty(), CounterOfferParser.extractPriceFromChat("Trade completed 50m"));
        assertEquals(OptionalLong.empty(), CounterOfferParser.extractPriceFromChat("0m"));
        assertEquals(OptionalLong.empty(), CounterOfferParser.extractPriceFromChat(null));
        assertEquals(OptionalLong.empty(), CounterOfferParser.extractPriceFromChat("   "));
    }

    @Test
    void ignoresCoinTokensInPlayerNameOrRankPrefixBeforeColon() {
        assertEquals(
                OptionalLong.empty(),
                CounterOfferParser.extractPriceFromChat("[MVP+] Player95m: hello there")
        );
        assertEquals(
                OptionalLong.of(80_000_000L),
                CounterOfferParser.extractPriceFromChat("[MVP+] Player95m: 80m")
        );
    }

    @Test
    void filtersOutgoingSelfSystemAndUnrelatedMessagesWhenContextProvided() {
        assertEquals(
                OptionalLong.empty(),
                CounterOfferParser.extractPriceFromChat("To Seller: 85m", "Me", "Seller")
        );
        assertEquals(
                OptionalLong.empty(),
                CounterOfferParser.extractPriceFromChat("to [MVP+] Seller: 85m", "Me", "Seller")
        );
        assertEquals(
                OptionalLong.empty(),
                CounterOfferParser.extractPriceFromChat("[MVP+] Me: I can do 85M for that", "Me", "Seller")
        );
        assertEquals(
                OptionalLong.empty(),
                CounterOfferParser.extractPriceFromChat("[Auction] Seller bought Hyperion for 1.5b!", "Me", "Seller")
        );
        assertEquals(
                OptionalLong.empty(),
                CounterOfferParser.extractPriceFromChat("[Bazaar] Bought 64x Recombobulator for 500m!", "Me", "Seller")
        );
        assertEquals(
                OptionalLong.empty(),
                CounterOfferParser.extractPriceFromChat("[NPC] Jacob: 10m", "Me", "Seller")
        );
        assertEquals(
                OptionalLong.empty(),
                CounterOfferParser.extractPriceFromChat("You offered 85m coins", "Me", "Seller")
        );
        assertEquals(
                OptionalLong.empty(),
                CounterOfferParser.extractPriceFromChat("[VIP] RandomGuy: buying 500m", "Me", "Seller")
        );
        assertEquals(
                OptionalLong.empty(),
                CounterOfferParser.extractPriceFromChat("Guild > [MVP+] RandomGuy [GM]: 500m", "Me", "Seller")
        );
        assertEquals(
                OptionalLong.of(95_000_000L),
                CounterOfferParser.extractPriceFromChat("From [MVP+] Seller: can you do 95m?", "Me", "Seller")
        );
        assertEquals(
                OptionalLong.of(92_000_000L),
                CounterOfferParser.extractPriceFromChat("Guild > [MVP+] Seller [GM]: 92m", "Me", "seller")
        );
    }

    @Test
    void evaluatesProfitableAndUnprofitableCounterOffersAfterAhTax() {
        assertEquals(Optional.empty(), CounterOfferParser.evaluate(0L, 100_000_000L));
        assertEquals(Optional.empty(), CounterOfferParser.evaluate(80_000_000L, 0L));
        assertEquals(Optional.empty(), CounterOfferParser.evaluate(-1L, 100_000_000L));

        // Est. 100M -> 3.5% AH tax = 3.5M -> netAfterTax = 96.5M. Ask 85M -> netProfit = +11.5M (+11.5%)
        Optional<CounterOfferResult> profitable = CounterOfferParser.evaluate(85_000_000L, 100_000_000L);
        assertTrue(profitable.isPresent());
        CounterOfferResult win = profitable.get();
        assertEquals(85_000_000L, win.askedCoins());
        assertEquals(100_000_000L, win.estimatedValue());
        assertEquals(3_500_000L, win.ahTax());
        assertEquals(11_500_000L, win.netProfit());
        assertEquals(11.5, win.marginPercent(), 0.0001);
        assertTrue(win.profitable());
        assertEquals("Counter 85M vs Est. 100M -> Net +11.5M (+11.5% after tax)", win.summary());

        // Ask 98M -> netProfit = -1.5M (-1.5%)
        Optional<CounterOfferResult> loss = CounterOfferParser.evaluate(98_000_000L, 100_000_000L);
        assertTrue(loss.isPresent());
        CounterOfferResult bad = loss.get();
        assertEquals(-1_500_000L, bad.netProfit());
        assertEquals(-1.5, bad.marginPercent(), 0.0001);
        assertFalse(bad.profitable());
        assertEquals("Counter 98M vs Est. 100M -> Net -1.5M (-1.5% after tax)", bad.summary());

        // Break-even: Ask 96.5M -> netProfit = 0 -> profitable is false
        Optional<CounterOfferResult> breakEven = CounterOfferParser.evaluate(96_500_000L, 100_000_000L);
        assertTrue(breakEven.isPresent());
        assertEquals(0L, breakEven.get().netProfit());
        assertFalse(breakEven.get().profitable());
        assertEquals("Counter 96.5M vs Est. 100M -> Net +0 (+0.0% after tax)", breakEven.get().summary());
    }
}
