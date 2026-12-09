package com.odba.lazyballer.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.odba.lazyballer.LazyBallerClient;
import com.odba.lazyballer.config.LazyBallerConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

public class LazyBallerConfigScreen extends Screen {

    private final Screen parent;
    private final LazyBallerConfig config;

    private boolean bindingAcceptKey = false;
    private boolean bindingDeclineKey = false;

    private Button enabledButton;
    private Button acceptKeyButton;
    private Button declineKeyButton;
    private Button updateCheckerButton;
    private Button betaUpdatesButton;

    public LazyBallerConfigScreen(Screen parent) {
        super(Component.literal("LazyBaller Settings").withStyle(ChatFormatting.BOLD, ChatFormatting.GOLD));
        this.parent = parent;
        this.config = LazyBallerConfig.getInstance();
    }

    @Override
    protected void init() {
        this.bindingAcceptKey = false;
        this.bindingDeclineKey = false;

        int centerX = this.width / 2;
        int startY = Math.max(38, Math.min(50, (this.height - 150) / 2));
        int buttonWidth = 200;
        int buttonHeight = 20;
        int gap = 24;

        // 1. Mod Enabled Toggle
        this.enabledButton = Button.builder(getEnabledText(), button -> {
            cancelPendingKeyBinding();
            config.enabled = !config.enabled;
            if (!config.enabled && this.minecraft != null) {
                LazyBallerClient.clearActivePrompt(this.minecraft);
            }
            button.setMessage(getEnabledText());
        }).bounds(centerX - buttonWidth / 2, startY, buttonWidth, buttonHeight).build();
        this.addRenderableWidget(this.enabledButton);

        // 2. Bind Accept Key
        this.acceptKeyButton = Button.builder(getAcceptText(), button -> {
            bindingAcceptKey = true;
            bindingDeclineKey = false;
            button.setMessage(Component.literal("> PRESS A KEY <").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
            this.declineKeyButton.setMessage(getDeclineText());
        }).bounds(centerX - buttonWidth / 2, startY + gap, buttonWidth, buttonHeight).build();
        this.addRenderableWidget(this.acceptKeyButton);

        // 3. Bind Decline Key
        this.declineKeyButton = Button.builder(getDeclineText(), button -> {
            bindingDeclineKey = true;
            bindingAcceptKey = false;
            button.setMessage(Component.literal("> PRESS A KEY <").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
            this.acceptKeyButton.setMessage(getAcceptText());
        }).bounds(centerX - buttonWidth / 2, startY + gap * 2, buttonWidth, buttonHeight).build();
        this.addRenderableWidget(this.declineKeyButton);

        // 4. Update Checker Toggle
        this.updateCheckerButton = Button.builder(getUpdateCheckerText(), button -> {
            cancelPendingKeyBinding();
            config.checkForUpdates = !config.checkForUpdates;
            button.setMessage(getUpdateCheckerText());
        }).bounds(centerX - buttonWidth / 2, startY + gap * 3, buttonWidth, buttonHeight).build();
        this.addRenderableWidget(this.updateCheckerButton);

        // 5. Beta Updates Toggle
        this.betaUpdatesButton = Button.builder(getBetaUpdatesText(), button -> {
            cancelPendingKeyBinding();
            config.notifyBetaUpdates = !config.notifyBetaUpdates;
            button.setMessage(getBetaUpdatesText());
        }).bounds(centerX - buttonWidth / 2, startY + gap * 4, buttonWidth, buttonHeight).build();
        this.addRenderableWidget(this.betaUpdatesButton);

        // 6. Done Button
        this.addRenderableWidget(Button.builder(Component.literal("Done"), button -> {
            cancelPendingKeyBinding();
            this.onClose();
        }).bounds(centerX - buttonWidth / 2, this.height - 30, buttonWidth, buttonHeight).build());
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (bindingAcceptKey || bindingDeclineKey) {
            InputConstants.Key pressed = InputConstants.getKey(event);
            InputConstants.Key escapeKey = InputConstants.getKey("key.keyboard.escape");
            if (!pressed.equals(escapeKey) && !pressed.equals(InputConstants.UNKNOWN)) {
                KeyMapping acceptKey = LazyBallerClient.getAcceptKey();
                KeyMapping declineKey = LazyBallerClient.getDeclineKey();
                if (acceptKey != null && declineKey != null) {
                    KeyMapping target = bindingAcceptKey ? acceptKey : declineKey;
                    KeyMapping other = bindingAcceptKey ? declineKey : acceptKey;
                    if (other.matches(pressed)) {
                        InputConstants.Key previous = InputConstants.getKey(target.saveString());
                        other.setKey(previous);
                    }
                    target.setKey(pressed);
                    KeyMapping.resetMapping();
                    if (this.minecraft != null && this.minecraft.options != null) {
                        this.minecraft.options.save();
                    }
                }
            }

            cancelPendingKeyBinding();
            return true;
        }

        return super.keyPressed(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(this.font, this.title, this.width / 2, 20, 0xFFFFFFFF);
    }

    @Override
    public void onClose() {
        persistSettings();
        if (this.minecraft != null && this.minecraft.gui != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }

    @Override
    public void removed() {
        super.removed();
        persistSettings();
    }

    private void cancelPendingKeyBinding() {
        if (bindingAcceptKey || bindingDeclineKey) {
            bindingAcceptKey = false;
            bindingDeclineKey = false;
            if (this.acceptKeyButton != null) {
                this.acceptKeyButton.setMessage(getAcceptText());
            }
            if (this.declineKeyButton != null) {
                this.declineKeyButton.setMessage(getDeclineText());
            }
        }
    }

    private void persistSettings() {
        LazyBallerConfig.save();
        if (!config.enabled) {
            LazyBallerClient.clearActivePrompt(this.minecraft);
        }
    }

    private Component getEnabledText() {
        return Component.literal("LazyBaller: ")
                .append(Component.literal(config.enabled ? "ON" : "OFF")
                        .withStyle(config.enabled ? ChatFormatting.GREEN : ChatFormatting.RED));
    }

    private Component getAcceptText() {
        KeyMapping acceptKey = LazyBallerClient.getAcceptKey();
        Component keyDisplay = acceptKey != null
                ? acceptKey.getTranslatedKeyMessage().copy().withStyle(ChatFormatting.GREEN)
                : Component.literal("Unbound").withStyle(ChatFormatting.GREEN);
        return Component.literal("Accept Warp Key: ").append(keyDisplay);
    }

    private Component getDeclineText() {
        KeyMapping declineKey = LazyBallerClient.getDeclineKey();
        Component keyDisplay = declineKey != null
                ? declineKey.getTranslatedKeyMessage().copy().withStyle(ChatFormatting.RED)
                : Component.literal("Unbound").withStyle(ChatFormatting.RED);
        return Component.literal("Decline Warp Key: ").append(keyDisplay);
    }

    private Component getUpdateCheckerText() {
        return Component.literal("Update Checker: ")
                .append(Component.literal(config.checkForUpdates ? "ON" : "OFF")
                        .withStyle(config.checkForUpdates ? ChatFormatting.GREEN : ChatFormatting.RED));
    }

    private Component getBetaUpdatesText() {
        return Component.literal("Beta Updates: ")
                .append(Component.literal(config.notifyBetaUpdates ? "ON" : "OFF")
                        .withStyle(config.notifyBetaUpdates ? ChatFormatting.GREEN : ChatFormatting.RED));
    }
}
