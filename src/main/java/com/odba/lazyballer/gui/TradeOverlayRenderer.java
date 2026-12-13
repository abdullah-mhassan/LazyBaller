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

import com.odba.lazyballer.core.trade.ItemFlag;
import com.odba.lazyballer.core.trade.TradeSummaryFormatter;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class TradeOverlayRenderer {

    private static final int CONTAINER_WIDTH = 176;
    private static final int PADDING = 6;
    private static final int SECTION_GAP = 4;
    private static final int LINE_GAP = 2;
    private static final int MAX_SWAP_ALERTS = 3;
    private static final int MAX_ITEMS_SHOWN = 6;

    private static final int PANEL_BG_COLOR = 0xD811151E;
    private static final int BORDER_URGENT_COLOR = 0xFFCC2222;
    private static final int BORDER_NORMAL_COLOR = 0xFF3A455A;

    private static final int BLACKLIST_BANNER_COLOR = 0xCCAA1111;
    private static final int SWAP_BANNER_COLOR = 0xCC991111;
    private static final int BUDGET_BANNER_COLOR = 0xCC995500;
    private static final int COINS_BOX_COLOR = 0x881A2230;

    private static final int COLOR_WHITE = 0xFFFFFFFF;
    private static final int COLOR_COUNTERPARTY = 0xFFD8DEE9;
    private static final int COLOR_YELLOW = 0xFFFFFF55;
    private static final int COLOR_YOU_PAY = 0xFFFF9944;
    private static final int COLOR_YOU_RECEIVE = 0xFF55FF55;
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

    private TradeOverlayRenderer() {
    }

    public static void render(
            GuiGraphicsExtractor graphics,
            Font font,
            ContainerScreen screen,
            TradeSummaryFormatter.TradeOverlayModel model
    ) {
        if (graphics == null || font == null || screen == null || model == null) {
            return;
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

        // 6. Inspected other items (up to 6, bounded by remaining viewport height)
        List<TradeSummaryFormatter.InspectedTradeItem> items = model.otherItems();
        if (items.isEmpty()) {
            lines.add(new TextLine(
                    Component.literal(truncateToWidth(font, "No items offered", innerWidth)).getVisualOrderText(),
                    PADDING,
                    cursorY,
                    COLOR_MUTED
            ));
            cursorY += font.lineHeight;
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
}
