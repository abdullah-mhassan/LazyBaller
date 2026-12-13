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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemInspectorTest {

    @Test
    void itemFlagNormalizesNullFields() {
        ItemFlag flag = new ItemFlag(null, null, null);
        assertEquals(ItemFlag.Severity.INFO, flag.severity());
        assertEquals("", flag.label());
        assertEquals("", flag.detail());
    }

    @Test
    void inspectionResultCopiesListsDefensivelyAndEvaluatesHelpers() {
        List<ItemFlag> mutableFlags = new ArrayList<>();
        mutableFlags.add(new ItemFlag(ItemFlag.Severity.INFO, "Info", "Detail"));
        List<String> mutableTags = new ArrayList<>();
        mutableTags.add("Recomb");

        ItemInspectionResult infoOnly = new ItemInspectionResult(mutableFlags, mutableTags);
        mutableFlags.clear();
        mutableTags.clear();

        assertEquals(1, infoOnly.flags().size());
        assertEquals(1, infoOnly.upgradeTags().size());
        assertFalse(infoOnly.hasDanger());
        assertFalse(infoOnly.hasWarning());
        assertThrows(UnsupportedOperationException.class, () -> infoOnly.flags().add(new ItemFlag(null, "X", "Y")));
        assertThrows(UnsupportedOperationException.class, () -> infoOnly.upgradeTags().add("X"));

        ItemInspectionResult warningResult = new ItemInspectionResult(
                List.of(new ItemFlag(ItemFlag.Severity.WARNING, "Warn", "Detail")),
                List.of()
        );
        assertFalse(warningResult.hasDanger());
        assertTrue(warningResult.hasWarning());

        ItemInspectionResult dangerResult = new ItemInspectionResult(
                List.of(new ItemFlag(ItemFlag.Severity.DANGER, "Danger", "Detail")),
                List.of()
        );
        assertTrue(dangerResult.hasDanger());
        assertFalse(dangerResult.hasWarning());
    }

    @Test
    void nullAndPlainItemsProduceEmptyResults() {
        ItemInspectionResult nullResult = ItemInspector.inspect(null);
        assertTrue(nullResult.flags().isEmpty());
        assertTrue(nullResult.upgradeTags().isEmpty());
        assertFalse(nullResult.hasDanger());
        assertFalse(nullResult.hasWarning());

        SkyBlockItemData plain = SkyBlockItemData.builder()
                .displayName("§aAspect of the End")
                .vanillaItemId("minecraft:diamond_sword")
                .skyblockId("ASPECT_OF_THE_END")
                .loreLines(List.of("§7Teleport 8 blocks ahead."))
                .build();

        ItemInspectionResult plainResult = ItemInspector.inspect(plain);
        assertTrue(plainResult.flags().isEmpty());
        assertTrue(plainResult.upgradeTags().isEmpty());
    }

    @Test
    void detectsCoopSoulboundWithoutDuplicateSoulboundFlag() {
        SkyBlockItemData viaBoolean = SkyBlockItemData.builder()
                .displayName("§6Terminator")
                .coopSoulbound(true)
                .soulbound(true)
                .build();
        ItemInspectionResult res1 = ItemInspector.inspect(viaBoolean);
        assertTrue(res1.hasDanger());
        assertEquals(1, res1.flags().size());
        assertEquals(ItemFlag.Severity.DANGER, res1.flags().get(0).severity());
        assertEquals("Co-op Soulbound", res1.flags().get(0).label());

        SkyBlockItemData viaLore = SkyBlockItemData.builder()
                .displayName("§6Terminator")
                .loreLines(List.of("§8* Co-op Soulbound *"))
                .build();
        ItemInspectionResult res2 = ItemInspector.inspect(viaLore);
        assertEquals(1, res2.flags().size());
        assertEquals("Co-op Soulbound", res2.flags().get(0).label());
    }

    @Test
    void detectsSoulboundAndUnauctionableFlags() {
        SkyBlockItemData soulboundItem = SkyBlockItemData.builder()
                .displayName("§dRift Necklace")
                .loreLines(List.of("§8* Soulbound *", "§cCannot be auctioned!"))
                .build();
        ItemInspectionResult res1 = ItemInspector.inspect(soulboundItem);
        assertTrue(res1.hasDanger());
        assertEquals(List.of("Soulbound", "Unauctionable"), res1.flags().stream().map(ItemFlag::label).toList());

        SkyBlockItemData flagBooleans = SkyBlockItemData.builder()
                .soulbound(true)
                .unauctionable(true)
                .loreLines(List.of("§cUnauctionable"))
                .build();
        ItemInspectionResult res2 = ItemInspector.inspect(flagBooleans);
        assertEquals(List.of("Soulbound", "Unauctionable"), res2.flags().stream().map(ItemFlag::label).toList());
    }

    @Test
    void detectsCosmeticSkinDyeRuneAndFurnitureFlags() {
        SkyBlockItemData cosmetic = SkyBlockItemData.builder()
                .loreLines(List.of("§5COSMETIC", "§eFire Sale exclusive"))
                .build();
        assertFlag(ItemInspector.inspect(cosmetic), ItemFlag.Severity.WARNING, "Cosmetic");

        SkyBlockItemData skinById = SkyBlockItemData.builder().skinId("DRAGON_SKIN").build();
        assertFlag(ItemInspector.inspect(skinById), ItemFlag.Severity.WARNING, "Skin");

        SkyBlockItemData skinBySuffix = SkyBlockItemData.builder().skyblockId("WITHER_GOGGLES_CELESTIAL_SKIN").build();
        assertFlag(ItemInspector.inspect(skinBySuffix), ItemFlag.Severity.WARNING, "Skin");

        SkyBlockItemData skinByLore = SkyBlockItemData.builder()
                .loreLines(List.of("§7Pet Skin", "§7Apply this skin to a pet"))
                .build();
        assertFlag(ItemInspector.inspect(skinByLore), ItemFlag.Severity.WARNING, "Skin");

        SkyBlockItemData dyeBySuffix = SkyBlockItemData.builder().skyblockId("NECRON_DYE").build();
        assertFlag(ItemInspector.inspect(dyeBySuffix), ItemFlag.Severity.WARNING, "Dye");

        SkyBlockItemData dyeByLore = SkyBlockItemData.builder()
                .loreLines(List.of("§7Apply this dye to an armor piece"))
                .build();
        assertFlag(ItemInspector.inspect(dyeByLore), ItemFlag.Severity.WARNING, "Dye");

        SkyBlockItemData runeByFlag = SkyBlockItemData.builder().hasRunes(true).build();
        assertFlag(ItemInspector.inspect(runeByFlag), ItemFlag.Severity.WARNING, "Rune");

        SkyBlockItemData runeById = SkyBlockItemData.builder().skyblockId("RUNE").build();
        assertFlag(ItemInspector.inspect(runeById), ItemFlag.Severity.WARNING, "Rune");

        SkyBlockItemData runeByLore = SkyBlockItemData.builder()
                .loreLines(List.of("§d◆ Lightning Rune I"))
                .build();
        assertFlag(ItemInspector.inspect(runeByLore), ItemFlag.Severity.WARNING, "Rune");

        SkyBlockItemData furniture = SkyBlockItemData.builder()
                .loreLines(List.of("§8Furniture"))
                .build();
        assertFlag(ItemInspector.inspect(furniture), ItemFlag.Severity.WARNING, "Furniture");
    }

    @Test
    void detectsPetTierBoostCandyLevelsAndToleratesMalformedJson() {
        SkyBlockItemData tierBoostJson = SkyBlockItemData.builder()
                .displayName("§6[Lvl 100] §6Ender Dragon")
                .skyblockId("PET")
                .petInfoJson("{\"type\":\"ENDER_DRAGON\",\"heldItem\":\"PET_ITEM_TIER_BOOST\",\"candyUsed\":7}")
                .build();
        ItemInspectionResult res1 = ItemInspector.inspect(tierBoostJson);
        assertTrue(res1.hasDanger());
        assertTrue(res1.hasWarning());
        assertEquals(List.of("Lv100"), res1.upgradeTags());
        assertFlagWithDetail(res1, ItemFlag.Severity.DANGER, "Tier Boost", "Not True Legendary!");
        assertFlagWithDetail(res1, ItemFlag.Severity.WARNING, "Pet Candy", "Pet Candy (7/10)");
        assertFlagWithDetail(res1, ItemFlag.Severity.INFO, "Pet Lv100", "Level 100 Pet");

        SkyBlockItemData loreFallbackLv1 = SkyBlockItemData.builder()
                .displayName("§6[Lvl 1] §6Golden Dragon")
                .loreLines(List.of(
                        "§7Held Item: §5Tier Boost",
                        "§a(3/10) Pet Candy Used"
                ))
                .build();
        ItemInspectionResult res2 = ItemInspector.inspect(loreFallbackLv1);
        assertTrue(res2.hasDanger());
        assertTrue(res2.hasWarning());
        assertEquals(List.of("Lv1"), res2.upgradeTags());
        assertFlagWithDetail(res2, ItemFlag.Severity.DANGER, "Tier Boost", "Not True Legendary!");
        assertFlagWithDetail(res2, ItemFlag.Severity.WARNING, "Pet Candy", "Pet Candy (3/10)");
        assertFlagWithDetail(res2, ItemFlag.Severity.WARNING, "Pet Lv1", "Level 1 Pet");

        SkyBlockItemData malformedJsonZeroCandy = SkyBlockItemData.builder()
                .displayName("§6[Lvl 200] §6Golden Dragon")
                .petInfoJson("{broken-json")
                .loreLines(List.of("§7(0/10) Pet Candy Used"))
                .build();
        ItemInspectionResult res3 = ItemInspector.inspect(malformedJsonZeroCandy);
        assertFalse(res3.hasDanger());
        assertFalse(res3.hasWarning());
        assertEquals(List.of("Lv200"), res3.upgradeTags());
        assertFlagWithDetail(res3, ItemFlag.Severity.INFO, "Pet Lv200", "Level 200 Pet");
    }

    @Test
    void detectsCrystalFairyAndExoticDyedArmorWhileIgnoringDefaultAndExplicitDye() {
        SkyBlockItemData crystal = SkyBlockItemData.builder()
                .vanillaItemId("minecraft:leather_chestplate")
                .dyedColorRgb(0x7E4196)
                .build();
        assertFlagWithDetail(
                ItemInspector.inspect(crystal),
                ItemFlag.Severity.WARNING,
                "Crystal Dyed",
                "Crystal Dyed (#7E4196)"
        );

        SkyBlockItemData fairy = SkyBlockItemData.builder()
                .vanillaItemId("minecraft:leather_boots")
                .dyedColorRgb(0xFF3399)
                .build();
        assertFlagWithDetail(
                ItemInspector.inspect(fairy),
                ItemFlag.Severity.WARNING,
                "Fairy Dyed",
                "Fairy Dyed (#FF3399)"
        );

        SkyBlockItemData exotic = SkyBlockItemData.builder()
                .vanillaItemId("minecraft:leather_leggings")
                .dyedColorRgb(0xFF123456)
                .build();
        assertFlagWithDetail(
                ItemInspector.inspect(exotic),
                ItemFlag.Severity.INFO,
                "Custom/Exotic Hex",
                "Hex #123456 (verify before pricing)"
        );

        SkyBlockItemData defaultLeather = SkyBlockItemData.builder()
                .vanillaItemId("minecraft:leather_helmet")
                .dyedColorRgb(0xA06540)
                .build();
        assertTrue(ItemInspector.inspect(defaultLeather).flags().isEmpty());

        SkyBlockItemData nonLeather = SkyBlockItemData.builder()
                .vanillaItemId("minecraft:diamond_helmet")
                .dyedColorRgb(0x123456)
                .build();
        assertTrue(ItemInspector.inspect(nonLeather).flags().isEmpty());

        SkyBlockItemData explicitDye = SkyBlockItemData.builder()
                .vanillaItemId("minecraft:leather_chestplate")
                .dyedColorRgb(0x123456)
                .dyeId("DYE_HOLLY")
                .build();
        ItemInspectionResult explicitDyeResult = ItemInspector.inspect(explicitDye);
        assertEquals(List.of("Dye"), explicitDyeResult.flags().stream().map(ItemFlag::label).toList());
    }

    @Test
    void scansWitherBladeScrollsFromAttributesAndLore() {
        SkyBlockItemData zeroScrolls = SkyBlockItemData.builder()
                .skyblockId("HYPERION")
                .abilityScrolls(List.of())
                .build();
        ItemInspectionResult res0 = ItemInspector.inspect(zeroScrolls);
        assertTrue(res0.hasDanger());
        assertTrue(res0.upgradeTags().contains("0/3 Scrolls"));
        assertFlagWithDetail(res0, ItemFlag.Severity.DANGER, "0/3 Scrolls", "Missing Wither Scrolls (0/3)");

        SkyBlockItemData oneScroll = SkyBlockItemData.builder()
                .skyblockId("VALKYRIE")
                .abilityScrolls(List.of("IMPLOSION", "IMPLOSION"))
                .build();
        ItemInspectionResult res1 = ItemInspector.inspect(oneScroll);
        assertTrue(res1.hasDanger());
        assertTrue(res1.upgradeTags().contains("1/3 Scrolls"));
        assertFlagWithDetail(res1, ItemFlag.Severity.DANGER, "1/3 Scrolls", "Missing Wither Scrolls (1/3)");

        SkyBlockItemData twoScrollsLore = SkyBlockItemData.builder()
                .displayName("§dScylla")
                .loreLines(List.of("§6Ability: Implosion §e§lRIGHT CLICK", "§6Ability: Shadow Warp"))
                .build();
        ItemInspectionResult res2 = ItemInspector.inspect(twoScrollsLore);
        assertTrue(res2.hasDanger());
        assertTrue(res2.upgradeTags().contains("2/3 Scrolls"));
        assertFlagWithDetail(res2, ItemFlag.Severity.DANGER, "2/3 Scrolls", "Missing Wither Scrolls (2/3)");

        SkyBlockItemData threeScrolls = SkyBlockItemData.builder()
                .skyblockId("ASTRAEA")
                .abilityScrolls(List.of("IMPLOSION", "WITHER_SHIELD", "SHADOW_WARP"))
                .build();
        ItemInspectionResult res3 = ItemInspector.inspect(threeScrolls);
        assertFalse(res3.hasDanger());
        assertTrue(res3.upgradeTags().contains("3/3 Scrolls"));
        assertTrue(res3.flags().isEmpty());
    }

    @Test
    void scansKuudraTiersAndCriticalUpgradesAndGemstones() {
        SkyBlockItemData basicCrimson = SkyBlockItemData.builder()
                .skyblockId("CRIMSON_CHESTPLATE")
                .displayName("§6Crimson Chestplate")
                .upgradeLevel(5)
                .rarityUpgrades(1)
                .hotPotatoCount(10)
                .enchantments(Map.of("ultimate_legion", 5, "growth", 6))
                .build();
        ItemInspectionResult basicRes = ItemInspector.inspect(basicCrimson);
        assertFalse(basicRes.hasDanger());
        assertFalse(basicRes.hasWarning());
        assertFlagWithDetail(basicRes, ItemFlag.Severity.INFO, "Basic Kuudra", "Basic Tier Kuudra Armor");
        assertTrue(basicRes.upgradeTags().containsAll(List.of("Basic Tier", "5★", "Recomb", "HPB 10/10", "Legion 5")));

        SkyBlockItemData infernalAurora = SkyBlockItemData.builder()
                .skyblockId("INFERNAL_AURORA_HELMET")
                .displayName("§dInfernal Aurora Helmet")
                .upgradeLevel(8)
                .rarityUpgrades(1)
                .hotPotatoCount(15)
                .artOfWarCount(1)
                .enchantments(Map.of("ultimate_chimera", 5, "ultimate_wisdom", 5))
                .gemstones(Map.of("SAPPHIRE_0", "PERFECT", "RUBY_0", "PERFECT", "AMETHYST_0", "FINE"))
                .build();
        ItemInspectionResult infernalRes = ItemInspector.inspect(infernalAurora);
        assertTrue(infernalRes.hasWarning());
        assertFalse(infernalRes.hasDanger());
        assertTrue(infernalRes.upgradeTags().containsAll(
                List.of("Infernal Tier", "5★+3M★", "Recomb", "Fumings 5/5", "AoW", "Chimera 5", "Wisdom 5", "2x Perfect Gem")
        ));
        assertFlagWithDetail(infernalRes, ItemFlag.Severity.WARNING, "Non-Perfect Gems", "1 non-Perfect gemstone(s)");

        SkyBlockItemData essenceNotArmor = SkyBlockItemData.builder()
                .skyblockId("CRIMSON_ESSENCE")
                .displayName("§dCrimson Essence")
                .build();
        assertFalse(ItemInspector.inspect(essenceNotArmor).upgradeTags().contains("Basic Tier"));
    }

    @Test
    void detectsEmptyContainersAsDanger() {
        SkyBlockItemData emptyBackpack = SkyBlockItemData.builder()
                .skyblockId("JUMBO_BACKPACK")
                .containerEmpty(true)
                .build();
        ItemInspectionResult res1 = ItemInspector.inspect(emptyBackpack);
        assertTrue(res1.hasDanger());
        assertFlagWithDetail(res1, ItemFlag.Severity.DANGER, "Empty Container", "Container appears empty");

        SkyBlockItemData emptyCakeBag = SkyBlockItemData.builder()
                .skyblockId("NEW_YEAR_CAKE_BAG")
                .loreLines(List.of("§7Cakes: §e0/54"))
                .build();
        ItemInspectionResult res2 = ItemInspector.inspect(emptyCakeBag);
        assertTrue(res2.hasDanger());
        assertFlag(res2, ItemFlag.Severity.DANGER, "Empty Container");

        SkyBlockItemData emptySack = SkyBlockItemData.builder()
                .skyblockId("LARGE_MINING_SACK")
                .loreLines(List.of("§7Empty"))
                .build();
        ItemInspectionResult res3 = ItemInspector.inspect(emptySack);
        assertTrue(res3.hasDanger());
        assertFlag(res3, ItemFlag.Severity.DANGER, "Empty Container");

        SkyBlockItemData fullCakeBag = SkyBlockItemData.builder()
                .skyblockId("NEW_YEAR_CAKE_BAG")
                .containerEmpty(false)
                .loreLines(List.of("§7Cakes: §a54/54"))
                .build();
        assertFalse(ItemInspector.inspect(fullCakeBag).hasDanger());

        SkyBlockItemData nonEmptySackWithZeroResourceLine = SkyBlockItemData.builder()
                .skyblockId("LARGE_MINING_SACK")
                .loreLines(List.of(
                        "§7Coal: §e0/20,160",
                        "§7Diamond: §a500/20,160"
                ))
                .build();
        assertFalse(ItemInspector.inspect(nonEmptySackWithZeroResourceLine).hasDanger());

        SkyBlockItemData emptyBuildersWand = SkyBlockItemData.builder()
                .skyblockId("BUILDERS_WAND")
                .loreLines(List.of("§7Empty"))
                .build();
        ItemInspectionResult wandRes = ItemInspector.inspect(emptyBuildersWand);
        assertTrue(wandRes.hasDanger());
        assertFlag(wandRes, ItemFlag.Severity.DANGER, "Empty Container");
    }

    @Test
    void detectsWitherImpactLoreAsThreeScrollsWithoutDangerAndDetectsDyePrefix() {
        SkyBlockItemData witherImpactHyperion = SkyBlockItemData.builder()
                .displayName("§dHeroic Hyperion §6✪✪✪✪✪")
                .skyblockId("HYPERION")
                .loreLines(List.of("§6Item Ability: Wither Impact  §e§lRIGHT CLICK"))
                .build();
        ItemInspectionResult hypeRes = ItemInspector.inspect(witherImpactHyperion);
        assertFalse(hypeRes.hasDanger());
        assertTrue(hypeRes.upgradeTags().contains("3/3 Scrolls"));
        assertTrue(hypeRes.flags().isEmpty());

        SkyBlockItemData dyeByPrefix = SkyBlockItemData.builder()
                .skyblockId("DYE_HOLLY")
                .displayName("§2Holly Dye")
                .build();
        assertFlag(ItemInspector.inspect(dyeByPrefix), ItemFlag.Severity.WARNING, "Dye");
    }

    private static void assertFlag(ItemInspectionResult result, ItemFlag.Severity severity, String label) {
        assertTrue(
                result.flags().stream().anyMatch(f -> f.severity() == severity && f.label().equals(label)),
                () -> "Expected flag (" + severity + ", " + label + ") in " + result.flags()
        );
    }

    private static void assertFlagWithDetail(
            ItemInspectionResult result,
            ItemFlag.Severity severity,
            String label,
            String detail
    ) {
        assertTrue(
                result.flags().stream().anyMatch(
                        f -> f.severity() == severity && f.label().equals(label) && f.detail().equals(detail)
                ),
                () -> "Expected flag (" + severity + ", " + label + ", " + detail + ") in " + result.flags()
        );
    }
}
