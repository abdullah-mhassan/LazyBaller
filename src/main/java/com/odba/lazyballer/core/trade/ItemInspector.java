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

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.odba.lazyballer.core.VisitorMessageParser;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ItemInspector {

    private static final int DEFAULT_LEATHER_RGB = 0xA06540;

    private static final Set<Integer> CRYSTAL_HEXES = Set.of(
            0x1F0030, 0x46085E, 0x54146E, 0x5D1C78,
            0x63237D, 0x6A2C82, 0x7E4196, 0x8E51A6,
            0x9C64B3, 0xA875BD, 0xB88BC9, 0xC6A3D4,
            0xD9C1E3, 0xE5D1ED, 0xEFE1F5, 0xFCF3FF
    );

    private static final Set<Integer> FAIRY_HEXES = Set.of(
            0x330066, 0x660033, 0x660066, 0x99004C,
            0x990099, 0xCC0066, 0xCC00CC, 0xFF007F,
            0xFF00FF, 0xFF3399, 0xFF33FF, 0xFF66B2,
            0xFF66FF, 0xFF99CC, 0xFF99FF, 0xFFCCE5,
            0xFFCCFF, 0xF25D94, 0xF48FB1, 0xE91E63
    );

    private static final Set<String> NON_PERFECT_TIERS = Set.of(
            "ROUGH", "FLAWED", "FINE", "FLAWLESS"
    );

    private static final Pattern PET_NAME_FULL_PATTERN = Pattern.compile("^\\[Lvl\\s+(\\d+)\\]\\s+(.+)$");
    private static final Pattern PET_LEVEL_PATTERN = Pattern.compile("^\\[Lvl\\s+(\\d+)\\]");
    private static final Pattern PET_CANDY_LORE_PATTERN = Pattern.compile(
            "\\((\\d+)/10\\)\\s*Pet Candy Used",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern EMPTY_CONTAINER_LORE_PATTERN = Pattern.compile(
            "\\bempty\\b|^(?:stored|slots|items|cakes):\\s*0/\\d+|^0/\\d+\\s*(?:slots|items|cakes)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private ItemInspector() {
    }

    public static ItemInspectionResult inspect(SkyBlockItemData item) {
        if (item == null) {
            return new ItemInspectionResult(List.of(), List.of());
        }

        String displayName = VisitorMessageParser.stripFormatting(item.displayName()).trim();
        List<String> loreLines = new ArrayList<>(item.loreLines().size());
        List<String> lowerLoreLines = new ArrayList<>(item.loreLines().size());
        for (String line : item.loreLines()) {
            String stripped = VisitorMessageParser.stripFormatting(line);
            loreLines.add(stripped);
            lowerLoreLines.add(stripped.toLowerCase(Locale.ROOT));
        }

        String skyblockId = item.skyblockId().trim();
        String upperId = skyblockId.toUpperCase(Locale.ROOT);
        String upperName = displayName.toUpperCase(Locale.ROOT);

        Map<String, ItemFlag> flags = new LinkedHashMap<>();
        Set<String> upgradeTags = new LinkedHashSet<>();

        scanScamCategories(item, upperId, lowerLoreLines, flags);
        scanPet(item, displayName, upperId, loreLines, lowerLoreLines, flags, upgradeTags);
        scanDyedArmorHex(item, flags);
        scanUpgrades(item, upperId, upperName, loreLines, lowerLoreLines, flags, upgradeTags);

        return new ItemInspectionResult(List.copyOf(flags.values()), List.copyOf(upgradeTags));
    }

    private static void scanScamCategories(
            SkyBlockItemData item,
            String upperId,
            List<String> lowerLoreLines,
            Map<String, ItemFlag> flags
    ) {
        boolean isCoopSoulbound = item.coopSoulbound()
                || anyLoreContains(lowerLoreLines, "co-op soulbound");
        if (isCoopSoulbound) {
            addFlag(flags, ItemFlag.Severity.DANGER, "Co-op Soulbound", "Co-op Soulbound item");
        } else if (item.soulbound() || anyLoreContains(lowerLoreLines, "soulbound")) {
            addFlag(flags, ItemFlag.Severity.DANGER, "Soulbound", "Soulbound item");
        }

        if (item.unauctionable()
                || anyLoreContains(lowerLoreLines, "unauctionable")
                || anyLoreContains(lowerLoreLines, "cannot be auctioned")) {
            addFlag(flags, ItemFlag.Severity.DANGER, "Unauctionable", "Item cannot be auctioned");
        }

        if (anyLoreContains(lowerLoreLines, "cosmetic")
                || anyLoreContains(lowerLoreLines, "fire sale")) {
            addFlag(flags, ItemFlag.Severity.WARNING, "Cosmetic", "Cosmetic / Fire Sale item");
        }

        if (isNonBlank(item.skinId())
                || upperId.endsWith("_SKIN")
                || anyLoreContains(lowerLoreLines, "pet skin")
                || anyLoreContains(lowerLoreLines, "helmet skin")
                || anyLoreContains(lowerLoreLines, "apply this skin")) {
            addFlag(flags, ItemFlag.Severity.WARNING, "Skin", "Cosmetic skin item");
        }

        if (isNonBlank(item.dyeId())
                || upperId.endsWith("_DYE")
                || upperId.startsWith("DYE_")
                || anyLoreContains(lowerLoreLines, "apply this dye")) {
            addFlag(flags, ItemFlag.Severity.WARNING, "Dye", "Dye / dyed item");
        }

        boolean runeLore = false;
        for (String line : lowerLoreLines) {
            if (line.contains("◆") && line.contains("rune")) {
                runeLore = true;
                break;
            }
        }
        if (item.hasRunes() || "RUNE".equals(upperId) || runeLore) {
            addFlag(flags, ItemFlag.Severity.WARNING, "Rune", "Rune item or runed gear");
        }

        if (anyLoreContains(lowerLoreLines, "furniture")) {
            addFlag(flags, ItemFlag.Severity.WARNING, "Furniture", "Furniture item");
        }
    }

    private static void scanPet(
            SkyBlockItemData item,
            String displayName,
            String upperId,
            List<String> loreLines,
            List<String> lowerLoreLines,
            Map<String, ItemFlag> flags,
            Set<String> upgradeTags
    ) {
        boolean isPet = isNonBlank(item.petInfoJson())
                || "PET".equals(upperId)
                || PET_NAME_FULL_PATTERN.matcher(displayName).matches();
        if (!isPet) {
            return;
        }

        String heldItem = null;
        int candyUsed = 0;
        if (isNonBlank(item.petInfoJson())) {
            try {
                JsonElement element = JsonParser.parseString(item.petInfoJson());
                if (element.isJsonObject()) {
                    JsonObject obj = element.getAsJsonObject();
                    if (obj.has("heldItem") && obj.get("heldItem").isJsonPrimitive()) {
                        heldItem = obj.get("heldItem").getAsString();
                    }
                    if (obj.has("candyUsed") && obj.get("candyUsed").isJsonPrimitive()) {
                        candyUsed = obj.get("candyUsed").getAsInt();
                    }
                }
            } catch (RuntimeException ignored) {
                // Malformed petInfoJson is tolerated; fall back to lore/displayName inspection.
            }
        }

        if ("PET_ITEM_TIER_BOOST".equalsIgnoreCase(heldItem)
                || anyLoreContains(lowerLoreLines, "tier boost")) {
            addFlag(flags, ItemFlag.Severity.DANGER, "Tier Boost", "Not True Legendary!");
        }

        int candy = candyUsed;
        if (candy <= 0) {
            for (String line : loreLines) {
                Matcher matcher = PET_CANDY_LORE_PATTERN.matcher(line);
                if (matcher.find()) {
                    try {
                        candy = Integer.parseInt(matcher.group(1));
                        break;
                    } catch (NumberFormatException ignored) {
                        // Ignore unparseable candy count
                    }
                }
            }
        }
        if (candy > 0) {
            addFlag(flags, ItemFlag.Severity.WARNING, "Pet Candy", "Pet Candy (" + candy + "/10)");
        }

        Matcher levelMatcher = PET_LEVEL_PATTERN.matcher(displayName);
        if (levelMatcher.find()) {
            try {
                int level = Integer.parseInt(levelMatcher.group(1));
                upgradeTags.add("Lv" + level);
                if (level == 1) {
                    addFlag(flags, ItemFlag.Severity.WARNING, "Pet Lv1", "Level 1 Pet");
                } else {
                    addFlag(flags, ItemFlag.Severity.INFO, "Pet Lv" + level, "Level " + level + " Pet");
                }
            } catch (NumberFormatException ignored) {
                // Ignore unparseable pet level
            }
        }
    }

    private static void scanDyedArmorHex(SkyBlockItemData item, Map<String, ItemFlag> flags) {
        if (item.dyedColorRgb() == null) {
            return;
        }
        String vanillaLower = item.vanillaItemId().trim().toLowerCase(Locale.ROOT);
        if (!vanillaLower.startsWith("minecraft:leather_") && !vanillaLower.isEmpty()) {
            return;
        }
        if (isNonBlank(item.dyeId())) {
            return;
        }

        int rgb = item.dyedColorRgb() & 0xFFFFFF;
        if (rgb == DEFAULT_LEATHER_RGB) {
            return;
        }

        String hex = String.format(Locale.ROOT, "#%06X", rgb);
        if (CRYSTAL_HEXES.contains(rgb)) {
            addFlag(flags, ItemFlag.Severity.WARNING, "Crystal Dyed", "Crystal Dyed (" + hex + ")");
        } else if (FAIRY_HEXES.contains(rgb)) {
            addFlag(flags, ItemFlag.Severity.WARNING, "Fairy Dyed", "Fairy Dyed (" + hex + ")");
        } else {
            addFlag(flags, ItemFlag.Severity.INFO, "Custom/Exotic Hex", "Hex " + hex + " (verify before pricing)");
        }
    }

    private static void scanUpgrades(
            SkyBlockItemData item,
            String upperId,
            String upperName,
            List<String> loreLines,
            List<String> lowerLoreLines,
            Map<String, ItemFlag> flags,
            Set<String> upgradeTags
    ) {
        if (isWitherBlade(upperId, upperName)) {
            Set<String> uniqueScrolls = new HashSet<>();
            for (String scroll : item.abilityScrolls()) {
                if (isNonBlank(scroll)) {
                    uniqueScrolls.add(scroll.trim().toUpperCase(Locale.ROOT));
                }
            }
            int count = uniqueScrolls.size();
            if (count == 0) {
                if (anyLoreContains(lowerLoreLines, "wither impact")) {
                    count = 3;
                } else {
                    if (anyLoreContains(lowerLoreLines, "implosion")) {
                        count++;
                    }
                    if (anyLoreContains(lowerLoreLines, "wither shield")) {
                        count++;
                    }
                    if (anyLoreContains(lowerLoreLines, "shadow warp")) {
                        count++;
                    }
                }
            }
            int scrolls = Math.min(3, count);
            String scrollTag = scrolls + "/3 Scrolls";
            upgradeTags.add(scrollTag);
            if (scrolls < 3) {
                addFlag(flags, ItemFlag.Severity.DANGER, scrollTag, "Missing Wither Scrolls (" + scrolls + "/3)");
            }
        }

        if (isKuudraArmor(upperId, upperName, item.vanillaItemId())) {
            String tier = resolveKuudraTier(upperId, upperName);
            upgradeTags.add(tier + " Tier");
            if ("Basic".equals(tier)) {
                addFlag(flags, ItemFlag.Severity.INFO, "Basic Kuudra", "Basic Tier Kuudra Armor");
            }
        }

        int upgradeLevel = item.upgradeLevel();
        if (upgradeLevel > 5) {
            upgradeTags.add("5★+" + (upgradeLevel - 5) + "M★");
        } else if (upgradeLevel > 0) {
            upgradeTags.add(upgradeLevel + "★");
        }

        if (item.rarityUpgrades() > 0) {
            upgradeTags.add("Recomb");
        }

        int hpb = item.hotPotatoCount();
        if (hpb > 10) {
            upgradeTags.add("Fumings " + Math.min(5, hpb - 10) + "/5");
        } else if (hpb == 10) {
            upgradeTags.add("HPB 10/10");
        }

        if (item.artOfWarCount() > 0) {
            upgradeTags.add("AoW");
        }

        if (!item.enchantments().isEmpty()) {
            Map<String, Integer> sortedEnchants = new TreeMap<>();
            for (Map.Entry<String, Integer> entry : item.enchantments().entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    sortedEnchants.put(entry.getKey(), entry.getValue());
                }
            }
            for (Map.Entry<String, Integer> entry : sortedEnchants.entrySet()) {
                String keyLower = entry.getKey().toLowerCase(Locale.ROOT);
                if (keyLower.startsWith("ultimate_")) {
                    String rawName = keyLower.substring("ultimate_".length()).replace('_', ' ').trim();
                    if (!rawName.isEmpty()) {
                        upgradeTags.add(toTitleCase(rawName) + " " + entry.getValue());
                    }
                }
            }
        }

        if (!item.gemstones().isEmpty()) {
            int perfectCount = 0;
            int nonPerfectCount = 0;
            for (String tier : item.gemstones().values()) {
                if (tier == null) {
                    continue;
                }
                String upperTier = tier.trim().toUpperCase(Locale.ROOT);
                if ("PERFECT".equals(upperTier)) {
                    perfectCount++;
                } else if (NON_PERFECT_TIERS.contains(upperTier)) {
                    nonPerfectCount++;
                }
            }
            if (perfectCount > 0) {
                upgradeTags.add(perfectCount + "x Perfect Gem");
            }
            if (nonPerfectCount > 0) {
                addFlag(
                        flags,
                        ItemFlag.Severity.WARNING,
                        "Non-Perfect Gems",
                        nonPerfectCount + " non-Perfect gemstone(s)"
                );
            }
        }

        if (isContainerItem(upperId) && !Boolean.FALSE.equals(item.containerEmpty())) {
            boolean emptyLore = false;
            for (String line : loreLines) {
                if (EMPTY_CONTAINER_LORE_PATTERN.matcher(line.trim()).find()) {
                    emptyLore = true;
                    break;
                }
            }
            if (Boolean.TRUE.equals(item.containerEmpty()) || emptyLore) {
                addFlag(flags, ItemFlag.Severity.DANGER, "Empty Container", "Container appears empty");
            }
        }
    }

    private static boolean isWitherBlade(String upperId, String upperName) {
        return upperId.contains("HYPERION")
                || upperId.contains("VALKYRIE")
                || upperId.contains("SCYLLA")
                || upperId.contains("ASTRAEA")
                || upperId.contains("NECRON_BLADE")
                || upperName.contains("HYPERION")
                || upperName.contains("VALKYRIE")
                || upperName.contains("SCYLLA")
                || upperName.contains("ASTRAEA")
                || upperName.contains("NECRON_BLADE")
                || upperName.contains("NECRON'S BLADE")
                || upperName.contains("NECRON BLADE");
    }

    private static boolean isKuudraArmor(String upperId, String upperName, String vanillaItemId) {
        boolean matchesSet = containsWord(upperId, "CRIMSON")
                || containsWord(upperId, "AURORA")
                || containsWord(upperId, "TERROR")
                || containsWord(upperId, "FERVOR")
                || containsWord(upperId, "HOLLOW")
                || containsWord(upperName, "CRIMSON")
                || containsWord(upperName, "AURORA")
                || containsWord(upperName, "TERROR")
                || containsWord(upperName, "FERVOR")
                || containsWord(upperName, "HOLLOW");
        if (!matchesSet) {
            return false;
        }
        String upperVanilla = vanillaItemId.trim().toUpperCase(Locale.ROOT);
        return containsArmorPieceWord(upperId)
                || containsArmorPieceWord(upperName)
                || upperVanilla.endsWith("_HELMET")
                || upperVanilla.endsWith("_CHESTPLATE")
                || upperVanilla.endsWith("_LEGGINGS")
                || upperVanilla.endsWith("_BOOTS");
    }

    private static boolean containsArmorPieceWord(String text) {
        return containsWord(text, "HELMET")
                || containsWord(text, "CHESTPLATE")
                || containsWord(text, "LEGGINGS")
                || containsWord(text, "BOOTS");
    }

    private static String resolveKuudraTier(String upperId, String upperName) {
        if (containsWord(upperId, "INFERNAL") || containsWord(upperName, "INFERNAL")) {
            return "Infernal";
        }
        if (containsWord(upperId, "FIERY") || containsWord(upperName, "FIERY")) {
            return "Fiery";
        }
        if (containsWord(upperId, "BURNING") || containsWord(upperName, "BURNING")) {
            return "Burning";
        }
        if (containsWord(upperId, "HOT") || containsWord(upperName, "HOT")) {
            return "Hot";
        }
        return "Basic";
    }

    private static boolean containsWord(String text, String word) {
        if (text.isEmpty()) {
            return false;
        }
        String normalized = " " + text.replace('_', ' ') + " ";
        return normalized.contains(" " + word + " ");
    }

    private static boolean isContainerItem(String upperId) {
        return upperId.contains("BACKPACK")
                || upperId.contains("SACK")
                || upperId.contains("NEW_YEAR_CAKE_BAG")
                || upperId.contains("BASKET_OF_SEEDS")
                || upperId.contains("NETHER_WART_POUCH")
                || upperId.contains("BUILDERS_WAND");
    }

    private static String toTitleCase(String input) {
        String[] parts = input.split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) {
                sb.append(part.substring(1).toLowerCase(Locale.ROOT));
            }
        }
        return sb.toString();
    }

    private static boolean anyLoreContains(List<String> lowerLoreLines, String needle) {
        for (String line : lowerLoreLines) {
            if (line.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isNonBlank(String value) {
        return value != null && !value.isBlank();
    }

    private static void addFlag(
            Map<String, ItemFlag> flags,
            ItemFlag.Severity severity,
            String label,
            String detail
    ) {
        flags.putIfAbsent(label, new ItemFlag(severity, label, detail));
    }
}
