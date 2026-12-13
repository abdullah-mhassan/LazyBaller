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

package com.odba.lazyballer.gui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ConfigTabTest {

    @Test
    void definesTabsInExpectedOrderWithReadableTitles() {
        ConfigTab[] tabs = ConfigTab.values();
        assertArrayEquals(
                new ConfigTab[]{
                        ConfigTab.GENERAL,
                        ConfigTab.VISITORS,
                        ConfigTab.ADS_AND_CHAT,
                        ConfigTab.TRADE_SHIELD,
                        ConfigTab.MARKET,
                        ConfigTab.UPDATES
                },
                tabs
        );
        assertEquals("General", ConfigTab.GENERAL.title());
        assertEquals("Visitors", ConfigTab.VISITORS.title());
        assertEquals("Ads & Chat", ConfigTab.ADS_AND_CHAT.title());
        assertEquals("Trade Shield", ConfigTab.TRADE_SHIELD.title());
        assertEquals("Market", ConfigTab.MARKET.title());
        assertEquals("Updates", ConfigTab.UPDATES.title());
    }

    @Test
    void defaultTabIsGeneral() {
        assertEquals(ConfigTab.GENERAL, ConfigTab.defaultTab());
    }
}
