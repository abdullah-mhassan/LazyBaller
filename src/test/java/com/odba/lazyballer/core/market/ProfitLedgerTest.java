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

import com.odba.lazyballer.core.market.ProfitLedger.DealRecord;
import com.odba.lazyballer.core.market.ProfitLedger.DealType;
import com.odba.lazyballer.core.market.ProfitLedger.LedgerSummary;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfitLedgerTest {

    @Test
    void recordsBuysAndSellsNewestFirstAndSummarizesWithOneMinuteFloor() {
        ProfitLedger ledger = new ProfitLedger();
        LedgerSummary empty = ledger.summarize(1_000_000L);
        assertEquals(new LedgerSummary(0, 0L, 0L, 0L, 0L), empty);
        assertEquals(0, ledger.size());

        DealRecord buy = ledger.recordBuy("Hyperion", 1_400_000_000L, "SellerOne", 1_000_000L);
        DealRecord sell = ledger.recordSell("Hyperion", 1_490_000_000L, "BuyerTwo", 1_010_000L);

        assertEquals(DealType.BUY, buy.type());
        assertEquals(DealType.SELL, sell.type());
        assertEquals(2, ledger.size());

        List<DealRecord> entries = ledger.entriesNewestFirst();
        assertEquals(List.of(sell, buy), entries);
        assertThrows(UnsupportedOperationException.class, () -> entries.add(buy));

        // Only 15 seconds after earliest deal -> clamped to 1-minute floor (60_000ms) -> * 60
        // netProfit = 90_000_000 -> coinsPerHour = 90_000_000 * 60 = 5_400_000_000
        LedgerSummary oneMinuteFloor = ledger.summarize(1_015_000L);
        assertEquals(2, oneMinuteFloor.dealCount());
        assertEquals(1_400_000_000L, oneMinuteFloor.totalSpent());
        assertEquals(1_490_000_000L, oneMinuteFloor.totalEarned());
        assertEquals(90_000_000L, oneMinuteFloor.netProfit());
        assertEquals(5_400_000_000L, oneMinuteFloor.coinsPerHour());

        // 30 minutes after earliest deal -> 1_800_000ms -> * 2
        LedgerSummary thirtyMinutes = ledger.summarize(1_000_000L + 1_800_000L);
        assertEquals(180_000_000L, thirtyMinutes.coinsPerHour());

        ledger.clear();
        assertEquals(0, ledger.size());
        assertTrue(ledger.entriesNewestFirst().isEmpty());
        assertEquals(new LedgerSummary(0, 0L, 0L, 0L, 0L), ledger.summarize(2_000_000L));
    }

    @Test
    void normalizesNullAndNegativeValuesInDealRecord() {
        DealRecord normalized = new DealRecord(null, null, -500L, null, 1234L);
        assertEquals(DealType.BUY, normalized.type());
        assertEquals("", normalized.itemName());
        assertEquals(0L, normalized.priceCoins());
        assertEquals("", normalized.counterparty());
        assertEquals(1234L, normalized.timestampMillis());
    }

    @Test
    void parsesCompletedTradePlayerAndRejectsSpoofedMessages() {
        assertEquals(
                Optional.of("PlayerOne"),
                TradeCompletionParser.parseCompletedTradePlayer("Trade completed with [MVP+] PlayerOne!")
        );
        assertEquals(
                Optional.of("PlayerTwo"),
                TradeCompletionParser.parseCompletedTradePlayer("§aTrade completed with PlayerTwo!")
        );
        assertEquals(
                Optional.of("PlayerThree"),
                TradeCompletionParser.parseCompletedTradePlayer("  trade completed with [VIP] PlayerThree  ")
        );
        assertEquals(
                Optional.empty(),
                TradeCompletionParser.parseCompletedTradePlayer("PlayerOne: Trade completed with PlayerTwo!")
        );
        assertEquals(
                Optional.empty(),
                TradeCompletionParser.parseCompletedTradePlayer("[MVP+] Spoofer: Trade completed with PlayerTwo!")
        );
        assertEquals(Optional.empty(), TradeCompletionParser.parseCompletedTradePlayer(null));
        assertEquals(Optional.empty(), TradeCompletionParser.parseCompletedTradePlayer("   "));
    }
}
