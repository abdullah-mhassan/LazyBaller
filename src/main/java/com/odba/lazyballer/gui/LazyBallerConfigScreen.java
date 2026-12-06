package com.odba.lazyballer.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.odba.lazyballer.LazyBallerClient;
import com.odba.lazyballer.config.LazyBallerConfig;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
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
        int startY = 50;
        int buttonWidth = 200;
        int buttonHeight = 20;
        int gap = 24;

        // 1. Mod Enabled Toggle
        this.enabledButton = Button.builder(getEnabledText(), button -> {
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

        // 4. Done Button
        this.addRenderableWidget(Button.builder(Component.literal("Done"), button -> this.onClose())
                .bounds(centerX - buttonWidth / 2, this.height - 30, buttonWidth, buttonHeight).build());
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (bindingAcceptKey || bindingDeclineKey) {
            InputConstants.Key pressedKey = InputConstants.getKey(event);
            if (pressedKey.equals(InputConstants.UNKNOWN)) {
                return true;
            }

            InputConstants.Key escapeKey = InputConstants.getKey("key.keyboard.escape");
            if (!pressedKey.equals(escapeKey)) {
                KeyMapping acceptKey = LazyBallerClient.getAcceptKey();
                KeyMapping declineKey = LazyBallerClient.getDeclineKey();
                if (acceptKey != null && declineKey != null) {
                    if (bindingAcceptKey) {
                        InputConstants.Key previousAccept = KeyMappingHelper.getBoundKeyOf(acceptKey);
                        InputConstants.Key currentDecline = KeyMappingHelper.getBoundKeyOf(declineKey);
                        if (pressedKey.equals(currentDecline)) {
                            declineKey.setKey(previousAccept);
                        }
                        acceptKey.setKey(pressedKey);
                    } else {
                        InputConstants.Key previousDecline = KeyMappingHelper.getBoundKeyOf(declineKey);
                        InputConstants.Key currentAccept = KeyMappingHelper.getBoundKeyOf(acceptKey);
                        if (pressedKey.equals(currentAccept)) {
                            acceptKey.setKey(previousDecline);
                        }
                        declineKey.setKey(pressedKey);
                    }
                    KeyMapping.resetMapping();
                    if (this.minecraft != null && this.minecraft.options != null) {
                        this.minecraft.options.save();
                    }
                }
            }

            bindingAcceptKey = false;
            bindingDeclineKey = false;
            this.acceptKeyButton.setMessage(getAcceptText());
            this.declineKeyButton.setMessage(getDeclineText());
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
        LazyBallerConfig.save();
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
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
}
