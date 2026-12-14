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

import com.odba.lazyballer.LazyBallerClient;
import com.odba.lazyballer.config.LazyBallerConfig;
import com.odba.lazyballer.core.market.LowballCalculator;
import com.odba.lazyballer.core.market.MarketDataService;
import com.odba.lazyballer.core.market.MarketSnapshot;
import com.odba.lazyballer.core.trade.BudgetGuard;
import com.odba.lazyballer.core.trade.SkyBlockItemData;
import com.odba.lazyballer.core.trade.TradeMenuParser;
import com.odba.lazyballer.core.trade.TradeMenuSnapshot;
import com.odba.lazyballer.core.trade.TradeSummaryFormatter;
import com.odba.lazyballer.core.trade.TradeSwapMonitor;
import com.odba.lazyballer.core.visitor.BlacklistManager;
import com.odba.lazyballer.gui.TradeOverlayRenderer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.Slot;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class TradeScreenController {

    private static final int CONTAINER_WIDTH = 176;
    private static final int TRADE_SLOT_LIMIT = 36;

    private static final TradeSwapMonitor SWAP_MONITOR = new TradeSwapMonitor();

    private static boolean registered = false;
    private static volatile TradeMenuSnapshot latestSnapshot = null;
    private static volatile TradeSummaryFormatter.TradeOverlayModel latestOverlayModel = null;
    private static volatile LowballCalculator.TradeValuation latestValuation = null;
    private static volatile long latestValuationTimestampMs = 0L;
    private static volatile TradeMenuSnapshot lastCompletedCandidateSnapshot = null;
    private static volatile long lastSnapshotTimestampMs = 0L;
    private static volatile List<TradeOverlayRenderer.OfferChipBounds> activeOfferChips = List.of();
    private static volatile String activeCounterparty = null;
    private static volatile String warnedBlacklistCounterparty = null;

    private TradeScreenController() {
    }

    public static Optional<TradeMenuSnapshot> getLatestSnapshot() {
        return Optional.ofNullable(latestSnapshot);
    }

    public static Optional<LowballCalculator.TradeValuation> getRecentTradeValuation(long nowMillis, long maxAgeMillis) {
        LowballCalculator.TradeValuation valuation = latestValuation;
        if (valuation == null || maxAgeMillis < 0L) {
            return Optional.empty();
        }
        long age = nowMillis - latestValuationTimestampMs;
        if (age < 0L || age > maxAgeMillis) {
            return Optional.empty();
        }
        return Optional.of(valuation);
    }

    public static Optional<TradeMenuSnapshot> getRecentTradeSnapshot(long nowMillis, long maxAgeMillis) {
        TradeMenuSnapshot snapshot = lastCompletedCandidateSnapshot;
        if (snapshot == null || maxAgeMillis < 0L) {
            return Optional.empty();
        }
        long age = nowMillis - lastSnapshotTimestampMs;
        if (age < 0L || age > maxAgeMillis) {
            return Optional.empty();
        }
        return Optional.of(snapshot);
    }

    static boolean hasManipulationRisk(LowballCalculator.TradeValuation valuation) {
        if (valuation == null) {
            return false;
        }
        for (LowballCalculator.ItemValuation itemVal : valuation.items()) {
            if (itemVal.risk() != null && (itemVal.risk().isRisky() || !itemVal.risk().flags().isEmpty())) {
                return true;
            }
        }
        return false;
    }

    static boolean shouldRenderOverlay(
            boolean tradeSummaryOverlayEnabled,
            TradeSummaryFormatter.TradeOverlayModel model,
            boolean marketPricesEnabled,
            boolean manipulationDetectorEnabled,
            LowballCalculator.TradeValuation valuation
    ) {
        if (model == null) {
            return false;
        }
        return tradeSummaryOverlayEnabled
                || model.hasUrgentWarning()
                || (marketPricesEnabled && manipulationDetectorEnabled && hasManipulationRisk(valuation));
    }

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            LazyBallerConfig config = LazyBallerConfig.getInstance();
            if (!(screen instanceof ContainerScreen containerScreen)
                    || !config.enabled
                    || containerScreen.getMenu().getRowCount() < 5) {
                return;
            }

            Optional<String> parsedCounterparty = TradeMenuParser.parseCounterpartyName(screen.getTitle().getString());
            if (parsedCounterparty.isEmpty()) {
                return;
            }

            String counterparty = parsedCounterparty.get();
            boolean counterpartyChanged = activeCounterparty == null
                    || !activeCounterparty.equalsIgnoreCase(counterparty);
            if (counterpartyChanged) {
                SWAP_MONITOR.reset();
                latestSnapshot = null;
                latestValuation = null;
                latestValuationTimestampMs = 0L;
            }
            latestOverlayModel = null;
            activeOfferChips = List.of();
            activeCounterparty = counterparty;

            if (config.marketPricesEnabled) {
                LazyBallerClient.refreshMarketDataIfStale();
            }

            if (!counterparty.equalsIgnoreCase(warnedBlacklistCounterparty)) {
                warnedBlacklistCounterparty = counterparty;
                if (config.blacklistTradeWarningEnabled
                        && BlacklistManager.isBlacklisted(config.blacklistedPlayers, counterparty)
                        && client.player != null) {
                    client.player.playSound(SoundEvents.VILLAGER_NO, 1.0F, 0.8F);
                    client.player.sendSystemMessage(Component.literal(
                                    "[LazyBaller] WARNING: " + counterparty + " is on your BLACKLIST!")
                            .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
                }
            }

            ScreenEvents.afterTick(screen).register(s -> syncTradeState(client, containerScreen, counterparty));

            ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> {
                syncTradeState(client, containerScreen, counterparty);
                LazyBallerConfig clickConfig = LazyBallerConfig.getInstance();
                if (!clickConfig.enabled) {
                    return true;
                }

                long now = System.currentTimeMillis();
                if (clickConfig.tradeSwapShieldEnabled && SWAP_MONITOR.isAcceptGuarded(now)) {
                    int rows = containerScreen.getMenu().getRowCount();
                    int imageHeight = 114 + rows * 18;
                    int leftPos = (containerScreen.width - CONTAINER_WIDTH) / 2;
                    int topPos = (containerScreen.height - imageHeight) / 2;

                    for (Slot slot : containerScreen.getMenu().slots) {
                        if (slot.index == TradeMenuParser.ACCEPT_SLOT) {
                            int slotLeft = leftPos + slot.x;
                            int slotTop = topPos + slot.y;
                            if (event.x() >= slotLeft - 1
                                    && event.x() < slotLeft + 17
                                    && event.y() >= slotTop - 1
                                    && event.y() < slotTop + 17
                                    && TradeMenuParser.isAcceptSlot(
                                            slot.index,
                                            slot.getItem().getHoverName().getString()
                                    )) {
                                if (client.player != null) {
                                    client.player.playSound(SoundEvents.VILLAGER_NO, 0.8F, 1.2F);
                                }
                                return false;
                            }
                            break;
                        }
                    }
                }

                if (clickConfig.marketPricesEnabled && clickConfig.offerCalculatorEnabled) {
                    for (TradeOverlayRenderer.OfferChipBounds chip : activeOfferChips) {
                        if (event.x() >= chip.x()
                                && event.x() < chip.x() + chip.width()
                                && event.y() >= chip.y()
                                && event.y() < chip.y() + chip.height()) {
                            String draft = chip.tier().chatDraft();
                            if (client.keyboardHandler != null) {
                                client.keyboardHandler.setClipboard(draft);
                            }
                            if (client.player != null) {
                                client.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.6F, 1.2F);
                                MutableComponent prefillButton = Component.literal("[Pre-fill in Chat]")
                                        .withStyle(Style.EMPTY
                                                .withColor(ChatFormatting.AQUA)
                                                .withBold(true)
                                                .withUnderlined(true)
                                                .withClickEvent(new ClickEvent.SuggestCommand(draft))
                                                .withHoverEvent(new HoverEvent.ShowText(
                                                        Component.literal("Click to pre-fill: " + draft))));
                                client.player.sendSystemMessage(Component.literal("[LazyBaller] ")
                                        .withStyle(ChatFormatting.GOLD)
                                        .append(Component.literal("Copied offer ("
                                                        + chip.tier().formattedOffer() + "): ")
                                                .withStyle(ChatFormatting.GREEN))
                                        .append(prefillButton));
                            }
                            return false;
                        }
                    }
                }

                return true;
            });

            ScreenEvents.afterBackground(screen).register((s, graphics, mouseX, mouseY, partialTick) -> {
                LazyBallerConfig renderConfig = LazyBallerConfig.getInstance();
                if (!renderConfig.enabled) {
                    activeOfferChips = List.of();
                    return;
                }

                long now = System.currentTimeMillis();
                TradeSummaryFormatter.TradeOverlayModel model = latestOverlayModel;
                if (model == null && latestSnapshot != null) {
                    model = buildOverlayModel(latestSnapshot, counterparty, renderConfig, now);
                    latestOverlayModel = model;
                } else if (model != null) {
                    model = refreshOverlayTimers(model, renderConfig, now);
                    latestOverlayModel = model;
                }

                LowballCalculator.TradeValuation valuation = renderConfig.marketPricesEnabled
                        ? latestValuation
                        : null;
                if (shouldRenderOverlay(
                        renderConfig.tradeSummaryOverlayEnabled,
                        model,
                        renderConfig.marketPricesEnabled,
                        renderConfig.manipulationDetectorEnabled,
                        valuation)) {
                    activeOfferChips = TradeOverlayRenderer.render(
                            graphics,
                            client.font,
                            containerScreen,
                            model,
                            valuation,
                            renderConfig.manipulationDetectorEnabled,
                            renderConfig.offerCalculatorEnabled
                    );
                } else {
                    activeOfferChips = List.of();
                }
            });

            ScreenEvents.remove(screen).register(s -> {
                activeOfferChips = List.of();
                SWAP_MONITOR.reset();
                latestSnapshot = null;
                latestOverlayModel = null;
                activeCounterparty = null;
                warnedBlacklistCounterparty = null;
            });
        });
    }

    private static void syncTradeState(
            Minecraft client,
            ContainerScreen containerScreen,
            String counterparty
    ) {
        LazyBallerConfig config = LazyBallerConfig.getInstance();
        if (!config.enabled) {
            latestSnapshot = null;
            latestOverlayModel = null;
            latestValuation = null;
            latestValuationTimestampMs = 0L;
            activeOfferChips = List.of();
            return;
        }

        long now = System.currentTimeMillis();
        Map<Integer, SkyBlockItemData> slotMap = new HashMap<>();
        for (Slot slot : containerScreen.getMenu().slots) {
            if (slot.index >= 0 && slot.index < TRADE_SLOT_LIMIT) {
                SkyBlockItemData extracted = SkyBlockItemExtractor.extract(slot.getItem());
                if (extracted != null) {
                    slotMap.put(slot.index, extracted);
                }
            }
        }

        TradeMenuSnapshot snapshot = TradeMenuParser.parse(counterparty, slotMap, now);
        latestSnapshot = snapshot;
        lastCompletedCandidateSnapshot = snapshot;
        lastSnapshotTimestampMs = now;

        if (config.marketPricesEnabled) {
            MarketDataService marketService = LazyBallerClient.getMarketDataService();
            MarketSnapshot market = marketService != null
                    ? marketService.currentSnapshot().orElse(null)
                    : null;
            latestValuation = LowballCalculator.calculateTradeOffer(
                    snapshot,
                    market,
                    List.of(config.offerMarginLow, config.offerMarginMid, config.offerMarginHigh)
            );
            latestValuationTimestampMs = now;
        } else {
            latestValuation = null;
            latestValuationTimestampMs = 0L;
        }

        TradeSwapMonitor.TradeUpdateResult update = SWAP_MONITOR.update(snapshot);
        if (config.tradeSwapShieldEnabled && update.criticalAlert() && client.player != null) {
            client.player.playSound(SoundEvents.VILLAGER_NO, 1.0F, 0.7F);
            MutableComponent alertMessage = Component.literal(
                            "[LazyBaller] TRADE ALERT (" + counterparty + "): ")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
            List<TradeSwapMonitor.TradeChange> changes = update.changes();
            for (int i = 0; i < changes.size(); i++) {
                if (i > 0) {
                    alertMessage.append(Component.literal(" | ").withStyle(ChatFormatting.DARK_RED));
                }
                alertMessage.append(Component.literal(changes.get(i).summary())
                        .withStyle(ChatFormatting.YELLOW));
            }
            client.player.sendSystemMessage(alertMessage);
        }

        latestOverlayModel = buildOverlayModel(snapshot, counterparty, config, now);
    }

    private static TradeSummaryFormatter.TradeOverlayModel buildOverlayModel(
            TradeMenuSnapshot snapshot,
            String counterparty,
            LazyBallerConfig config,
            long nowMillis
    ) {
        boolean blacklisted = config.blacklistTradeWarningEnabled
                && BlacklistManager.isBlacklisted(config.blacklistedPlayers, counterparty);
        Optional<BudgetGuard.BudgetWarning> budgetWarning = BudgetGuard.evaluate(
                snapshot.selfSide().coins(),
                config.adBudget,
                config.maxSpendPercent,
                config.maxSpendGuardEnabled
        );
        List<String> swapAlerts = config.tradeSwapShieldEnabled
                ? SWAP_MONITOR.activeAlerts(nowMillis)
                : List.of();
        long guardRemainingMs = config.tradeSwapShieldEnabled
                ? SWAP_MONITOR.remainingGuardMillis(nowMillis)
                : 0L;

        return TradeSummaryFormatter.build(
                snapshot,
                blacklisted,
                swapAlerts,
                guardRemainingMs,
                budgetWarning,
                config.itemInspectorEnabled
        );
    }

    private static TradeSummaryFormatter.TradeOverlayModel refreshOverlayTimers(
            TradeSummaryFormatter.TradeOverlayModel current,
            LazyBallerConfig config,
            long nowMillis
    ) {
        List<String> swapAlerts = config.tradeSwapShieldEnabled
                ? SWAP_MONITOR.activeAlerts(nowMillis)
                : List.of();
        long guardRemainingMs = config.tradeSwapShieldEnabled
                ? SWAP_MONITOR.remainingGuardMillis(nowMillis)
                : 0L;
        if (guardRemainingMs == current.acceptGuardRemainingMs() && swapAlerts.equals(current.swapAlerts())) {
            return current;
        }
        return new TradeSummaryFormatter.TradeOverlayModel(
                current.counterpartyName(),
                current.blacklisted(),
                swapAlerts,
                guardRemainingMs,
                current.budgetWarning(),
                current.youPayFormatted(),
                current.youReceiveFormatted(),
                current.otherItems()
        );
    }
}
