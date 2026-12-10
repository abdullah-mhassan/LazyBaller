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
import com.odba.lazyballer.config.LazyBallerConfig;
import com.odba.lazyballer.core.SkyBlockDetector;
import com.odba.lazyballer.core.VisitorMessageParser;
import com.odba.lazyballer.core.VisitorPromptTracker;
import com.odba.lazyballer.core.update.ModrinthUpdateClient;
import com.odba.lazyballer.core.update.UpdateInfo;
import com.odba.lazyballer.core.update.UpdateSessionTracker;
import com.odba.lazyballer.gui.LazyBallerConfigScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LazyBallerClient implements ClientModInitializer {

    public static final String MOD_ID = "lazyballer";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static final KeyMapping.Category KEY_CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));

    private static KeyMapping acceptKey;
    private static KeyMapping declineKey;

    private static final VisitorPromptTracker PROMPT_TRACKER = new VisitorPromptTracker();
    private static final ModrinthUpdateClient UPDATE_CLIENT = new ModrinthUpdateClient();
    private static final UpdateSessionTracker UPDATE_TRACKER = new UpdateSessionTracker();
    private static final ExecutorService UPDATE_EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
        Thread t = new Thread(runnable, "lazyballer-update-checker");
        t.setDaemon(true);
        return t;
    });

    private static boolean shouldOpenConfig = false;

    public static KeyMapping getAcceptKey() {
        return acceptKey;
    }

    public static KeyMapping getDeclineKey() {
        return declineKey;
    }

    @Override
    public void onInitializeClient() {
        // Make sure config is loaded early
        LazyBallerConfig.load();

        acceptKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.lazyballer.accept",
                InputConstants.getKey("key.keyboard.f6").getValue(),
                KEY_CATEGORY));
        declineKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.lazyballer.decline",
                InputConstants.getKey("key.keyboard.f7").getValue(),
                KEY_CATEGORY));

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommands.literal("lazyballer")
                    .requires(FabricClientCommandSource::attended)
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
                            })));
        });

        startStartupUpdateCheck();

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay) {
                return;
            }

            LazyBallerConfig config = LazyBallerConfig.getInstance();
            if (!config.enabled) {
                return;
            }

            Optional<String> parsedVisitor = VisitorMessageParser.parseVisitor(message.getString());
            if (parsedVisitor.isPresent()) {
                String visitorName = parsedVisitor.get();

                Minecraft client = Minecraft.getInstance();
                if (client.player != null) {
                    drainKeyClicks();
                    PROMPT_TRACKER.onVisitorDetected(visitorName);

                    String acceptKeyName = acceptKey != null
                            ? acceptKey.getTranslatedKeyMessage().getString()
                            : "Unbound";
                    String declineKeyName = declineKey != null
                            ? declineKey.getTranslatedKeyMessage().getString()
                            : "Unbound";

                    client.player.sendSystemMessage(prefix()
                            .append(Component.literal(visitorName).withStyle(ChatFormatting.YELLOW))
                            .append(Component.literal(" is visiting your island!").withStyle(ChatFormatting.WHITE)));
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

                    if (client.gui != null && client.gui.hud != null) {
                        client.gui.hud.setTitle(
                                Component.literal(visitorName).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
                        client.gui.hud.setSubtitle(
                                Component.literal("[" + acceptKeyName + "] Warp Home  |  [" + declineKeyName + "] Ignore")
                                        .withStyle(ChatFormatting.YELLOW));
                        client.gui.hud.setTimes(10, 170, 20);
                    }
                }
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (shouldOpenConfig && client.gui != null) {
                shouldOpenConfig = false;
                client.gui.setScreen(new LazyBallerConfigScreen(null));
            }

            if (UPDATE_TRACKER.hasPendingStartupUpdate() && isInHypixelSkyBlock(client)) {
                UPDATE_TRACKER.onSkyBlockEntered()
                        .ifPresent(info -> {
                            if (client.player != null) {
                                client.player.sendSystemMessage(buildUpdateAvailableMessage(info));
                            }
                        });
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
                    }
                    return;
                }
            }

            Optional<String> expiredVisitor = PROMPT_TRACKER.tick();
            if (expiredVisitor.isPresent()) {
                drainKeyClicks();
                clearHudTitles(client);
                client.player.sendSystemMessage(prefix()
                        .append(Component.literal("Warp command expired for ").withStyle(ChatFormatting.GRAY))
                        .append(Component.literal(expiredVisitor.get()).withStyle(ChatFormatting.YELLOW)));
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
