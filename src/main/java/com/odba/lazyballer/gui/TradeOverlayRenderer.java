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

import com.odba.lazyballer.core.market.LowballCalculator;
import com.odba.lazyballer.core.trade.CoinFormat;
import com.odba.lazyballer.core.trade.ItemFlag;
import com.odba.lazyballer.core.trade.TradeSummaryFormatter;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.ToIntFunction;

public final class TradeOverlayRenderer {

    public record OfferChipBounds(int x, int y, int width, int height, LowballCalculator.OfferTier tier) {
    }

    private static final int CONTAINER_WIDTH = 176;
    private static final int PADDING = 6;
    private static final int SECTION_GAP = 4;
    private static final int LINE_GAP = 2;
    private static final int MAX_SWAP_ALERTS = 3;
    private static final int MAX_ITEMS_SHOWN = 6;
    private static final int MAX_OFFER_CHIPS = 3;
    private static final int CHIP_HEIGHT = 14;
    private static final int CHIP_GAP = 3;

    private static final int PANEL_BG_COLOR = 0xD811151E;
    private static final int BORDER_URGENT_COLOR = 0xFFCC2222;
    private static final int BORDER_NORMAL_COLOR = 0xFF3A455A;

    private static final int BLACKLIST_BANNER_COLOR = 0xCCAA1111;
    private static final int SWAP_BANNER_COLOR = 0xCC991111;
    private static final int BUDGET_BANNER_COLOR = 0xCC995500;
    private static final int COINS_BOX_COLOR = 0x881A2230;
    private static final int RISK_PILL_DANGER_COLOR = 0xCC992211;
    private static final int RISK_PILL_WARN_COLOR = 0xCC995500;
    private static final int CHIP_BG_COLOR = 0xCC1E3A5F;
    private static final int CHIP_BORDER_COLOR = 0xFF55AAFF;

    private static final int COLOR_WHITE = 0xFFFFFFFF;
    private static final int COLOR_COUNTERPARTY = 0xFFD8DEE9;
    private static final int COLOR_YELLOW = 0xFFFFFF55;
    private static final int COLOR_YOU_PAY = 0xFFFF9944;
    private static final int COLOR_YOU_RECEIVE = 0xFF55FF55;
    private static final int COLOR_EST_VALUE = 0xFF55FFFF;
    private static final int COLOR_ITEM_NAME = 0xFFF0F4F8;
    private static final int COLOR_UPGRADE_TAG = 0xFF55FFFF;
    private static final int COLOR_FLAG_DANGER = 0xFFFF5555;
    private static final int COLOR_FLAG_WARNING = 0xFFFFAA00;
    private static final int COLOR_FLAG_INFO = 0xFFCCCCCC;
    private static final int COLOR_MUTED = 0xFF9AA5B8;
    private static final int COLOR_MORE_ITEMS = 0xFFAAAAAA;

    private record TextLine(FormattedCharSequence sequence, int relX, int relY, int color) {
    }

    private record BannerBox(int relX, int relY, int width, int height, int color) {
    }

    private record ChipBox(
            int relX,
            int relY,
            int width,
            int height,
            String label,
            int textRelX,
            int textRelY,
            LowballCalculator.OfferTier tier
    ) {
    }

    private TradeOverlayRenderer() {
    }

    public static void render(
            GuiGraphicsExtractor graphics,
            Font font,
            ContainerScreen screen,
            TradeSummaryFormatter.TradeOverlayModel model
    ) {
        render(graphics, font, screen, model, null, false, false);
    }

    public static List<OfferChipBounds> render(
            GuiGraphicsExtractor graphics,
            Font font,
            ContainerScreen screen,
            TradeSummaryFormatter.TradeOverlayModel model,
            LowballCalculator.TradeValuation valuation,
            boolean showManipulationWarnings,
            boolean showOfferCalculator
    ) {
        if (graphics == null || font == null || screen == null || model == null) {
            return List.of();
        }

        int rows = screen.getMenu().getRowCount();
        int imageHeight = 114 + rows * 18;
        int leftPos = (screen.width - CONTAINER_WIDTH) / 2;
        int topPos = (screen.height - imageHeight) / 2;

        int rightPanelX = leftPos + CONTAINER_WIDTH + 8;
        int rightSpace = screen.width - rightPanelX - 6;
        int leftSpace = leftPos - 8 - 6;
        int panelX;
        int panelWidth;
        if (rightSpace >= 130) {
            panelX = rightPanelX;
            panelWidth = Math.min(200, rightSpace);
        } else if (leftSpace >= 130) {
            panelWidth = Math.min(200, leftSpace);
            panelX = leftPos - 8 - panelWidth;
        } else if (rightSpace >= leftSpace) {
            panelWidth = Math.min(182, Math.max(96, rightSpace));
            panelX = Math.min(rightPanelX, Math.max(4, screen.width - panelWidth - 6));
        } else {
            panelWidth = Math.min(182, Math.max(96, leftSpace));
            panelX = Math.max(4, leftPos - 8 - panelWidth);
        }

        int innerWidth = Math.max(40, panelWidth - PADDING * 2);
        int lineStep = font.lineHeight + LINE_GAP;

        List<BannerBox> boxes = new ArrayList<>();
        List<TextLine> lines = new ArrayList<>();
        int cursorY = PADDING;

        // 1. Header: "Trade Shield" (gold bold) + counterparty name (gray/white)
        Component headerTitle = Component.literal("Trade Shield")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        int titleWidth = font.width(headerTitle);
        String counterparty = model.counterpartyName().trim();
        lines.add(new TextLine(headerTitle.getVisualOrderText(), PADDING, cursorY, COLOR_WHITE));
        if (!counterparty.isEmpty()) {
            String suffix = " \u00b7 " + counterparty;
            if (titleWidth + font.width(suffix) <= innerWidth) {
                lines.add(new TextLine(
                        Component.literal(suffix).getVisualOrderText(),
                        PADDING + titleWidth,
                        cursorY,
                        COLOR_COUNTERPARTY
                ));
                cursorY += lineStep;
            } else {
                cursorY += lineStep;
                String fittedCounterparty = truncateToWidth(font, counterparty, innerWidth);
                lines.add(new TextLine(
                        Component.literal(fittedCounterparty).getVisualOrderText(),
                        PADDING,
                        cursorY,
                        COLOR_COUNTERPARTY
                ));
                cursorY += lineStep;
            }
        } else {
            cursorY += lineStep;
        }
        cursorY += SECTION_GAP;

        // 2. Blacklist banner
        if (model.blacklisted()) {
            Component blacklistText = Component.literal("BLACKLISTED PLAYER!")
                    .withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD);
            List<FormattedCharSequence> wrapped = wrapText(font, blacklistText, innerWidth - 4, 2);
            int bannerStartY = cursorY;
            int contentHeight = wrapped.size() * lineStep - LINE_GAP;
            for (int i = 0; i < wrapped.size(); i++) {
                lines.add(new TextLine(wrapped.get(i), PADDING + 2, cursorY + i * lineStep, COLOR_WHITE));
            }
            boxes.add(new BannerBox(
                    PADDING - 2,
                    bannerStartY - 2,
                    innerWidth + 4,
                    contentHeight + 4,
                    BLACKLIST_BANNER_COLOR
            ));
            cursorY += contentHeight + 2 + SECTION_GAP;
        }

        // 3. Swap alerts + Accept guard banner
        boolean hasSwapAlerts = !model.swapAlerts().isEmpty();
        boolean hasAcceptGuard = model.acceptGuardRemainingMs() > 0L;
        if (hasSwapAlerts || hasAcceptGuard) {
            int bannerStartY = cursorY;
            int textY = cursorY;
            int alertCount = Math.min(MAX_SWAP_ALERTS, model.swapAlerts().size());
            for (int i = 0; i < alertCount; i++) {
                String alertText = model.swapAlerts().get(i);
                List<FormattedCharSequence> wrapped = wrapText(
                        font,
                        Component.literal(alertText),
                        innerWidth - 4,
                        2
                );
                for (FormattedCharSequence seq : wrapped) {
                    lines.add(new TextLine(seq, PADDING + 2, textY, COLOR_WHITE));
                    textY += lineStep;
                }
            }
            if (hasAcceptGuard) {
                String guardText = "ACCEPT LOCKED ("
                        + String.format(Locale.ROOT, "%.1fs", model.acceptGuardRemainingMs() / 1000.0)
                        + ")";
                Component guardComponent = Component.literal(guardText).withStyle(ChatFormatting.BOLD);
                List<FormattedCharSequence> wrapped = wrapText(font, guardComponent, innerWidth - 4, 2);
                for (FormattedCharSequence seq : wrapped) {
                    lines.add(new TextLine(seq, PADDING + 2, textY, COLOR_YELLOW));
                    textY += lineStep;
                }
            }
            int contentHeight = Math.max(font.lineHeight, textY - bannerStartY - LINE_GAP);
            boxes.add(new BannerBox(
                    PADDING - 2,
                    bannerStartY - 2,
                    innerWidth + 4,
                    contentHeight + 4,
                    SWAP_BANNER_COLOR
            ));
            cursorY = bannerStartY + contentHeight + 2 + SECTION_GAP;
        }

        // 4. Budget warning banner
        if (!model.budgetWarning().isEmpty()) {
            int bannerStartY = cursorY;
            List<FormattedCharSequence> wrapped = wrapText(
                    font,
                    Component.literal(model.budgetWarning()),
                    innerWidth - 4,
                    3
            );
            int contentHeight = wrapped.size() * lineStep - LINE_GAP;
            for (int i = 0; i < wrapped.size(); i++) {
                lines.add(new TextLine(wrapped.get(i), PADDING + 2, cursorY + i * lineStep, COLOR_WHITE));
            }
            boxes.add(new BannerBox(
                    PADDING - 2,
                    bannerStartY - 2,
                    innerWidth + 4,
                    contentHeight + 4,
                    BUDGET_BANNER_COLOR
            ));
            cursorY += contentHeight + 2 + SECTION_GAP;
        }

        // 5. Coin readability box
        int coinsStartY = cursorY;
        String youPayLine = truncateToWidth(font, "You Pay: " + model.youPayFormatted(), innerWidth - 4);
        String youReceiveLine = truncateToWidth(font, "You Receive: " + model.youReceiveFormatted(), innerWidth - 4);
        lines.add(new TextLine(Component.literal(youPayLine).getVisualOrderText(), PADDING + 2, cursorY, COLOR_YOU_PAY));
        cursorY += lineStep;
        lines.add(new TextLine(
                Component.literal(youReceiveLine).getVisualOrderText(),
                PADDING + 2,
                cursorY,
                COLOR_YOU_RECEIVE
        ));
        cursorY += font.lineHeight;
        boxes.add(new BannerBox(
                PADDING - 2,
                coinsStartY - 2,
                innerWidth + 4,
                (cursorY - coinsStartY) + 4,
                COINS_BOX_COLOR
        ));
        cursorY += 2 + SECTION_GAP;

        int maxPanelHeight = Math.max(80, screen.height - 12);
        int maxContentBottomY = maxPanelHeight - PADDING;

        // 5b. Market Intelligence section (valuation, manipulation flags, clickable offer chips)
        List<ChipBox> chipBoxes = new ArrayList<>();
        boolean renderedMarketSection = false;
        if (valuation != null) {
            if (valuation.totalValue() > 0L) {
                if (cursorY + font.lineHeight <= maxContentBottomY) {
                    String baseEst = "Est: " + CoinFormat.formatCoins(valuation.totalValue())
                            + " (Tax " + CoinFormat.formatCoins(valuation.ahTax()) + ")";
                    if (valuation.dataStale()) {
                        String staleTag = " [Stale]";
                        int staleWidth = font.width(staleTag);
                        String fittedBase = innerWidth > staleWidth + 12
                                ? truncateToWidth(font, baseEst, innerWidth - staleWidth)
                                : truncateToWidth(font, baseEst, innerWidth);
                        MutableComponent estLine = Component.literal(fittedBase).withStyle(ChatFormatting.AQUA);
                        if (font.width(fittedBase) + staleWidth <= innerWidth) {
                            estLine.append(Component.literal(staleTag).withStyle(ChatFormatting.YELLOW));
                        }
                        lines.add(new TextLine(estLine.getVisualOrderText(), PADDING, cursorY, COLOR_WHITE));
                    } else {
                        String fittedBase = truncateToWidth(font, baseEst, innerWidth);
                        lines.add(new TextLine(
                                Component.literal(fittedBase).getVisualOrderText(),
                                PADDING,
                                cursorY,
                                COLOR_EST_VALUE
                        ));
                    }
                    cursorY += font.lineHeight;
                    renderedMarketSection = true;
                }

                if (showManipulationWarnings) {
                    Set<String> riskFlags = new LinkedHashSet<>();
                    for (LowballCalculator.ItemValuation itemVal : valuation.items()) {
                        if (itemVal.risk() != null && !itemVal.risk().flags().isEmpty()) {
                            riskFlags.addAll(itemVal.risk().flags());
                        }
                    }
                    if (!riskFlags.isEmpty()) {
                        int gapBeforePill = renderedMarketSection ? (LINE_GAP + 2) : 0;
                        String pillText = "[!] " + String.join(" \u2022 ", riskFlags);
                        List<FormattedCharSequence> wrapped = wrapText(
                                font,
                                Component.literal(pillText).withStyle(ChatFormatting.BOLD),
                                innerWidth - 4,
                                2
                        );
                        int contentHeight = wrapped.size() * lineStep - LINE_GAP;
                        int pillStartY = cursorY + gapBeforePill;
                        if (pillStartY + contentHeight + 2 <= maxContentBottomY) {
                            for (int i = 0; i < wrapped.size(); i++) {
                                lines.add(new TextLine(
                                        wrapped.get(i),
                                        PADDING + 2,
                                        pillStartY + i * lineStep,
                                        COLOR_WHITE
                                ));
                            }
                            int pillColor = riskFlags.contains("LIKELY MANIPULATED")
                                    ? RISK_PILL_DANGER_COLOR
                                    : RISK_PILL_WARN_COLOR;
                            boxes.add(new BannerBox(
                                    PADDING - 2,
                                    pillStartY - 2,
                                    innerWidth + 4,
                                    contentHeight + 4,
                                    pillColor
                            ));
                            cursorY = pillStartY + contentHeight + 2;
                            renderedMarketSection = true;
                        }
                    }
                }

                if (showOfferCalculator && !valuation.offers().isEmpty()) {
                    int gapBeforeChips = renderedMarketSection ? (LINE_GAP + 2) : 0;
                    int chipStartY = cursorY + gapBeforeChips;
                    if (chipStartY + CHIP_HEIGHT <= maxContentBottomY) {
                        int chipCount = Math.min(MAX_OFFER_CHIPS, valuation.offers().size());
                        int totalGap = (chipCount - 1) * CHIP_GAP;
                        int chipWidth = Math.max(24, (innerWidth - totalGap) / chipCount);
                        int chipX = PADDING;
                        for (int i = 0; i < chipCount; i++) {
                            if (chipX + chipWidth > PADDING + innerWidth && i > 0) {
                                break;
                            }
                            LowballCalculator.OfferTier tier = valuation.offers().get(i);
                            int maxTextWidth = Math.max(4, chipWidth - 4);
                            String fittedLabel = selectOfferChipLabel(
                                    tier,
                                    maxTextWidth,
                                    font::width,
                                    font::plainSubstrByWidth
                            );
                            int labelWidth = font.width(fittedLabel);
                            int textRelX = chipX + Math.max(2, (chipWidth - labelWidth) / 2);
                            int textRelY = chipStartY + Math.max(1, (CHIP_HEIGHT - font.lineHeight + 1) / 2);
                            chipBoxes.add(new ChipBox(
                                    chipX,
                                    chipStartY,
                                    chipWidth,
                                    CHIP_HEIGHT,
                                    fittedLabel,
                                    textRelX,
                                    textRelY,
                                    tier
                            ));
                            chipX += chipWidth + CHIP_GAP;
                        }
                        if (!chipBoxes.isEmpty()) {
                            cursorY = chipStartY + CHIP_HEIGHT;
                            renderedMarketSection = true;
                        }
                    }
                }
            } else if (!model.otherItems().isEmpty()) {
                if (cursorY + font.lineHeight <= maxContentBottomY) {
                    String hint = valuation.dataStale()
                            ? "Market: Offline / Loading..."
                            : "Market: No AH price found";
                    String hintText = truncateToWidth(font, hint, innerWidth);
                    lines.add(new TextLine(
                            Component.literal(hintText).getVisualOrderText(),
                            PADDING,
                            cursorY,
                            COLOR_MUTED
                    ));
                    cursorY += font.lineHeight;
                    renderedMarketSection = true;
                }
            }
        }
        if (renderedMarketSection) {
            cursorY += SECTION_GAP;
        }

        // 6. Inspected other items (up to 6, bounded by remaining viewport height)
        List<TradeSummaryFormatter.InspectedTradeItem> items = model.otherItems();
        if (items.isEmpty()) {
            if (cursorY + font.lineHeight <= maxContentBottomY) {
                lines.add(new TextLine(
                        Component.literal(truncateToWidth(font, "No items offered", innerWidth)).getVisualOrderText(),
                        PADDING,
                        cursorY,
                        COLOR_MUTED
                ));
                cursorY += font.lineHeight;
            }
        } else {
            int maxItemsToConsider = Math.min(MAX_ITEMS_SHOWN, items.size());
            int shownCount = 0;
            for (int i = 0; i < maxItemsToConsider; i++) {
                TradeSummaryFormatter.InspectedTradeItem item = items.get(i);
                List<TextLine> itemLines = new ArrayList<>();
                int itemRelY = 0;

                String prefix = item.count() > 1 ? item.count() + "x " : "";
                String itemTitle = truncateToWidth(font, prefix + item.displayName(), innerWidth);
                itemLines.add(new TextLine(
                        Component.literal(itemTitle).getVisualOrderText(),
                        PADDING,
                        itemRelY,
                        COLOR_ITEM_NAME
                ));
                itemRelY += lineStep;

                if (!item.upgradeTags().isEmpty()) {
                    String tagsText = String.join(" \u2022 ", item.upgradeTags());
                    List<FormattedCharSequence> tagLines = wrapText(
                            font,
                            Component.literal(tagsText),
                            innerWidth - 4,
                            2
                    );
                    for (FormattedCharSequence seq : tagLines) {
                        itemLines.add(new TextLine(seq, PADDING + 4, itemRelY, COLOR_UPGRADE_TAG));
                        itemRelY += lineStep;
                    }
                }

                for (ItemFlag flag : item.flags()) {
                    int flagColor = switch (flag.severity()) {
                        case DANGER -> COLOR_FLAG_DANGER;
                        case WARNING -> COLOR_FLAG_WARNING;
                        case INFO -> COLOR_FLAG_INFO;
                    };
                    String rawFlagText = flag.detail().isBlank() ? flag.label() : flag.detail();
                    String flagText = flag.severity() == ItemFlag.Severity.DANGER
                            ? "[!] " + rawFlagText
                            : rawFlagText;
                    List<FormattedCharSequence> flagLines = wrapText(
                            font,
                            Component.literal(flagText),
                            innerWidth - 4,
                            2
                    );
                    for (FormattedCharSequence seq : flagLines) {
                        itemLines.add(new TextLine(seq, PADDING + 4, itemRelY, flagColor));
                        itemRelY += lineStep;
                    }
                }

                int itemContentHeight = itemRelY - LINE_GAP;
                int gapBefore = shownCount > 0 ? (LINE_GAP + 2) : 0;
                int itemBottomY = cursorY + gapBefore + itemContentHeight;
                int reservedMoreHeight = (i < items.size() - 1) ? (LINE_GAP + 2 + font.lineHeight) : 0;
                if (itemBottomY + reservedMoreHeight > maxContentBottomY) {
                    break;
                }

                int itemStartY = cursorY + gapBefore;
                for (TextLine itemLine : itemLines) {
                    lines.add(new TextLine(
                            itemLine.sequence(),
                            itemLine.relX(),
                            itemStartY + itemLine.relY(),
                            itemLine.color()
                    ));
                }
                cursorY = itemBottomY;
                shownCount++;
            }

            int remaining = items.size() - shownCount;
            if (remaining > 0) {
                int moreGap = shownCount > 0 ? (LINE_GAP + 2) : 0;
                if (cursorY + moreGap + font.lineHeight <= maxContentBottomY) {
                    cursorY += moreGap;
                    String moreText = "+ " + remaining + " more item(s)";
                    lines.add(new TextLine(
                            Component.literal(truncateToWidth(font, moreText, innerWidth)).getVisualOrderText(),
                            PADDING,
                            cursorY,
                            COLOR_MORE_ITEMS
                    ));
                    cursorY += font.lineHeight;
                }
            }
        }

        int panelHeight = Math.min(maxPanelHeight, cursorY + PADDING);
        int panelY = Math.max(6, Math.min(topPos, screen.height - panelHeight - 6));

        int borderColor = model.hasUrgentWarning() ? BORDER_URGENT_COLOR : BORDER_NORMAL_COLOR;
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, PANEL_BG_COLOR);
        graphics.outline(panelX, panelY, panelWidth, panelHeight, borderColor);

        for (BannerBox box : boxes) {
            int bx = panelX + box.relX();
            int by = panelY + box.relY();
            graphics.fill(bx, by, bx + box.width(), by + box.height(), box.color());
        }

        for (TextLine line : lines) {
            int ly = panelY + line.relY();
            if (ly + font.lineHeight <= panelY + panelHeight - 2) {
                graphics.text(font, line.sequence(), panelX + line.relX(), ly, line.color());
            }
        }

        List<OfferChipBounds> renderedChips = new ArrayList<>(chipBoxes.size());
        for (ChipBox chip : chipBoxes) {
            int cx = panelX + chip.relX();
            int cy = panelY + chip.relY();
            if (cy + chip.height() <= panelY + panelHeight - 2) {
                graphics.fill(cx, cy, cx + chip.width(), cy + chip.height(), CHIP_BG_COLOR);
                graphics.outline(cx, cy, chip.width(), chip.height(), CHIP_BORDER_COLOR);
                graphics.text(
                        font,
                        Component.literal(chip.label()).getVisualOrderText(),
                        panelX + chip.textRelX(),
                        panelY + chip.textRelY(),
                        COLOR_WHITE
                );
                renderedChips.add(new OfferChipBounds(cx, cy, chip.width(), chip.height(), chip.tier()));
            }
        }
        return List.copyOf(renderedChips);
    }

    private static List<FormattedCharSequence> wrapText(
            Font font,
            Component text,
            int maxWidth,
            int maxLines
    ) {
        int clampedWidth = Math.max(24, maxWidth);
        List<FormattedCharSequence> split = font.split(text, clampedWidth);
        if (split.size() <= maxLines) {
            return split;
        }
        return split.subList(0, maxLines);
    }

    private static String truncateToWidth(Font font, String text, int maxWidth) {
        if (text == null || text.isEmpty() || maxWidth <= 0) {
            return "";
        }
        if (font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int ellipsisWidth = font.width(ellipsis);
        if (maxWidth <= ellipsisWidth) {
            return font.plainSubstrByWidth(text, maxWidth);
        }
        return font.plainSubstrByWidth(text, maxWidth - ellipsisWidth) + ellipsis;
    }

    static String selectOfferChipLabel(
            LowballCalculator.OfferTier tier,
            int maxTextWidth,
            ToIntFunction<String> widthMeasurer,
            BiFunction<String, Integer, String> truncator
    ) {
        String full = "-" + tier.marginPercent() + "% " + tier.formattedOffer();
        if (widthMeasurer.applyAsInt(full) <= maxTextWidth) {
            return full;
        }
        String compact = "-" + tier.marginPercent() + "%" + tier.formattedOffer();
        if (widthMeasurer.applyAsInt(compact) <= maxTextWidth) {
            return compact;
        }
        String offerOnly = tier.formattedOffer();
        if (widthMeasurer.applyAsInt(offerOnly) <= maxTextWidth) {
            return offerOnly;
        }
        return truncator.apply(offerOnly, maxTextWidth);
    }
}
