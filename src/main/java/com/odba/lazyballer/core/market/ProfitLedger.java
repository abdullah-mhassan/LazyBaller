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

import java.util.ArrayList;
import java.util.List;

public final class ProfitLedger {

    private static final long ONE_MINUTE_MILLIS = 60_000L;
    private static final double MILLIS_PER_HOUR = 3_600_000.0;

    public enum DealType {
        BUY,
        SELL
    }

    public record DealRecord(
            DealType type,
            String itemName,
            long priceCoins,
            String counterparty,
            long timestampMillis
    ) {

        public DealRecord {
            type = type == null ? DealType.BUY : type;
            itemName = itemName == null ? "" : itemName;
            priceCoins = Math.max(0L, priceCoins);
            counterparty = counterparty == null ? "" : counterparty;
        }
    }

    public record LedgerSummary(
            int dealCount,
            long totalSpent,
            long totalEarned,
            long netProfit,
            long coinsPerHour
    ) {
    }

    private final List<DealRecord> entries = new ArrayList<>();

    public synchronized DealRecord recordBuy(String itemName, long priceCoins, String counterparty, long timestampMillis) {
        DealRecord record = new DealRecord(DealType.BUY, itemName, priceCoins, counterparty, timestampMillis);
        entries.add(record);
        return record;
    }

    public synchronized DealRecord recordSell(String itemName, long priceCoins, String counterparty, long timestampMillis) {
        DealRecord record = new DealRecord(DealType.SELL, itemName, priceCoins, counterparty, timestampMillis);
        entries.add(record);
        return record;
    }

    public synchronized List<DealRecord> entriesNewestFirst() {
        List<DealRecord> newestFirst = new ArrayList<>(entries.size());
        for (int i = entries.size() - 1; i >= 0; i--) {
            newestFirst.add(entries.get(i));
        }
        return List.copyOf(newestFirst);
    }

    public synchronized int size() {
        return entries.size();
    }

    public synchronized LedgerSummary summarize(long nowMillis) {
        if (entries.isEmpty()) {
            return new LedgerSummary(0, 0L, 0L, 0L, 0L);
        }

        long totalSpent = 0L;
        long totalEarned = 0L;
        long earliest = Long.MAX_VALUE;
        for (DealRecord entry : entries) {
            if (entry.type() == DealType.BUY) {
                totalSpent += entry.priceCoins();
            } else {
                totalEarned += entry.priceCoins();
            }
            if (entry.timestampMillis() < earliest) {
                earliest = entry.timestampMillis();
            }
        }

        long netProfit = totalEarned - totalSpent;
        long elapsedMs = Math.max(ONE_MINUTE_MILLIS, nowMillis - earliest);
        long coinsPerHour = Math.round((netProfit * MILLIS_PER_HOUR) / elapsedMs);
        return new LedgerSummary(entries.size(), totalSpent, totalEarned, netProfit, coinsPerHour);
    }

    public synchronized void clear() {
        entries.clear();
    }
}
