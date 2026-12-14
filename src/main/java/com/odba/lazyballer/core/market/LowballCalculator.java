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

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.odba.lazyballer.core.VisitorMessageParser;
import com.odba.lazyballer.core.market.ManipulationDetector.ManipulationAssessment;
import com.odba.lazyballer.core.trade.CoinFormat;
import com.odba.lazyballer.core.trade.SkyBlockItemData;
import com.odba.lazyballer.core.trade.TradeItemSnapshot;
import com.odba.lazyballer.core.trade.TradeMenuSnapshot;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LowballCalculator {

    public static final double UPGRADE_RESALE_MULTIPLIER = 0.70;

    private static final List<Integer> DEFAULT_MARGIN_PERCENTS = List.of(10, 15, 20);
    private static final Pattern PET_LEVEL_PATTERN = Pattern.compile("^\\[Lvl\\s+(\\d+)\\]", Pattern.CASE_INSENSITIVE);
    private static final List<String> MASTER_STAR_IDS = List.of(
            "FIRST_MASTER_STAR",
            "SECOND_MASTER_STAR",
            "THIRD_MASTER_STAR",
            "FOURTH_MASTER_STAR",
            "FIFTH_MASTER_STAR"
    );

    public enum PriceSource {
        LOWEST_BIN,
        BAZAAR,
        UNKNOWN
    }

    public record ItemValuation(
            String displayName,
            int count,
            long baseValue,
            long upgradeValue,
            long totalValue,
            PriceSource source,
            ManipulationAssessment risk
    ) {

        public ItemValuation {
            displayName = displayName == null ? "" : displayName;
            count = Math.max(1, count);
            baseValue = Math.max(0L, baseValue);
            upgradeValue = Math.max(0L, upgradeValue);
            totalValue = Math.max(0L, totalValue);
            source = source == null ? PriceSource.UNKNOWN : source;
            risk = risk == null ? cleanRisk() : risk;
        }
    }

    public record OfferTier(
            int marginPercent,
            long offerCoins,
            long expectedProfitCoins,
            String formattedOffer,
            String chatDraft
    ) {

        public OfferTier {
            formattedOffer = formattedOffer == null ? "" : formattedOffer;
            chatDraft = chatDraft == null ? "" : chatDraft;
        }
    }

    public record TradeValuation(
            long totalItemValue,
            long otherCoins,
            long totalValue,
            long ahTax,
            long netAfterTax,
            List<ItemValuation> items,
            List<OfferTier> offers,
            boolean dataStale
    ) {

        public TradeValuation {
            items = items == null ? List.of() : List.copyOf(items);
            offers = offers == null ? List.of() : List.copyOf(offers);
        }
    }

    private LowballCalculator() {
    }

    public static long calculateAhTax(long estimatedSellValue) {
        if (estimatedSellValue <= 0L) {
            return 0L;
        }

        double listingRate;
        if (estimatedSellValue < 10_000_000L) {
            listingRate = 0.01;
        } else if (estimatedSellValue < 100_000_000L) {
            listingRate = 0.02;
        } else {
            listingRate = 0.025;
        }

        double claimRate = estimatedSellValue >= 1_000_000L ? 0.01 : 0.0;
        return Math.round(estimatedSellValue * (listingRate + claimRate));
    }

    public static ItemValuation estimateItemValue(SkyBlockItemData item, MarketSnapshot snapshot) {
        if (item == null) {
            return new ItemValuation("", 1, 0L, 0L, 0L, PriceSource.UNKNOWN, cleanRisk());
        }

        String displayName = resolveDisplayName(item);
        int count = Math.max(1, item.count());
        if (snapshot == null || snapshot.isEmpty()) {
            return new ItemValuation(displayName, count, 0L, 0L, 0L, PriceSource.UNKNOWN, cleanRisk());
        }

        List<String> lookupKeys = resolveLookupKeys(item);
        long baseValue = 0L;
        PriceSource source = PriceSource.UNKNOWN;
        ManipulationAssessment risk = cleanRisk();

        for (String lookupKey : lookupKeys) {
            Optional<BazaarPrice> bazaar = snapshot.findBazaarPrice(lookupKey);
            if (bazaar.isPresent() && bazaar.get().sellPrice() > 0.0) {
                baseValue = Math.round(bazaar.get().sellPrice() * count);
                source = PriceSource.BAZAAR;
                break;
            }
        }
        if (source == PriceSource.UNKNOWN) {
            for (String lookupKey : lookupKeys) {
                OptionalDouble lbin = snapshot.findLowestBin(lookupKey);
                if (lbin.isPresent() && lbin.getAsDouble() > 0.0) {
                    double lbinPrice = lbin.getAsDouble();
                    baseValue = Math.round(lbinPrice * count);
                    source = PriceSource.LOWEST_BIN;
                    risk = ManipulationDetector.assess(lbinPrice, snapshot.findAuctionAverage(lookupKey).orElse(null));
                    break;
                }
            }
        }
        if (source == PriceSource.UNKNOWN) {
            for (String lookupKey : lookupKeys) {
                Optional<AuctionAverage> avg = snapshot.findAuctionAverage(lookupKey);
                if (avg.isPresent() && avg.get().averagePrice() > 0.0) {
                    double avgPrice = avg.get().averagePrice();
                    baseValue = Math.round(avgPrice * count);
                    source = PriceSource.LOWEST_BIN;
                    risk = ManipulationDetector.assess(avgPrice, avg.get());
                    break;
                }
            }
        }

        long upgradeValue = 0L;
        if (source == PriceSource.LOWEST_BIN && count == 1) {
            double rawUpgradeCost = 0.0;
            if (item.rarityUpgrades() > 0) {
                rawUpgradeCost += bazaarOrLbin(snapshot, "RECOMBOBULATOR_3000");
            }
            if (item.hotPotatoCount() > 10) {
                int fumings = Math.min(5, item.hotPotatoCount() - 10);
                rawUpgradeCost += fumings * bazaarOrLbin(snapshot, "FUMING_POTATO_BOOK");
            }
            if (item.artOfWarCount() > 0) {
                rawUpgradeCost += bazaarOrLbin(snapshot, "THE_ART_OF_WAR");
            }
            if (item.upgradeLevel() > 5) {
                int masterStars = Math.min(5, item.upgradeLevel() - 5);
                for (int i = 0; i < masterStars; i++) {
                    rawUpgradeCost += bazaarOrLbin(snapshot, MASTER_STAR_IDS.get(i));
                }
            }
            if (!item.abilityScrolls().isEmpty()) {
                Set<String> uniqueScrolls = new LinkedHashSet<>();
                for (String scroll : item.abilityScrolls()) {
                    if (scroll != null && !scroll.isBlank()) {
                        uniqueScrolls.add(scroll.trim().toUpperCase(Locale.ROOT));
                    }
                }
                for (String scrollId : uniqueScrolls) {
                    rawUpgradeCost += resolveScrollPrice(snapshot, scrollId);
                }
            }
            upgradeValue = Math.round(rawUpgradeCost * UPGRADE_RESALE_MULTIPLIER);
        }

        long totalValue = baseValue + upgradeValue;
        return new ItemValuation(displayName, count, baseValue, upgradeValue, totalValue, source, risk);
    }

    public static TradeValuation calculateTradeOffer(
            TradeMenuSnapshot trade,
            MarketSnapshot snapshot,
            List<Integer> marginPercents
    ) {
        boolean dataStale = snapshot == null || snapshot.stale();
        if (trade == null) {
            return new TradeValuation(0L, 0L, 0L, 0L, 0L, List.of(), List.of(), dataStale);
        }

        List<TradeItemSnapshot> otherItems = trade.otherSide().items();
        List<ItemValuation> valuations = new ArrayList<>(otherItems.size());
        long totalItemValue = 0L;
        for (TradeItemSnapshot tradeItem : otherItems) {
            ItemValuation valuation = estimateItemValue(tradeItem.item(), snapshot);
            valuations.add(valuation);
            totalItemValue += valuation.totalValue();
        }

        long otherCoins = trade.otherSide().coins();
        long totalValue = totalItemValue + otherCoins;
        long ahTax = calculateAhTax(totalItemValue);
        long netAfterTax = Math.max(0L, totalItemValue - ahTax) + otherCoins;

        List<OfferTier> offers = new ArrayList<>();
        if (netAfterTax > 0L) {
            for (int margin : normalizeMargins(marginPercents)) {
                long offerCoins = Math.round(netAfterTax * (1.0 - margin / 100.0));
                long expectedProfit = Math.max(0L, netAfterTax - offerCoins);
                String formattedOffer = CoinFormat.formatCoins(offerCoins);
                String chatDraft = "I can do " + formattedOffer + " for that";
                offers.add(new OfferTier(margin, offerCoins, expectedProfit, formattedOffer, chatDraft));
            }
        }

        return new TradeValuation(totalItemValue, otherCoins, totalValue, ahTax, netAfterTax, valuations, offers, dataStale);
    }

    private static String resolveDisplayName(SkyBlockItemData item) {
        String stripped = VisitorMessageParser.stripFormatting(item.displayName()).trim();
        if (!stripped.isEmpty()) {
            return stripped;
        }
        String skyblockId = item.skyblockId().trim();
        if (!skyblockId.isEmpty()) {
            return skyblockId;
        }
        return "Item";
    }

    private static List<String> resolveLookupKeys(SkyBlockItemData item) {
        String skyblockId = item.skyblockId().trim();
        String petInfoJson = item.petInfoJson();
        boolean isPet = "PET".equalsIgnoreCase(skyblockId)
                || (petInfoJson != null && !petInfoJson.isBlank());
        if (isPet && petInfoJson != null && !petInfoJson.isBlank()) {
            List<String> petKeys = parsePetKeys(petInfoJson, item.displayName());
            if (!petKeys.isEmpty()) {
                return petKeys;
            }
        }
        if (skyblockId.isEmpty()) {
            return List.of();
        }
        return List.of(skyblockId.toUpperCase(Locale.ROOT));
    }

    private static List<String> parsePetKeys(String petInfoJson, String displayName) {
        try (JsonReader reader = new JsonReader(new StringReader(petInfoJson))) {
            reader.setStrictness(Strictness.LENIENT);
            JsonElement element = JsonParser.parseReader(reader);
            if (element == null || !element.isJsonObject()) {
                return List.of();
            }
            JsonObject obj = element.getAsJsonObject();
            JsonElement typeEl = obj.get("type");
            if (typeEl == null || !typeEl.isJsonPrimitive()) {
                return List.of();
            }
            String type = typeEl.getAsString().trim().toUpperCase(Locale.ROOT);
            if (type.isEmpty()) {
                return List.of();
            }
            String rawTier = null;
            JsonElement tierEl = obj.get("tier");
            if (tierEl != null && tierEl.isJsonPrimitive()) {
                rawTier = tierEl.getAsString();
            }
            String tier = normalizePetTier(rawTier);
            int level = extractPetLevel(displayName);
            List<String> candidates = new ArrayList<>(4);
            if (level >= 180) {
                candidates.add("LVL_200_" + tier + "_" + type);
                candidates.add("LVL_100_" + tier + "_" + type);
                candidates.add("LVL_1_" + tier + "_" + type);
            } else if (level >= 80) {
                candidates.add("LVL_100_" + tier + "_" + type);
                candidates.add("LVL_1_" + tier + "_" + type);
            } else {
                candidates.add("LVL_1_" + tier + "_" + type);
                candidates.add("LVL_100_" + tier + "_" + type);
            }
            candidates.add(type + ";" + rarityOrdinal(rawTier));
            return List.copyOf(candidates);
        } catch (Exception e) {
            return List.of();
        }
    }

    private static int extractPetLevel(String displayName) {
        if (displayName == null || displayName.isBlank()) {
            return -1;
        }
        String stripped = VisitorMessageParser.stripFormatting(displayName).trim();
        Matcher matcher = PET_LEVEL_PATTERN.matcher(stripped);
        if (!matcher.find()) {
            return -1;
        }
        try {
            return Integer.parseInt(matcher.group(1));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static String normalizePetTier(String tier) {
        if (tier == null || tier.isBlank()) {
            return "LEGENDARY";
        }
        return tier.trim().toUpperCase(Locale.ROOT);
    }

    private static int rarityOrdinal(String tier) {
        if (tier == null || tier.isBlank()) {
            return 4;
        }
        return switch (tier.trim().toUpperCase(Locale.ROOT)) {
            case "COMMON" -> 0;
            case "UNCOMMON" -> 1;
            case "RARE" -> 2;
            case "EPIC" -> 3;
            case "LEGENDARY" -> 4;
            case "MYTHIC" -> 5;
            default -> 4;
        };
    }

    private static double bazaarOrLbin(MarketSnapshot snapshot, String id) {
        Optional<BazaarPrice> bazaar = snapshot.findBazaarPrice(id);
        if (bazaar.isPresent() && bazaar.get().sellPrice() > 0.0) {
            return bazaar.get().sellPrice();
        }
        OptionalDouble lbin = snapshot.findLowestBin(id);
        if (lbin.isPresent() && lbin.getAsDouble() > 0.0) {
            return lbin.getAsDouble();
        }
        return 0.0;
    }

    private static double resolveScrollPrice(MarketSnapshot snapshot, String id) {
        if (id.endsWith("_SCROLL")) {
            double price = bazaarOrLbin(snapshot, id);
            if (price > 0.0) {
                return price;
            }
            String stripped = id.substring(0, id.length() - "_SCROLL".length());
            return stripped.isEmpty() ? 0.0 : bazaarOrLbin(snapshot, stripped);
        }
        double withSuffix = bazaarOrLbin(snapshot, id + "_SCROLL");
        if (withSuffix > 0.0) {
            return withSuffix;
        }
        return bazaarOrLbin(snapshot, id);
    }

    private static List<Integer> normalizeMargins(List<Integer> marginPercents) {
        if (marginPercents == null || marginPercents.isEmpty()) {
            return DEFAULT_MARGIN_PERCENTS;
        }
        Set<Integer> normalized = new TreeSet<>();
        for (Integer margin : marginPercents) {
            if (margin != null) {
                normalized.add(Math.max(1, Math.min(75, margin)));
            }
        }
        return normalized.isEmpty() ? DEFAULT_MARGIN_PERCENTS : List.copyOf(normalized);
    }

    private static ManipulationAssessment cleanRisk() {
        return ManipulationDetector.assess(0.0, null);
    }
}
