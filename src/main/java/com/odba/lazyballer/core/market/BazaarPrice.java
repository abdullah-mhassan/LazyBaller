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

public record BazaarPrice(double buyPrice, double sellPrice, long buyVolume, long sellVolume) {

    public BazaarPrice {
        buyPrice = (!Double.isFinite(buyPrice) || buyPrice <= 0.0) ? 0.0 : buyPrice;
        sellPrice = (!Double.isFinite(sellPrice) || sellPrice <= 0.0) ? 0.0 : sellPrice;
        buyVolume = Math.max(0L, buyVolume);
        sellVolume = Math.max(0L, sellVolume);
    }
}
