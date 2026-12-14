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

package com.odba.lazyballer;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.odba.lazyballer.config.LazyBallerConfig;
import com.odba.lazyballer.core.SkyBlockDetector;
import com.odba.lazyballer.core.VisitorMessageParser;
import com.odba.lazyballer.core.VisitorPromptTracker;
import com.odba.lazyballer.core.ad.AdDeliveryMode;
import com.odba.lazyballer.core.ad.AdTemplateEngine;
import com.odba.lazyballer.core.chat.FocusModeFilter;
import com.odba.lazyballer.core.chat.QuickReplyRegistry;
import com.odba.lazyballer.core.guard.IslandScamDetector;
import com.odba.lazyballer.core.market.CounterOfferParser;
import com.odba.lazyballer.core.market.MarketDataService;
import com.odba.lazyballer.core.market.MarketSnapshot;
import com.odba.lazyballer.core.market.ProfitLedger;
import com.odba.lazyballer.core.market.TradeCompletionParser;
import com.odba.lazyballer.core.trade.CoinFormat;
import com.odba.lazyballer.core.trade.SkyBlockItemData;
import com.odba.lazyballer.core.trade.TradeItemSnapshot;
import com.odba.lazyballer.core.trade.TradeMenuSnapshot;
import com.odba.lazyballer.core.update.ModrinthUpdateClient;
import com.odba.lazyballer.core.update.UpdateInfo;
import com.odba.lazyballer.core.update.UpdateSessionTracker;
import com.odba.lazyballer.core.visitor.BlacklistManager;
import com.odba.lazyballer.core.visitor.MissedVisitorLog;
import com.odba.lazyballer.gui.LazyBallerConfigScreen;
import com.odba.lazyballer.trade.TradeScreenController;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LazyBallerClient implements ClientModInitializer {

    public static final String MOD_ID = "lazyballer";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static final KeyMapping.Category KEY_CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));

    private static KeyMapping acceptKey;
    private static KeyMapping declineKey;
    private static KeyMapping adKey;

    private static final VisitorPromptTracker PROMPT_TRACKER = new VisitorPromptTracker();
    private static final AdTemplateEngine AD_ENGINE = new AdTemplateEngine();
    private static final MissedVisitorLog MISSED_VISITOR_LOG = new MissedVisitorLog();
    private static final ProfitLedger PROFIT_LEDGER = new ProfitLedger();
    private static final ModrinthUpdateClient UPDATE_CLIENT = new ModrinthUpdateClient();
    private static final UpdateSessionTracker UPDATE_TRACKER = new UpdateSessionTracker();
    private static final ExecutorService UPDATE_EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
        Thread t = new Thread(runnable, "lazyballer-update-checker");
        t.setDaemon(true);
        return t;
    });
    private static final ExecutorService MARKET_EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
        Thread t = new Thread(runnable, "lazyballer-market-data");
        t.setDaemon(true);
        return t;
    });

    private static MarketDataService marketDataService;
    private static long lastLoggedTradeSnapshotMs = -1L;
    private static boolean shouldOpenConfig = false;
    private static String pendingChatPrefill = null;

    public static KeyMapping getAcceptKey() {
        return acceptKey;
    }

    public static KeyMapping getDeclineKey() {
        return declineKey;
    }

    public static KeyMapping getAdKey() {
        return adKey;
    }

    public static MarketDataService getMarketDataService() {
        return marketDataService;
    }

    public static void refreshMarketDataIfStale() {
        LazyBallerConfig config = LazyBallerConfig.getInstance();
        if (marketDataService == null || !config.enabled || !config.marketPricesEnabled) {
            return;
        }
        long ttlMillis = Math.max(1L, config.marketCacheTtlMinutes) * 60_000L;
        marketDataService.refreshIfStaleAsync(ttlMillis, MARKET_EXECUTOR)
                .whenComplete((snapshot, throwable) -> {
                    if (throwable != null) {
                        LOGGER.warn("Background market data refresh failed", throwable);
                    }
                });
    }

    @Override
    public void onInitializeClient() {
        // Make sure config is loaded early
        LazyBallerConfig.load();

        Path marketCachePath = FabricLoader.getInstance().getConfigDir().resolve("lazyballer-market-cache.json");
        marketDataService = new MarketDataService(marketCachePath);
        marketDataService.loadCacheOnStartup();
        if (LazyBallerConfig.getInstance().enabled && LazyBallerConfig.getInstance().marketPricesEnabled) {
            refreshMarketDataIfStale();
        }

        acceptKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.lazyballer.accept",
                InputConstants.getKey("key.keyboard.f6").getValue(),
                KEY_CATEGORY));
        declineKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.lazyballer.decline",
                InputConstants.getKey("key.keyboard.f7").getValue(),
                KEY_CATEGORY));
        adKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.lazyballer.ad",
                InputConstants.UNKNOWN.getValue(),
                KEY_CATEGORY));

        TradeScreenController.register();

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommands.literal("lazyballer")
                    .executes(context -> {
                        // Schedule the GUI to open on the next tick
                        // This prevents the chat screen's closing action from immediately closing our
                        // custom screen
                        shouldOpenConfig = true;
                        return Command.SINGLE_SUCCESS;
                    })
                    .then(ClientCommands.literal("update")
                            .executes(context -> {
                                triggerManualUpdateCheck();
                                return Command.SINGLE_SUCCESS;
                            }))
                    .then(ClientCommands.literal("ad")
                            .executes(context -> {
                                triggerAd();
                                return Command.SINGLE_SUCCESS;
                            }))
                    .then(ClientCommands.literal("budget")
                            .then(ClientCommands.argument("amount", StringArgumentType.greedyString())
                                    .executes(context -> {
                                        updateAdBudget(StringArgumentType.getString(context, "amount"));
                                        return Command.SINGLE_SUCCESS;
                                    })))
                    .then(ClientCommands.literal("min")
                            .then(ClientCommands.argument("amount", StringArgumentType.greedyString())
                                    .executes(context -> {
                                        updateAdMin(StringArgumentType.getString(context, "amount"));
                                        return Command.SINGLE_SUCCESS;
                                    })))
                    .then(ClientCommands.literal("rules")
                            .then(ClientCommands.argument("text", StringArgumentType.greedyString())
                                    .executes(context -> {
                                        updateAdRules(StringArgumentType.getString(context, "text"));
                                        return Command.SINGLE_SUCCESS;
                                    })))
                    .then(ClientCommands.literal("focus")
                            .executes(context -> {
                                toggleFocusMode();
                                return Command.SINGLE_SUCCESS;
                            }))
                    .then(ClientCommands.literal("reply")
                            .executes(context -> {
                                listQuickReplies();
                                return Command.SINGLE_SUCCESS;
                            })
                            .then(ClientCommands.argument("name", StringArgumentType.word())
                                    .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                            QuickReplyRegistry.keys(LazyBallerConfig.getInstance().quickReplies),
                                            builder))
                                    .executes(context -> {
                                        triggerQuickReply(StringArgumentType.getString(context, "name"));
                                        return Command.SINGLE_SUCCESS;
                                    })))
                    .then(ClientCommands.literal("missed")
                            .executes(context -> {
                                showMissedVisitors();
                                return Command.SINGLE_SUCCESS;
                            })
                            .then(ClientCommands.literal("clear")
                                    .executes(context -> {
                                        clearMissedVisitors();
                                        return Command.SINGLE_SUCCESS;
                                    })))
                    .then(ClientCommands.literal("blacklist")
                            .executes(context -> {
                                listBlacklist();
                                return Command.SINGLE_SUCCESS;
                            })
                            .then(ClientCommands.literal("add")
                                    .then(ClientCommands.argument("name", StringArgumentType.word())
                                            .executes(context -> {
                                                addToBlacklist(StringArgumentType.getString(context, "name"));
                                                return Command.SINGLE_SUCCESS;
                                            })))
                            .then(ClientCommands.literal("remove")
                                    .then(ClientCommands.argument("name", StringArgumentType.word())
                                            .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                                    BlacklistManager.snapshot(
                                                            LazyBallerConfig.getInstance().blacklistedPlayers),
                                                    builder))
                                            .executes(context -> {
                                                removeFromBlacklist(StringArgumentType.getString(context, "name"));
                                                return Command.SINGLE_SUCCESS;
                                            })))
                            .then(ClientCommands.literal("list")
                                    .executes(context -> {
                                        listBlacklist();
                                        return Command.SINGLE_SUCCESS;
                                    })))
                    .then(ClientCommands.literal("ledger")
                            .executes(context -> {
                                showProfitLedger();
                                return Command.SINGLE_SUCCESS;
                            })
                            .then(ClientCommands.literal("show")
                                    .executes(context -> {
                                        showProfitLedger();
                                        return Command.SINGLE_SUCCESS;
                                    }))
                            .then(ClientCommands.literal("clear")
                                    .executes(context -> {
                                        clearProfitLedger();
                                        return Command.SINGLE_SUCCESS;
                                    }))
                            .then(ClientCommands.literal("buy")
                                    .then(ClientCommands.argument("price", StringArgumentType.word())
                                            .then(ClientCommands.argument("item", StringArgumentType.greedyString())
                                                    .executes(context -> {
                                                        recordManualDeal(
                                                                ProfitLedger.DealType.BUY,
                                                                StringArgumentType.getString(context, "price"),
                                                                StringArgumentType.getString(context, "item")
                                                        );
                                                        return Command.SINGLE_SUCCESS;
                                                    }))))
                            .then(ClientCommands.literal("sell")
                                    .then(ClientCommands.argument("price", StringArgumentType.word())
                                            .then(ClientCommands.argument("item", StringArgumentType.greedyString())
                                                    .executes(context -> {
                                                        recordManualDeal(
                                                                ProfitLedger.DealType.SELL,
                                                                StringArgumentType.getString(context, "price"),
                                                                StringArgumentType.getString(context, "item")
                                                        );
                                                        return Command.SINGLE_SUCCESS;
                                                    })))))
                    .then(ClientCommands.literal("market")
                            .then(ClientCommands.literal("refresh")
                                    .executes(context -> {
                                        triggerManualMarketRefresh();
                                        return Command.SINGLE_SUCCESS;
                                    }))));
        });

        startStartupUpdateCheck();

        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            if (overlay || message == null) {
                return true;
            }
            LazyBallerConfig config = LazyBallerConfig.getInstance();
            if (!config.enabled || !config.focusModeEnabled) {
                return true;
            }
            return FocusModeFilter.shouldAllowMessage(message.getString());
        });

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay || message == null) {
                return;
            }

            LazyBallerConfig config = LazyBallerConfig.getInstance();
            if (!config.enabled) {
                return;
            }

            String rawMessage = message.getString();

            if (config.islandScamGuardEnabled) {
                Optional<IslandScamDetector.ScamAlert> scamAlert = IslandScamDetector.detect(rawMessage);
                if (scamAlert.isPresent()) {
                    IslandScamDetector.ScamAlert alert = scamAlert.get();
                    Minecraft client = Minecraft.getInstance();
                    if (client.player != null) {
                        client.player.playSound(SoundEvents.VILLAGER_NO, 1.0F, 0.7F);
                        String alertLabel = alert.type() == IslandScamDetector.AlertType.COOP_SCAM
                                ? "CO-OP SCAM"
                                : "PARTY WARP";
                        client.player.sendSystemMessage(prefix()
                                .append(Component.literal("[SCAM GUARD] " + alertLabel + " ")
                                        .withStyle(ChatFormatting.RED, ChatFormatting.BOLD))
                                .append(Component.literal(alert.offender() + ": ")
                                        .withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD))
                                .append(Component.literal(alert.reason())
                                        .withStyle(ChatFormatting.RED, ChatFormatting.BOLD)));
                        if (client.gui != null && client.gui.hud != null) {
                            String titleText = alert.type() == IslandScamDetector.AlertType.COOP_SCAM
                                    ? "CO-OP SCAM WARNING!"
                                    : "PARTY WARP WARNING!";
                            client.gui.hud.setTitle(Component.literal(titleText)
                                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
                            client.gui.hud.setSubtitle(Component.literal(alert.offender() + " - " + alert.reason())
                                    .withStyle(ChatFormatting.YELLOW));
                            client.gui.hud.setTimes(5, 100, 15);
                        }
                    }
                }
            }

            if (config.profitLedgerEnabled) {
                Optional<String> completedPlayer = TradeCompletionParser.parseCompletedTradePlayer(rawMessage);
                if (completedPlayer.isPresent()) {
                    String playerName = completedPlayer.get();
                    long now = System.currentTimeMillis();
                    TradeScreenController.getRecentTradeSnapshot(now, 15_000L)
                            .filter(snapshot -> snapshot.counterpartyName().equalsIgnoreCase(playerName))
                            .filter(snapshot -> snapshot.timestampMillis() != lastLoggedTradeSnapshotMs)
                            .ifPresent(snapshot -> {
                                long selfCoins = snapshot.selfSide().coins();
                                long otherCoins = snapshot.otherSide().coins();
                                List<TradeItemSnapshot> otherItems = snapshot.otherSide().items();
                                List<TradeItemSnapshot> selfItems = snapshot.selfSide().items();
                                ProfitLedger.DealRecord logged = null;
                                if (selfCoins > 0L && !otherItems.isEmpty()) {
                                    logged = PROFIT_LEDGER.recordBuy(
                                            summarizeTradeItems(otherItems), selfCoins, playerName, now);
                                } else if (otherCoins > 0L && !selfItems.isEmpty()) {
                                    logged = PROFIT_LEDGER.recordSell(
                                            summarizeTradeItems(selfItems), otherCoins, playerName, now);
                                }
                                if (logged != null) {
                                    lastLoggedTradeSnapshotMs = snapshot.timestampMillis();
                                    Minecraft client = Minecraft.getInstance();
                                    if (client != null && client.player != null) {
                                        String verb = logged.type() == ProfitLedger.DealType.BUY ? "BUY" : "SELL";
                                        client.player.sendSystemMessage(prefix()
                                                .append(Component.literal("Logged " + verb + ": "
                                                                + logged.itemName() + " for "
                                                                + CoinFormat.formatCoins(logged.priceCoins())
                                                                + " with " + playerName)
                                                        .withStyle(ChatFormatting.GREEN)));
                                    }
                                }
                            });
                }
            }

            if (config.counterOfferCalcEnabled) {
                long now = System.currentTimeMillis();
                Minecraft client = Minecraft.getInstance();
                String localIgn = client != null && client.getUser() != null ? client.getUser().getName() : null;
                String recentCounterparty = TradeScreenController.getRecentTradeSnapshot(now, 120_000L)
                        .map(TradeMenuSnapshot::counterpartyName)
                        .orElse(null);
                OptionalLong askedCoins = CounterOfferParser.extractPriceFromChat(
                        rawMessage, localIgn, recentCounterparty);
                if (askedCoins.isPresent()) {
                    TradeScreenController.getRecentTradeValuation(now, 120_000L)
                            .filter(valuation -> valuation.totalItemValue() > 0L)
                            .flatMap(valuation -> CounterOfferParser.evaluate(
                                    askedCoins.getAsLong(), valuation.totalItemValue()))
                            .ifPresent(result -> {
                                if (client != null && client.player != null) {
                                    client.player.sendSystemMessage(prefix()
                                            .append(Component.literal(result.summary())
                                                    .withStyle(result.profitable()
                                                            ? ChatFormatting.GREEN
                                                            : ChatFormatting.RED)));
                                }
                            });
                }
            }

            Optional<String> parsedVisitor = VisitorMessageParser.parseVisitor(rawMessage);
            if (parsedVisitor.isPresent()) {
                String visitorName = parsedVisitor.get();

                Minecraft client = Minecraft.getInstance();
                if (client.player == null) {
                    return;
                }

                VisitorPromptTracker.EnqueueResult result = PROMPT_TRACKER.enqueueVisitor(visitorName);
                if (result == VisitorPromptTracker.EnqueueResult.IGNORED
                        || result == VisitorPromptTracker.EnqueueResult.DUPLICATE) {
                    return;
                }

                if (config.visitorAlertSound) {
                    client.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F, 1.0F);
                }

                boolean blacklisted = BlacklistManager.isBlacklisted(config.blacklistedPlayers, visitorName);

                if (result == VisitorPromptTracker.EnqueueResult.ACTIVATED) {
                    drainKeyClicks();
                    announceActiveVisitor(client, visitorName, blacklisted);
                } else if (result == VisitorPromptTracker.EnqueueResult.QUEUED) {
                    MutableComponent queuedMessage = prefix();
                    if (blacklisted) {
                        queuedMessage.append(Component.literal("[BLACKLISTED] ")
                                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
                    }
                    queuedMessage.append(Component.literal(visitorName)
                                    .withStyle(blacklisted ? ChatFormatting.RED : ChatFormatting.YELLOW))
                            .append(Component.literal(" queued (#" + PROMPT_TRACKER.getQueuedCount() + " waiting)")
                                    .withStyle(ChatFormatting.GRAY));
                    client.player.sendSystemMessage(queuedMessage);
                    client.player.sendSystemMessage(buildVisitorActionsMessage(visitorName));
                }
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) {
                pendingChatPrefill = null;
            }
            if (shouldOpenConfig && client.gui != null) {
                shouldOpenConfig = false;
                client.gui.setScreen(new LazyBallerConfigScreen(null));
            } else if (pendingChatPrefill != null && client.gui != null) {
                String prefill = pendingChatPrefill;
                pendingChatPrefill = null;
                client.gui.setScreen(new ChatScreen(prefill, false));
            }

            if (UPDATE_TRACKER.hasPendingStartupUpdate() && isInHypixelSkyBlock(client)) {
                UPDATE_TRACKER.onSkyBlockEntered()
                        .ifPresent(info -> {
                            if (client.player != null) {
                                client.player.sendSystemMessage(buildUpdateAvailableMessage(info));
                            }
                        });
            }

            if (LazyBallerConfig.getInstance().enabled
                    && client.player != null
                    && client.gui != null
                    && client.gui.screen() == null) {
                if (adKey != null && !adKey.isUnbound() && adKey.consumeClick()) {
                    drainAdKeyClicks();
                    triggerAd();
                }
            } else {
                drainAdKeyClicks();
            }

            if (!PROMPT_TRACKER.isPending()) {
                drainKeyClicks();
                return;
            }

            if (client.player == null) {
                clearActivePrompt(client);
                return;
            }

            if (client.gui != null && client.gui.screen() == null) {
                if (acceptKey != null && !acceptKey.isUnbound() && acceptKey.consumeClick()) {
                    drainKeyClicks();
                    Optional<String> acceptedVisitor = PROMPT_TRACKER.consumeAccept();
                    clearHudTitles(client);
                    if (acceptedVisitor.isPresent()) {
                        client.player.sendSystemMessage(prefix()
                                .append(Component.literal("Warping home!").withStyle(ChatFormatting.GREEN)));
                        if (client.player.connection != null) {
                            client.player.connection.sendCommand("warp home");
                        }
                        announceNextPromotedVisitor(client);
                    }
                    return;
                }

                if (declineKey != null && !declineKey.isUnbound() && declineKey.consumeClick()) {
                    drainKeyClicks();
                    Optional<String> declinedVisitor = PROMPT_TRACKER.consumeDecline();
                    clearHudTitles(client);
                    if (declinedVisitor.isPresent()) {
                        client.player.sendSystemMessage(prefix()
                                .append(Component.literal("Ignored visitor ").withStyle(ChatFormatting.RED))
                                .append(Component.literal(declinedVisitor.get()).withStyle(ChatFormatting.YELLOW)));
                        announceNextPromotedVisitor(client);
                    }
                    return;
                }
            }

            Optional<String> expiredVisitor = PROMPT_TRACKER.tick();
            if (expiredVisitor.isPresent()) {
                drainKeyClicks();
                clearHudTitles(client);
                MISSED_VISITOR_LOG.record(expiredVisitor.get());
                client.player.sendSystemMessage(prefix()
                        .append(Component.literal("Warp command expired for ").withStyle(ChatFormatting.GRAY))
                        .append(Component.literal(expiredVisitor.get()).withStyle(ChatFormatting.YELLOW)));
                announceNextPromotedVisitor(client);
            }
        });
    }

    public static void clearActivePrompt(Minecraft client) {
        PROMPT_TRACKER.clear();
        drainKeyClicks();
        clearHudTitles(client);
    }

    private static void clearHudTitles(Minecraft client) {
        if (client != null && client.gui != null && client.gui.hud != null) {
            client.gui.hud.clearTitles();
        }
    }

    private static void drainKeyClicks() {
        while (acceptKey != null && acceptKey.consumeClick()) {
            // Discard queued clicks outside an active prompt
        }
        while (declineKey != null && declineKey.consumeClick()) {
            // Discard queued clicks outside an active prompt
        }
    }

    private static void drainAdKeyClicks() {
        while (adKey != null && adKey.consumeClick()) {
            // Discard queued clicks when disabled or a screen is open
        }
    }

    private static void announceNextPromotedVisitor(Minecraft client) {
        if (!PROMPT_TRACKER.isPending() || client == null || client.player == null) {
            return;
        }
        String nextVisitor = PROMPT_TRACKER.getVisitorName();
        boolean blacklisted = BlacklistManager.isBlacklisted(
                LazyBallerConfig.getInstance().blacklistedPlayers, nextVisitor);
        announceActiveVisitor(client, nextVisitor, blacklisted);
    }

    private static void announceActiveVisitor(Minecraft client, String visitorName, boolean blacklisted) {
        if (client == null || client.player == null) {
            return;
        }

        String acceptKeyName = acceptKey != null
                ? acceptKey.getTranslatedKeyMessage().getString()
                : "Unbound";
        String declineKeyName = declineKey != null
                ? declineKey.getTranslatedKeyMessage().getString()
                : "Unbound";

        MutableComponent arrivalMessage = prefix();
        if (blacklisted) {
            arrivalMessage.append(Component.literal("[BLACKLISTED] ")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        }
        arrivalMessage.append(Component.literal(visitorName)
                        .withStyle(blacklisted ? ChatFormatting.RED : ChatFormatting.YELLOW))
                .append(Component.literal(" is visiting your island!").withStyle(ChatFormatting.WHITE));
        client.player.sendSystemMessage(arrivalMessage);

        client.player.sendSystemMessage(prefix()
                .append(Component.literal("Press ").withStyle(ChatFormatting.GREEN))
                .append(Component.literal("[" + acceptKeyName + "]")
                        .withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD))
                .append(Component.literal(" to warp home ").withStyle(ChatFormatting.GREEN))
                .append(Component.literal("| ").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal("Press ").withStyle(ChatFormatting.RED))
                .append(Component.literal("[" + declineKeyName + "]")
                        .withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD))
                .append(Component.literal(" to ignore").withStyle(ChatFormatting.RED)));

        client.player.sendSystemMessage(buildVisitorActionsMessage(visitorName));

        if (client.gui != null && client.gui.hud != null) {
            Component title = blacklisted
                    ? Component.literal("[BLACKLISTED] " + visitorName)
                            .withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                    : Component.literal(visitorName)
                            .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
            MutableComponent subtitle = blacklisted
                    ? Component.literal("[BLACKLISTED] ").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                    : Component.empty();
            subtitle.append(Component.literal("[" + acceptKeyName + "] Warp Home  |  [" + declineKeyName + "] Ignore")
                    .withStyle(ChatFormatting.YELLOW));
            client.gui.hud.setTitle(title);
            client.gui.hud.setSubtitle(subtitle);
            client.gui.hud.setTimes(10, 170, 20);
        }
    }

    private static Component buildVisitorActionsMessage(String visitorName) {
        MutableComponent warpHome = Component.literal("[Warp Home]")
                .withStyle(Style.EMPTY
                        .withColor(ChatFormatting.GREEN)
                        .withClickEvent(new ClickEvent.RunCommand("/warp home"))
                        .withHoverEvent(new HoverEvent.ShowText(Component.literal("Run /warp home"))));
        MutableComponent trade = Component.literal("[Trade]")
                .withStyle(Style.EMPTY
                        .withColor(ChatFormatting.AQUA)
                        .withClickEvent(new ClickEvent.SuggestCommand("/trade " + visitorName))
                        .withHoverEvent(new HoverEvent.ShowText(Component.literal("Suggest /trade " + visitorName))));
        MutableComponent kick = Component.literal("[Kick]")
                .withStyle(Style.EMPTY
                        .withColor(ChatFormatting.RED)
                        .withClickEvent(new ClickEvent.RunCommand("/sbkick " + visitorName))
                        .withHoverEvent(new HoverEvent.ShowText(Component.literal("Run /sbkick " + visitorName))));
        MutableComponent blacklist = Component.literal("[Blacklist]")
                .withStyle(Style.EMPTY
                        .withColor(ChatFormatting.DARK_RED)
                        .withClickEvent(new ClickEvent.RunCommand("/lazyballer blacklist add " + visitorName))
                        .withHoverEvent(new HoverEvent.ShowText(Component.literal("Blacklist " + visitorName))));

        Component separator = Component.literal(" | ").withStyle(ChatFormatting.DARK_GRAY);
        return prefix()
                .append(warpHome)
                .append(separator.copy())
                .append(trade)
                .append(separator.copy())
                .append(kick)
                .append(separator)
                .append(blacklist);
    }

    private static void triggerAd() {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            return;
        }

        LazyBallerConfig config = LazyBallerConfig.getInstance();
        String loggedInIgn = client.getUser() != null ? client.getUser().getName() : "";
        AdTemplateEngine.AdResult result = AD_ENGINE.nextAd(config, loggedInIgn);

        switch (result.status()) {
            case NO_TEMPLATES -> client.player.sendSystemMessage(prefix()
                    .append(Component.literal("No ad templates configured.").withStyle(ChatFormatting.RED)));
            case ON_COOLDOWN -> client.player.sendSystemMessage(prefix()
                    .append(Component.literal("Ad cooldown: " + result.remainingCooldownSeconds() + "s remaining.")
                            .withStyle(ChatFormatting.YELLOW)));
            case READY -> {
                if (config.adDeliveryMode == AdDeliveryMode.CLIPBOARD) {
                    if (client.keyboardHandler != null) {
                        client.keyboardHandler.setClipboard(result.message());
                    }
                    client.player.sendSystemMessage(prefix()
                            .append(Component.literal("Ad copied to clipboard!").withStyle(ChatFormatting.GREEN)));
                } else {
                    pendingChatPrefill = result.message();
                }
            }
        }
    }

    private static void updateAdBudget(String rawAmount) {
        String amount = rawAmount != null ? rawAmount.trim() : "";
        LazyBallerConfig config = LazyBallerConfig.getInstance();
        config.adBudget = amount;
        config.sanitize();
        LazyBallerConfig.save();

        Minecraft client = Minecraft.getInstance();
        if (client != null && client.player != null) {
            client.player.sendSystemMessage(prefix()
                    .append(Component.literal("Ad budget set to ").withStyle(ChatFormatting.GREEN))
                    .append(Component.literal(config.adBudget).withStyle(ChatFormatting.YELLOW)));
        }
    }

    private static void updateAdMin(String rawAmount) {
        String amount = rawAmount != null ? rawAmount.trim() : "";
        LazyBallerConfig config = LazyBallerConfig.getInstance();
        config.adMin = amount;
        config.sanitize();
        LazyBallerConfig.save();

        Minecraft client = Minecraft.getInstance();
        if (client != null && client.player != null) {
            client.player.sendSystemMessage(prefix()
                    .append(Component.literal("Ad min set to ").withStyle(ChatFormatting.GREEN))
                    .append(Component.literal(config.adMin).withStyle(ChatFormatting.YELLOW)));
        }
    }

    private static void updateAdRules(String rawText) {
        String rules = rawText != null ? rawText.trim() : "";
        LazyBallerConfig config = LazyBallerConfig.getInstance();
        config.adRules = rules;
        config.sanitize();
        LazyBallerConfig.save();

        Minecraft client = Minecraft.getInstance();
        if (client != null && client.player != null) {
            client.player.sendSystemMessage(prefix()
                    .append(Component.literal("Ad rules set to ").withStyle(ChatFormatting.GREEN))
                    .append(Component.literal(config.adRules).withStyle(ChatFormatting.YELLOW)));
        }
    }

    private static void toggleFocusMode() {
        LazyBallerConfig config = LazyBallerConfig.getInstance();
        config.focusModeEnabled = !config.focusModeEnabled;
        LazyBallerConfig.save();

        Minecraft client = Minecraft.getInstance();
        if (client != null && client.player != null) {
            client.player.sendSystemMessage(prefix()
                    .append(Component.literal("Focus Mode: ").withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(config.focusModeEnabled ? "ON" : "OFF")
                            .withStyle(config.focusModeEnabled ? ChatFormatting.GREEN : ChatFormatting.RED)));
        }
    }

    private static void listQuickReplies() {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            return;
        }

        LazyBallerConfig config = LazyBallerConfig.getInstance();
        List<String> keys = QuickReplyRegistry.keys(config.quickReplies);
        if (keys.isEmpty()) {
            client.player.sendSystemMessage(prefix()
                    .append(Component.literal("No quick replies configured.").withStyle(ChatFormatting.GRAY)));
            return;
        }

        MutableComponent message = prefix()
                .append(Component.literal("Quick replies: ").withStyle(ChatFormatting.WHITE));
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i);
            String preview = QuickReplyRegistry.find(config.quickReplies, key).orElse("");
            if (i > 0) {
                message.append(Component.literal(" "));
            }
            message.append(Component.literal("[" + key + "]")
                    .withStyle(Style.EMPTY
                            .withColor(ChatFormatting.AQUA)
                            .withClickEvent(new ClickEvent.SuggestCommand(preview))
                            .withHoverEvent(new HoverEvent.ShowText(Component.literal(preview)))));
        }
        client.player.sendSystemMessage(message);
    }

    private static void triggerQuickReply(String name) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            return;
        }

        LazyBallerConfig config = LazyBallerConfig.getInstance();
        Optional<String> reply = QuickReplyRegistry.find(config.quickReplies, name);
        if (reply.isPresent()) {
            pendingChatPrefill = reply.get();
        } else {
            client.player.sendSystemMessage(prefix()
                    .append(Component.literal("Unknown quick reply: " + name).withStyle(ChatFormatting.RED)));
        }
    }

    private static void showMissedVisitors() {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            return;
        }

        List<MissedVisitorLog.Entry> entries = MISSED_VISITOR_LOG.entriesNewestFirst();
        if (entries.isEmpty()) {
            client.player.sendSystemMessage(prefix()
                    .append(Component.literal("No missed visitors this session.").withStyle(ChatFormatting.GRAY)));
            return;
        }

        long now = System.currentTimeMillis();
        int limit = Math.min(10, entries.size());
        client.player.sendSystemMessage(prefix()
                .append(Component.literal("Missed visitors (" + entries.size() + " total): ")
                        .withStyle(ChatFormatting.GOLD)));
        for (int i = 0; i < limit; i++) {
            MissedVisitorLog.Entry entry = entries.get(i);
            String age = formatRelativeAge(entry.timestampMillis(), now);
            MutableComponent msgButton = Component.literal("[Msg]")
                    .withStyle(Style.EMPTY
                            .withColor(ChatFormatting.AQUA)
                            .withClickEvent(new ClickEvent.SuggestCommand("/msg " + entry.playerName() + " "))
                            .withHoverEvent(new HoverEvent.ShowText(
                                    Component.literal("Message " + entry.playerName()))));
            client.player.sendSystemMessage(prefix()
                    .append(Component.literal(entry.playerName()).withStyle(ChatFormatting.YELLOW))
                    .append(Component.literal(" (" + age + ") ").withStyle(ChatFormatting.GRAY))
                    .append(msgButton));
        }
    }

    private static void clearMissedVisitors() {
        MISSED_VISITOR_LOG.clear();
        Minecraft client = Minecraft.getInstance();
        if (client != null && client.player != null) {
            client.player.sendSystemMessage(prefix()
                    .append(Component.literal("Cleared missed visitors log.").withStyle(ChatFormatting.GREEN)));
        }
    }

    private static String formatRelativeAge(long timestampMillis, long nowMillis) {
        long diffSeconds = Math.max(0L, (nowMillis - timestampMillis) / 1000L);
        if (diffSeconds < 60L) {
            return diffSeconds + "s ago";
        }
        if (diffSeconds < 3600L) {
            return (diffSeconds / 60L) + "m ago";
        }
        return (diffSeconds / 3600L) + "h ago";
    }

    private static void addToBlacklist(String name) {
        LazyBallerConfig config = LazyBallerConfig.getInstance();
        boolean added = BlacklistManager.add(config.blacklistedPlayers, name);
        if (added) {
            config.sanitize();
            LazyBallerConfig.save();
        }
        Minecraft client = Minecraft.getInstance();
        if (client != null && client.player != null) {
            if (added) {
                client.player.sendSystemMessage(prefix()
                        .append(Component.literal("Added ").withStyle(ChatFormatting.RED))
                        .append(Component.literal(name.trim()).withStyle(ChatFormatting.YELLOW))
                        .append(Component.literal(" to blacklist.").withStyle(ChatFormatting.RED)));
            } else {
                client.player.sendSystemMessage(prefix()
                        .append(Component.literal(name + " is already blacklisted or invalid.")
                                .withStyle(ChatFormatting.GRAY)));
            }
        }
    }

    private static void removeFromBlacklist(String name) {
        LazyBallerConfig config = LazyBallerConfig.getInstance();
        boolean removed = BlacklistManager.remove(config.blacklistedPlayers, name);
        if (removed) {
            config.sanitize();
            LazyBallerConfig.save();
        }
        Minecraft client = Minecraft.getInstance();
        if (client != null && client.player != null) {
            if (removed) {
                client.player.sendSystemMessage(prefix()
                        .append(Component.literal("Removed ").withStyle(ChatFormatting.GREEN))
                        .append(Component.literal(name.trim()).withStyle(ChatFormatting.YELLOW))
                        .append(Component.literal(" from blacklist.").withStyle(ChatFormatting.GREEN)));
            } else {
                client.player.sendSystemMessage(prefix()
                        .append(Component.literal(name + " was not on the blacklist.")
                                .withStyle(ChatFormatting.GRAY)));
            }
        }
    }

    private static void listBlacklist() {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            return;
        }
        List<String> players = BlacklistManager.snapshot(LazyBallerConfig.getInstance().blacklistedPlayers);
        if (players.isEmpty()) {
            client.player.sendSystemMessage(prefix()
                    .append(Component.literal("Blacklist is empty.").withStyle(ChatFormatting.GRAY)));
            return;
        }
        client.player.sendSystemMessage(prefix()
                .append(Component.literal("Blacklisted players (" + players.size() + "): ")
                        .withStyle(ChatFormatting.RED))
                .append(Component.literal(String.join(", ", players)).withStyle(ChatFormatting.YELLOW)));
    }

    private static void showProfitLedger() {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            return;
        }

        long now = System.currentTimeMillis();
        ProfitLedger.LedgerSummary summary = PROFIT_LEDGER.summarize(now);
        ChatFormatting netColor = summary.netProfit() >= 0L ? ChatFormatting.GREEN : ChatFormatting.RED;
        ChatFormatting rateColor = summary.coinsPerHour() >= 0L ? ChatFormatting.GREEN : ChatFormatting.RED;

        client.player.sendSystemMessage(prefix()
                .append(Component.literal("Deals: " + summary.dealCount()).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" | Spent: ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(CoinFormat.formatCoins(summary.totalSpent())).withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(" | Earned: ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(CoinFormat.formatCoins(summary.totalEarned())).withStyle(ChatFormatting.AQUA))
                .append(Component.literal(" | Net: ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(formatSignedCoins(summary.netProfit())).withStyle(netColor))
                .append(Component.literal(" | Rate: ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(formatSignedCoins(summary.coinsPerHour()) + "/hr").withStyle(rateColor)));

        List<ProfitLedger.DealRecord> entries = PROFIT_LEDGER.entriesNewestFirst();
        if (entries.isEmpty()) {
            client.player.sendSystemMessage(prefix()
                    .append(Component.literal("No deals recorded this session.").withStyle(ChatFormatting.GRAY)));
            return;
        }

        int limit = Math.min(10, entries.size());
        for (int i = 0; i < limit; i++) {
            ProfitLedger.DealRecord deal = entries.get(i);
            boolean isBuy = deal.type() == ProfitLedger.DealType.BUY;
            String itemName = deal.itemName().isBlank() ? "Item" : deal.itemName();
            MutableComponent line = prefix()
                    .append(Component.literal(isBuy ? "[BUY] " : "[SELL] ")
                            .withStyle(isBuy ? ChatFormatting.RED : ChatFormatting.GREEN, ChatFormatting.BOLD))
                    .append(Component.literal(itemName).withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(" for " + CoinFormat.formatCoins(deal.priceCoins()))
                            .withStyle(ChatFormatting.YELLOW));
            if (!deal.counterparty().isBlank()) {
                line.append(Component.literal(" (" + deal.counterparty() + ")").withStyle(ChatFormatting.AQUA));
            }
            line.append(Component.literal(" - " + formatRelativeAge(deal.timestampMillis(), now))
                    .withStyle(ChatFormatting.GRAY));
            client.player.sendSystemMessage(line);
        }
    }

    private static void clearProfitLedger() {
        PROFIT_LEDGER.clear();
        Minecraft client = Minecraft.getInstance();
        if (client != null && client.player != null) {
            client.player.sendSystemMessage(prefix()
                    .append(Component.literal("Cleared session profit ledger.").withStyle(ChatFormatting.GREEN)));
        }
    }

    private static void recordManualDeal(ProfitLedger.DealType type, String rawPrice, String rawItem) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            return;
        }

        OptionalLong parsedPrice = CoinFormat.parseCoins(rawPrice);
        if (parsedPrice.isEmpty() || parsedPrice.getAsLong() <= 0L) {
            client.player.sendSystemMessage(prefix()
                    .append(Component.literal("Invalid price: " + rawPrice + " (e.g. 50m, 1.5b, 500k)")
                            .withStyle(ChatFormatting.RED)));
            return;
        }

        String itemName = rawItem != null ? rawItem.trim() : "";
        if (itemName.isEmpty()) {
            client.player.sendSystemMessage(prefix()
                    .append(Component.literal("Item name cannot be empty.").withStyle(ChatFormatting.RED)));
            return;
        }

        long now = System.currentTimeMillis();
        long price = parsedPrice.getAsLong();
        if (type == ProfitLedger.DealType.BUY) {
            PROFIT_LEDGER.recordBuy(itemName, price, "", now);
        } else {
            PROFIT_LEDGER.recordSell(itemName, price, "", now);
        }

        String verb = type == ProfitLedger.DealType.BUY ? "BUY" : "SELL";
        client.player.sendSystemMessage(prefix()
                .append(Component.literal("Logged " + verb + ": " + itemName + " for " + CoinFormat.formatCoins(price))
                        .withStyle(ChatFormatting.GREEN)));
    }

    private static void triggerManualMarketRefresh() {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            return;
        }
        if (marketDataService == null) {
            client.player.sendSystemMessage(prefix()
                    .append(Component.literal("Market data service is not initialized.")
                            .withStyle(ChatFormatting.RED)));
            return;
        }

        client.player.sendSystemMessage(prefix()
                .append(Component.literal("Refreshing market data...").withStyle(ChatFormatting.GRAY)));

        marketDataService.forceRefreshAsync(MARKET_EXECUTOR)
                .whenComplete((optSnapshot, throwable) -> {
                    try {
                        client.execute(() -> {
                            if (client.player == null) {
                                return;
                            }
                            if (throwable == null
                                    && optSnapshot != null
                                    && optSnapshot.isPresent()
                                    && !optSnapshot.get().stale()) {
                                MarketSnapshot snap = optSnapshot.get();
                                client.player.sendSystemMessage(prefix()
                                        .append(Component.literal("Market data refreshed ("
                                                        + snap.lowestBins().size() + " BINs, "
                                                        + snap.bazaarPrices().size() + " Bazaar)")
                                                .withStyle(ChatFormatting.GREEN)));
                            } else {
                                if (throwable != null) {
                                    LOGGER.warn("Manual market data refresh failed", throwable);
                                }
                                client.player.sendSystemMessage(prefix()
                                        .append(Component.literal("Market refresh failed - using cached/offline data")
                                                .withStyle(ChatFormatting.YELLOW)));
                            }
                        });
                    } catch (RuntimeException e) {
                        LOGGER.warn("Failed to deliver manual market refresh result", e);
                    }
                });
    }

    private static String summarizeTradeItems(List<TradeItemSnapshot> items) {
        if (items == null || items.isEmpty()) {
            return "Item";
        }
        if (items.size() == 1) {
            SkyBlockItemData first = items.get(0).item();
            String name = VisitorMessageParser.stripFormatting(first.displayName()).trim();
            if (name.isEmpty()) {
                name = first.skyblockId().trim();
            }
            if (name.isEmpty()) {
                name = "Item";
            }
            return first.count() > 1 ? first.count() + "x " + name : name;
        }
        return items.size() + " items";
    }

    private static String formatSignedCoins(long amount) {
        if (amount > 0L) {
            return "+" + CoinFormat.formatCoins(amount);
        }
        return CoinFormat.formatCoins(amount);
    }

    private static void startStartupUpdateCheck() {
        LazyBallerConfig config = LazyBallerConfig.getInstance();
        if (!config.checkForUpdates || !UPDATE_TRACKER.beginStartupCheck()) {
            return;
        }

        String modVersion = currentModVersion();
        String minecraftVersion = currentMinecraftVersion();
        boolean includeBetas = config.notifyBetaUpdates;

        UPDATE_CLIENT.checkAsync(modVersion, minecraftVersion, includeBetas, UPDATE_EXECUTOR)
                .whenComplete((result, throwable) -> {
                    if (throwable != null) {
                        LOGGER.warn("Failed to check for LazyBaller updates", throwable);
                        return;
                    }
                    if (result == null || result.status() == ModrinthUpdateClient.CheckStatus.FAILED) {
                        LOGGER.warn("Failed to check for LazyBaller updates: {}",
                                result != null ? result.errorMessage() : "empty result");
                        return;
                    }
                    if (result.status() == ModrinthUpdateClient.CheckStatus.UP_TO_DATE) {
                        LOGGER.info("LazyBaller {} is up to date for MC {}.", modVersion, minecraftVersion);
                        return;
                    }
                    result.updateInfo().ifPresent(info -> LOGGER.info(
                            "LazyBaller update available: {} ({})",
                            info.versionNumber(),
                            info.versionType()
                    ));

                    Minecraft mc = Minecraft.getInstance();
                    if (mc == null) {
                        UPDATE_TRACKER.onStartupCheckCompleted(result, false);
                        return;
                    }

                    try {
                        mc.execute(() -> {
                            boolean inSkyBlock = isInHypixelSkyBlock(mc);
                            UPDATE_TRACKER.onStartupCheckCompleted(result, inSkyBlock)
                                    .ifPresent(info -> {
                                        if (mc.player != null) {
                                            mc.player.sendSystemMessage(buildUpdateAvailableMessage(info));
                                        }
                                    });
                        });
                    } catch (RuntimeException e) {
                        LOGGER.warn("Failed to deliver LazyBaller startup update notice", e);
                    }
                });
    }

    private static boolean isInHypixelSkyBlock(Minecraft client) {
        if (client == null || client.player == null || client.level == null || client.player.connection == null) {
            return false;
        }
        Objective sidebar = client.level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
        if (sidebar == null) {
            return false;
        }
        return SkyBlockDetector.isInHypixelSkyBlock(
                sidebar.getName(),
                sidebar.getDisplayName().getString(),
                client.player.connection.serverBrand()
        );
    }

    private static void triggerManualUpdateCheck() {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            return;
        }

        if (!UPDATE_TRACKER.tryBeginManualCheck()) {
            client.player.sendSystemMessage(prefix()
                    .append(Component.literal("Already checking for updates...").withStyle(ChatFormatting.GRAY)));
            return;
        }

        try {
            client.player.sendSystemMessage(prefix()
                    .append(Component.literal("Checking for updates...").withStyle(ChatFormatting.GRAY)));

            String modVersion = currentModVersion();
            String minecraftVersion = currentMinecraftVersion();
            boolean includeBetas = LazyBallerConfig.getInstance().notifyBetaUpdates;

            UPDATE_CLIENT.checkAsync(modVersion, minecraftVersion, includeBetas, UPDATE_EXECUTOR)
                    .whenComplete((result, throwable) -> {
                        try {
                            client.execute(() -> {
                                try {
                                    handleManualUpdateResult(client, modVersion, result, throwable);
                                } finally {
                                    UPDATE_TRACKER.endManualCheck();
                                }
                            });
                        } catch (RuntimeException e) {
                            UPDATE_TRACKER.endManualCheck();
                            LOGGER.warn("Failed to deliver manual LazyBaller update result", e);
                        }
                    });
        } catch (RuntimeException e) {
            UPDATE_TRACKER.endManualCheck();
            LOGGER.warn("Failed to start manual LazyBaller update check", e);
        }
    }

    private static void handleManualUpdateResult(
            Minecraft client,
            String currentVersion,
            ModrinthUpdateClient.CheckResult result,
            Throwable throwable
    ) {
        if (throwable != null) {
            LOGGER.warn("Manual LazyBaller update check failed", throwable);
            if (client.player != null) {
                client.player.sendSystemMessage(prefix()
                        .append(Component.literal("Could not check for updates right now.")
                                .withStyle(ChatFormatting.RED)));
            }
            return;
        }

        if (result == null || result.status() == ModrinthUpdateClient.CheckStatus.FAILED) {
            LOGGER.warn("Manual LazyBaller update check failed: {}",
                    result != null ? result.errorMessage() : "empty result");
            if (client.player != null) {
                client.player.sendSystemMessage(prefix()
                        .append(Component.literal("Could not check for updates right now.")
                                .withStyle(ChatFormatting.RED)));
            }
            return;
        }

        if (result.status() == ModrinthUpdateClient.CheckStatus.UPDATE_AVAILABLE) {
            if (result.updateInfo().isPresent()) {
                if (client.player != null) {
                    client.player.sendSystemMessage(buildUpdateAvailableMessage(result.updateInfo().get()));
                }
            } else {
                LOGGER.warn("Manual LazyBaller update check returned UPDATE_AVAILABLE without update details");
                if (client.player != null) {
                    client.player.sendSystemMessage(prefix()
                            .append(Component.literal("Could not check for updates right now.")
                                    .withStyle(ChatFormatting.RED)));
                }
            }
            return;
        }

        if (client.player != null) {
            client.player.sendSystemMessage(prefix()
                    .append(Component.literal("You are up to date (").withStyle(ChatFormatting.GREEN))
                    .append(Component.literal(currentVersion).withStyle(ChatFormatting.YELLOW))
                    .append(Component.literal(").").withStyle(ChatFormatting.GREEN)));
        }
    }

    private static Component buildUpdateAvailableMessage(UpdateInfo info) {
        String lead = info.isPreRelease() ? "A new beta version (" : "A new version (";
        String version = info.versionNumber() != null && !info.versionNumber().isBlank()
                ? info.versionNumber()
                : "unknown";
        MutableComponent downloadLink = Component.literal("[Download]")
                .withStyle(Style.EMPTY
                        .withColor(ChatFormatting.AQUA)
                        .withBold(true)
                        .withUnderlined(true)
                        .withClickEvent(new ClickEvent.OpenUrl(safeUri(info.downloadUrl())))
                        .withHoverEvent(new HoverEvent.ShowText(
                                Component.literal("Click to open on Modrinth"))));
        return prefix()
                .append(Component.literal(lead).withStyle(ChatFormatting.GREEN))
                .append(Component.literal(version).withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(") is available! ").withStyle(ChatFormatting.GREEN))
                .append(downloadLink);
    }

    private static URI safeUri(String rawUrl) {
        if (rawUrl != null && !rawUrl.isBlank()) {
            try {
                URI parsed = URI.create(rawUrl.trim());
                String scheme = parsed.getScheme();
                if ("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme)) {
                    return parsed;
                }
            } catch (IllegalArgumentException ignored) {
                // Fall back to default Modrinth versions page below
            }
        }
        return URI.create(UpdateInfo.DEFAULT_VERSIONS_URL);
    }

    private static String currentModVersion() {
        return FabricLoader.getInstance()
                .getModContainer(MOD_ID)
                .map(container -> container.getMetadata().getVersion().getFriendlyString())
                .orElse("0.0.0");
    }

    private static String currentMinecraftVersion() {
        return FabricLoader.getInstance()
                .getModContainer("minecraft")
                .map(container -> container.getMetadata().getVersion().getFriendlyString())
                .orElse("");
    }

    private static MutableComponent prefix() {
        return Component.empty()
                .append(Component.literal("[LazyBaller] ").withStyle(ChatFormatting.GOLD));
    }
}
