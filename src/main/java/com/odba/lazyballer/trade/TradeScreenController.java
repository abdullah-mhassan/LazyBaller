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

import com.odba.lazyballer.config.LazyBallerConfig;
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
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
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
    private static volatile String activeCounterparty = null;
    private static volatile String warnedBlacklistCounterparty = null;

    private TradeScreenController() {
    }

    public static Optional<TradeMenuSnapshot> getLatestSnapshot() {
        return Optional.ofNullable(latestSnapshot);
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
            }
            latestOverlayModel = null;
            activeCounterparty = counterparty;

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
                if (!clickConfig.enabled || !clickConfig.tradeSwapShieldEnabled) {
                    return true;
                }

                long now = System.currentTimeMillis();
                if (!SWAP_MONITOR.isAcceptGuarded(now)) {
                    return true;
                }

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
                return true;
            });

            ScreenEvents.afterExtract(screen).register((s, graphics, mouseX, mouseY, partialTick) -> {
                LazyBallerConfig renderConfig = LazyBallerConfig.getInstance();
                if (!renderConfig.enabled) {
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

                if (model != null && (renderConfig.tradeSummaryOverlayEnabled || model.hasUrgentWarning())) {
                    TradeOverlayRenderer.render(graphics, client.font, containerScreen, model);
                }
            });

            ScreenEvents.remove(screen).register(s -> {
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
