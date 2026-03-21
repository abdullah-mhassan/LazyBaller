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

import com.mojang.brigadier.Command;
import com.odba.lazyballer.config.LazyBallerConfig;
import com.odba.lazyballer.gui.LazyBallerConfigScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

public class LazyBallerClient implements ClientModInitializer {

    private static boolean pendingVisitor = false;
    private static String pendingVisitorName = "";
    private static int promptTicksRemaining = 0;
    private static final int PROMPT_DURATION_TICKS = 200;

    private static boolean shouldOpenConfig = false;

    @Override
    public void onInitializeClient() {
        // Make sure config is loaded early
        LazyBallerConfig.load();

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommandManager.literal("lazyballer")
                    .executes(context -> {
                        // Schedule the GUI to open on the next tick
                        // This prevents the chat screen's closing action from immediately closing our
                        // custom screen
                        shouldOpenConfig = true;
                        return Command.SINGLE_SUCCESS;
                    }));
        });

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            LazyBallerConfig config = LazyBallerConfig.getInstance();
            if (!config.enabled)
                return;

            String msg = message.getString();
            if (msg.contains("is visiting Your Island!")) {
                String visitorName = extractVisitorName(msg);

                MinecraftClient client = MinecraftClient.getInstance();
                if (client.player != null) {
                    if (config.instantWarp) {
                        // Instant warp mode
                        client.player.sendMessage(
                                Text.literal(
                                        "§6[LazyBaller] §e" + visitorName + " §fis visiting! §aInstant warping..."),
                                false);
                        client.player.networkHandler.sendChatCommand("warp home");
                    } else {
                        // Prompt mode
                        pendingVisitor = true;
                        pendingVisitorName = visitorName;
                        promptTicksRemaining = PROMPT_DURATION_TICKS;

                        String acceptKey = getKeyName(config.acceptKeyCode);
                        String declineKey = getKeyName(config.declineKeyCode);

                        client.player.sendMessage(
                                Text.literal("§6[LazyBaller] §e" + visitorName + " §fis visiting your island!"),
                                false);
                        client.player.sendMessage(
                                Text.literal("§6[LazyBaller] §aPress §e§l[" + acceptKey
                                        + "] §ato warp home §8| §cPress §e§l[" + declineKey + "] §cto ignore"),
                                false);

                        client.inGameHud.setTitle(
                                Text.literal(visitorName).formatted(Formatting.GREEN, Formatting.BOLD));
                        client.inGameHud.setSubtitle(
                                Text.literal("[" + acceptKey + "] Warp Home  |  [" + declineKey + "] Ignore")
                                        .formatted(Formatting.YELLOW));
                        client.inGameHud.setTitleTicks(10, 100, 20);
                    }
                }
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (shouldOpenConfig) {
                shouldOpenConfig = false;
                client.setScreen(new LazyBallerConfigScreen(null));
            }

            if (!pendingVisitor || client.player == null || client.getWindow() == null)
                return;

            promptTicksRemaining--;
            if (promptTicksRemaining <= 0) {
                client.player.sendMessage(
                        Text.literal("§6[LazyBaller] §7Warp command expired for §e" + pendingVisitorName),
                        false);
                clearPending();
                return;
            }

            LazyBallerConfig config = LazyBallerConfig.getInstance();

            // Manually check if the exact key code was pressed via GLFW
            if (InputUtil.isKeyPressed(client.getWindow(), config.acceptKeyCode)) {
                client.player.sendMessage(
                        Text.literal("§6[LazyBaller] §aWarping home!"),
                        false);
                client.player.networkHandler.sendChatCommand("warp home");
                clearPending();
            } else if (InputUtil.isKeyPressed(client.getWindow(), config.declineKeyCode)) {
                client.player.sendMessage(
                        Text.literal("§6[LazyBaller] §cIgnored visitor §e" + pendingVisitorName),
                        false);
                clearPending();
            }
        });
    }

    private static void clearPending() {
        pendingVisitor = false;
        pendingVisitorName = "";
        promptTicksRemaining = 0;
    }

    private static String getKeyName(int keyCode) {
        return InputUtil.Type.KEYSYM.createFromCode(keyCode).getLocalizedText().getString();
    }

    private static String extractVisitorName(String message) {
        int idx = message.indexOf("is visiting Your Island!");
        if (idx <= 0)
            return "Unknown";

        String prefix = message.substring(0, idx).trim();
        if (prefix.contains("]")) {
            prefix = prefix.substring(prefix.lastIndexOf("]") + 1).trim();
        }

        return prefix.isEmpty() ? "Unknown" : prefix;
    }
}
