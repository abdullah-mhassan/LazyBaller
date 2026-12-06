package com.odba.lazyballer.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VisitorMessageParserTest {

    @ParameterizedTest
    @CsvSource({
            "'[SkyBlock] [MVP+] The_Blue_Nik is visiting Your Island!', The_Blue_Nik",
            "'[SkyBlock] NonPlayer is visiting Your Island!', NonPlayer",
            "'[MVP++] Notch is visiting Your Island!', Notch",
            "'[ዞ] TimeDeo is visiting Your Island!', TimeDeo",
            "'Steve is visiting Your Island!', Steve",
            "'§6[SkyBlock] §b[MVP§c+§b] §bNotch §eis visiting Your Island!', Notch",
            "'  [SkyBlock] A is visiting Your Island!  ', A",
            "'[SkyBlock] Player_123456789 is visiting Your Island!', Player_123456789"
    })
    void parsesValidHypixelVisitorMessages(String rawMessage, String expectedVisitor) {
        assertEquals(Optional.of(expectedVisitor), VisitorMessageParser.parseVisitor(rawMessage));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "   ",
            "[MVP+] Troll: [SkyBlock] Notch is visiting Your Island!",
            "§a[MVP+] Troll: §e[SkyBlock] Steve is visiting Your Island!",
            "§a[MVP+] Troll§f: Steve is visiting Your Island!",
            "Party > [VIP] Troll: Steve is visiting Your Island!",
            "Guild > Troll: Steve is visiting Your Island!",
            "From [MVP+] Troll: Steve is visiting Your Island!",
            "[LazyBaller] Steve is visiting your island!",
            "[SkyBlock] Steve is visiting Your Island! extra",
            "Prefix [SkyBlock] Steve is visiting Your Island!",
            "[SkyBlock] TooLongUsername17 is visiting Your Island!",
            "[SkyBlock] Bad-Name is visiting Your Island!",
            "[SkyBlock] [] Steve is visiting Your Island!",
            "[SkyBlock] [VIP] [MVP+] Steve is visiting Your Island!",
            "[SkyBlock] [Rank\nFake] Steve is visiting Your Island!",
            "Troll > Steve is visiting Your Island!",
            "is visiting Your Island!"
    })
    void rejectsSpoofedAndInvalidMessages(String rawMessage) {
        assertEquals(Optional.empty(), VisitorMessageParser.parseVisitor(rawMessage));
    }

    @Test
    void stripFormattingRemovesSectionCodes() {
        assertEquals("[SkyBlock] Steve", VisitorMessageParser.stripFormatting("§6[SkyBlock] §e§lSteve§r"));
        assertEquals("[SkyBlock] Steve", VisitorMessageParser.stripFormatting("§6[SkyBlock] §E§LSteve§R"));
    }

    @Test
    void stripFormattingReturnsEmptyForNull() {
        assertEquals("", VisitorMessageParser.stripFormatting(null));
    }
}
