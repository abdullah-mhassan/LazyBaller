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

package com.odba.lazyballer.core.chat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FocusModeFilterTest {

    @Test
    void allowsModMessagesVisitorsPrivateMessagesAndChannelChat() {
        assertTrue(FocusModeFilter.shouldAllowMessage("[LazyBaller] Warping home!"));
        assertTrue(FocusModeFilter.shouldAllowMessage("[SkyBlock] Player123 is visiting Your Island!"));
        assertTrue(FocusModeFilter.shouldAllowMessage("From [MVP+] Alice: hi"));
        assertTrue(FocusModeFilter.shouldAllowMessage("To Bob: offer?"));
        assertTrue(FocusModeFilter.shouldAllowMessage("Party > [MVP+] Bob: warp"));
        assertTrue(FocusModeFilter.shouldAllowMessage("Guild > Carol: gg"));
        assertTrue(FocusModeFilter.shouldAllowMessage("Co-op > Dave: check ah"));
        assertTrue(FocusModeFilter.shouldAllowMessage("Officer > Eve: hi"));
        assertTrue(FocusModeFilter.shouldAllowMessage("You accepted the trade!"));
    }

    @Test
    void allowsFormattedModAndPrivateMessages() {
        assertTrue(FocusModeFilter.shouldAllowMessage("§6[LazyBaller] §aUpdated!"));
        assertTrue(FocusModeFilter.shouldAllowMessage("§dFrom §b[MVP+] Alice§7: §fhi"));
        assertTrue(FocusModeFilter.shouldAllowMessage("  §9Party > §b[MVP+] Bob§f: §fwarp  "));
        assertTrue(FocusModeFilter.shouldAllowMessage("§e[SkyBlock] §b[MVP+] Player123 §eis visiting Your Island!"));
    }

    @Test
    void allowsNullBlankAndSystemMessages() {
        assertTrue(FocusModeFilter.shouldAllowMessage(null));
        assertTrue(FocusModeFilter.shouldAllowMessage(""));
        assertTrue(FocusModeFilter.shouldAllowMessage("   "));
        assertTrue(FocusModeFilter.shouldAllowMessage("§a   "));
        assertTrue(FocusModeFilter.shouldAllowMessage("Auction ended! You won Hyperion!"));
    }

    @Test
    void suppressesPublicHubPlayerChat() {
        assertFalse(FocusModeFilter.shouldAllowMessage("[MVP+] Spammer: lowballing 500m /visit me"));
        assertFalse(FocusModeFilter.shouldAllowMessage("[312] [VIP+] HubGuy: selling hype"));
        assertFalse(FocusModeFilter.shouldAllowMessage("[YOUTUBE] Creator: hi hub"));
        assertFalse(FocusModeFilter.shouldAllowMessage("Steve123: anyone want to buy?"));
        assertFalse(FocusModeFilter.shouldAllowMessage("§8[§b240§8] §b[MVP§c+§b] HubPlayer§f: §flooking for items"));
        assertFalse(FocusModeFilter.shouldAllowMessage("[PIG+++] Technoblade: gg"));
        assertFalse(FocusModeFilter.shouldAllowMessage("[240] Steve_99: selling"));
    }
}
