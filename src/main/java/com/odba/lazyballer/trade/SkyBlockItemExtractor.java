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

package com.odba.lazyballer.trade;

import com.odba.lazyballer.core.trade.SkyBlockItemData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class SkyBlockItemExtractor {

    private static final List<String> CONTAINER_DATA_KEYS = List.of(
            "backpack_data",
            "small_backpack_data",
            "medium_backpack_data",
            "large_backpack_data",
            "greater_backpack_data",
            "jumbo_backpack_data",
            "new_year_cake_bag_data"
    );

    private SkyBlockItemExtractor() {
    }

    public static SkyBlockItemData extract(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }

        String displayName = stack.getHoverName().getString();
        int count = stack.getCount();
        String vanillaItemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();

        List<String> loreLines = new ArrayList<>();
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore != null) {
            for (Component line : lore.lines()) {
                if (line != null) {
                    loreLines.add(line.getString());
                }
            }
        }

        DyedItemColor dyedColor = stack.get(DataComponents.DYED_COLOR);
        Integer dyedColorRgb = dyedColor != null ? dyedColor.rgb() : null;

        SkyBlockItemData.Builder builder = SkyBlockItemData.builder()
                .displayName(displayName)
                .count(count)
                .vanillaItemId(vanillaItemId)
                .loreLines(loreLines)
                .dyedColorRgb(dyedColorRgb);

        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null && !customData.isEmpty()) {
            CompoundTag root = customData.copyTag();
            CompoundTag attrs = root.contains("ExtraAttributes")
                    ? root.getCompoundOrEmpty("ExtraAttributes")
                    : root;

            String skyblockId = attrs.getStringOr("id", "");
            String petInfoJson = attrs.contains("petInfo") ? attrs.getStringOr("petInfo", "") : null;

            List<String> abilityScrolls = new ArrayList<>();
            ListTag scrollList = attrs.getListOrEmpty("ability_scroll");
            for (Tag tag : scrollList) {
                if (tag != null) {
                    tag.asString().ifPresent(scroll -> {
                        if (!scroll.isBlank()) {
                            abilityScrolls.add(scroll);
                        }
                    });
                }
            }

            int hotPotatoCount = attrs.getIntOr("hot_potato_count", 0);
            int artOfWarCount = attrs.getIntOr("art_of_war_count", 0);
            int rarityUpgrades = attrs.getIntOr("rarity_upgrades", 0);
            int upgradeLevel = Math.max(
                    attrs.getIntOr("upgrade_level", 0),
                    attrs.getIntOr("dungeon_item_level", 0)
            );

            CompoundTag enchTag = attrs.getCompoundOrEmpty("enchantments");
            Map<String, Integer> enchantments = new LinkedHashMap<>();
            for (String key : enchTag.keySet()) {
                enchantments.put(key, enchTag.getIntOr(key, 0));
            }

            CompoundTag gemsTag = attrs.getCompoundOrEmpty("gems");
            Map<String, String> gemstones = new LinkedHashMap<>();
            for (String key : gemsTag.keySet()) {
                Tag rawGem = gemsTag.get(key);
                if (rawGem == null) {
                    continue;
                }
                Optional<String> directTier = rawGem.asString();
                if (directTier.isPresent() && !directTier.get().isBlank()) {
                    gemstones.put(key, directTier.get());
                } else {
                    Optional<CompoundTag> nestedGem = rawGem.asCompound();
                    if (nestedGem.isPresent()) {
                        String quality = nestedGem.get().getStringOr("quality", "");
                        if (!quality.isBlank()) {
                            gemstones.put(key, quality);
                        }
                    }
                }
            }

            String skinId = attrs.contains("skin") ? attrs.getStringOr("skin", "") : null;
            String dyeId = attrs.contains("dye_item") ? attrs.getStringOr("dye_item", "") : null;
            boolean hasRunes = !attrs.getCompoundOrEmpty("runes").keySet().isEmpty();

            String soulboundValue = attrs.getStringOr("soulbound", "");
            boolean soulbound = attrs.getBooleanOr("donated_museum", false)
                    || "SOULBOUND".equalsIgnoreCase(soulboundValue);
            boolean coopSoulbound = "COOP".equalsIgnoreCase(soulboundValue)
                    || "COOP_SOULBOUND".equalsIgnoreCase(soulboundValue);
            boolean unauctionable = attrs.getBooleanOr("unauctionable", false);
            Boolean containerEmpty = extractContainerEmpty(attrs);

            builder.skyblockId(skyblockId)
                    .petInfoJson(petInfoJson)
                    .abilityScrolls(abilityScrolls)
                    .hotPotatoCount(hotPotatoCount)
                    .artOfWarCount(artOfWarCount)
                    .rarityUpgrades(rarityUpgrades)
                    .upgradeLevel(upgradeLevel)
                    .enchantments(enchantments)
                    .gemstones(gemstones)
                    .containerEmpty(containerEmpty)
                    .skinId(skinId)
                    .dyeId(dyeId)
                    .hasRunes(hasRunes)
                    .soulbound(soulbound)
                    .coopSoulbound(coopSoulbound)
                    .unauctionable(unauctionable);
        }

        return builder.build();
    }

    private static Boolean extractContainerEmpty(CompoundTag attrs) {
        for (String key : CONTAINER_DATA_KEYS) {
            if (attrs.contains(key)) {
                Optional<byte[]> bytes = attrs.getByteArray(key);
                if (bytes.isPresent()) {
                    return bytes.get().length == 0;
                }
            }
        }
        return null;
    }
}
