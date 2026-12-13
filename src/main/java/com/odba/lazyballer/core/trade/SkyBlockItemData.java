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

import java.util.List;
import java.util.Map;

public record SkyBlockItemData(
        String displayName,
        int count,
        String vanillaItemId,
        String skyblockId,
        List<String> loreLines,
        Integer dyedColorRgb,
        String petInfoJson,
        List<String> abilityScrolls,
        int hotPotatoCount,
        int artOfWarCount,
        int rarityUpgrades,
        int upgradeLevel,
        Map<String, Integer> enchantments,
        Map<String, String> gemstones,
        Boolean containerEmpty,
        String skinId,
        String dyeId,
        boolean hasRunes,
        boolean soulbound,
        boolean coopSoulbound,
        boolean unauctionable
) {

    public SkyBlockItemData {
        displayName = displayName == null ? "" : displayName;
        count = Math.max(1, count);
        vanillaItemId = vanillaItemId == null ? "" : vanillaItemId;
        skyblockId = skyblockId == null ? "" : skyblockId;
        loreLines = loreLines == null ? List.of() : List.copyOf(loreLines);
        abilityScrolls = abilityScrolls == null ? List.of() : List.copyOf(abilityScrolls);
        enchantments = enchantments == null ? Map.of() : Map.copyOf(enchantments);
        gemstones = gemstones == null ? Map.of() : Map.copyOf(gemstones);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String displayName = "";
        private int count = 1;
        private String vanillaItemId = "";
        private String skyblockId = "";
        private List<String> loreLines = List.of();
        private Integer dyedColorRgb;
        private String petInfoJson;
        private List<String> abilityScrolls = List.of();
        private int hotPotatoCount;
        private int artOfWarCount;
        private int rarityUpgrades;
        private int upgradeLevel;
        private Map<String, Integer> enchantments = Map.of();
        private Map<String, String> gemstones = Map.of();
        private Boolean containerEmpty;
        private String skinId;
        private String dyeId;
        private boolean hasRunes;
        private boolean soulbound;
        private boolean coopSoulbound;
        private boolean unauctionable;

        private Builder() {
        }

        public Builder displayName(String displayName) {
            this.displayName = displayName;
            return this;
        }

        public Builder count(int count) {
            this.count = count;
            return this;
        }

        public Builder vanillaItemId(String vanillaItemId) {
            this.vanillaItemId = vanillaItemId;
            return this;
        }

        public Builder skyblockId(String skyblockId) {
            this.skyblockId = skyblockId;
            return this;
        }

        public Builder loreLines(List<String> loreLines) {
            this.loreLines = loreLines;
            return this;
        }

        public Builder dyedColorRgb(Integer dyedColorRgb) {
            this.dyedColorRgb = dyedColorRgb;
            return this;
        }

        public Builder petInfoJson(String petInfoJson) {
            this.petInfoJson = petInfoJson;
            return this;
        }

        public Builder abilityScrolls(List<String> abilityScrolls) {
            this.abilityScrolls = abilityScrolls;
            return this;
        }

        public Builder hotPotatoCount(int hotPotatoCount) {
            this.hotPotatoCount = hotPotatoCount;
            return this;
        }

        public Builder artOfWarCount(int artOfWarCount) {
            this.artOfWarCount = artOfWarCount;
            return this;
        }

        public Builder rarityUpgrades(int rarityUpgrades) {
            this.rarityUpgrades = rarityUpgrades;
            return this;
        }

        public Builder upgradeLevel(int upgradeLevel) {
            this.upgradeLevel = upgradeLevel;
            return this;
        }

        public Builder enchantments(Map<String, Integer> enchantments) {
            this.enchantments = enchantments;
            return this;
        }

        public Builder gemstones(Map<String, String> gemstones) {
            this.gemstones = gemstones;
            return this;
        }

        public Builder containerEmpty(Boolean containerEmpty) {
            this.containerEmpty = containerEmpty;
            return this;
        }

        public Builder skinId(String skinId) {
            this.skinId = skinId;
            return this;
        }

        public Builder dyeId(String dyeId) {
            this.dyeId = dyeId;
            return this;
        }

        public Builder hasRunes(boolean hasRunes) {
            this.hasRunes = hasRunes;
            return this;
        }

        public Builder soulbound(boolean soulbound) {
            this.soulbound = soulbound;
            return this;
        }

        public Builder coopSoulbound(boolean coopSoulbound) {
            this.coopSoulbound = coopSoulbound;
            return this;
        }

        public Builder unauctionable(boolean unauctionable) {
            this.unauctionable = unauctionable;
            return this;
        }

        public SkyBlockItemData build() {
            return new SkyBlockItemData(
                    displayName,
                    count,
                    vanillaItemId,
                    skyblockId,
                    loreLines,
                    dyedColorRgb,
                    petInfoJson,
                    abilityScrolls,
                    hotPotatoCount,
                    artOfWarCount,
                    rarityUpgrades,
                    upgradeLevel,
                    enchantments,
                    gemstones,
                    containerEmpty,
                    skinId,
                    dyeId,
                    hasRunes,
                    soulbound,
                    coopSoulbound,
                    unauctionable
            );
        }
    }
}
