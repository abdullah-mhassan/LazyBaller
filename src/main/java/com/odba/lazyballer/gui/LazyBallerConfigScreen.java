package com.odba.lazyballer.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.odba.lazyballer.LazyBallerClient;
import com.odba.lazyballer.config.LazyBallerConfig;
import com.odba.lazyballer.core.ad.AdDeliveryMode;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

public class LazyBallerConfigScreen extends Screen {

    private static final int[] COOLDOWN_PRESETS = {0, 10, 15, 20, 30, 45, 60};

    private final Screen parent;
    private final LazyBallerConfig config;

    private ConfigTab selectedTab = ConfigTab.defaultTab();

    private boolean bindingAcceptKey = false;
    private boolean bindingDeclineKey = false;

    private Button enabledButton;
    private Button acceptKeyButton;
    private Button declineKeyButton;
    private Button visitorAlertSoundButton;
    private Button focusModeButton;
    private Button adDeliveryButton;
    private Button adCooldownButton;
    private EditBox budgetEditBox;
    private EditBox ignOverrideEditBox;
    private Button updateCheckerButton;
    private Button betaUpdatesButton;

    public LazyBallerConfigScreen(Screen parent) {
        super(Component.literal("LazyBaller Settings").withStyle(ChatFormatting.BOLD, ChatFormatting.GOLD));
        this.parent = parent;
        this.config = LazyBallerConfig.getInstance();
    }

    @Override
    protected void init() {
        cancelPendingKeyBinding();
        this.bindingAcceptKey = false;
        this.bindingDeclineKey = false;
        this.enabledButton = null;
        this.acceptKeyButton = null;
        this.declineKeyButton = null;
        this.visitorAlertSoundButton = null;
        this.focusModeButton = null;
        this.adDeliveryButton = null;
        this.adCooldownButton = null;
        this.budgetEditBox = null;
        this.ignOverrideEditBox = null;
        this.updateCheckerButton = null;
        this.betaUpdatesButton = null;

        int centerX = this.width / 2;

        ConfigTab[] tabs = ConfigTab.values();
        int tabY = 36;
        int tabHeight = 20;
        int tabGap = 6;
        int tabWidth = Math.clamp((this.width - 40 - tabGap * (tabs.length - 1)) / tabs.length, 58, 90);
        int totalTabsWidth = tabs.length * tabWidth + tabGap * (tabs.length - 1);
        int tabStartX = centerX - totalTabsWidth / 2;

        for (int i = 0; i < tabs.length; i++) {
            ConfigTab tab = tabs[i];
            boolean selected = tab == this.selectedTab;
            Component tabTitle = selected
                    ? Component.literal(tab.title()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                    : Component.literal(tab.title());
            Button tabButton = Button.builder(tabTitle, button -> selectTab(tab))
                    .bounds(tabStartX + i * (tabWidth + tabGap), tabY, tabWidth, tabHeight)
                    .build();
            tabButton.active = !selected;
            this.addRenderableWidget(tabButton);
        }

        int contentY = Math.max(74, Math.min(92, (this.height - 96) / 2));
        int buttonWidth = 200;
        int buttonHeight = 20;
        int gap = 24;

        switch (this.selectedTab) {
            case GENERAL -> {
                this.enabledButton = Button.builder(getEnabledText(), button -> {
                    cancelPendingKeyBinding();
                    config.enabled = !config.enabled;
                    if (!config.enabled && this.minecraft != null) {
                        LazyBallerClient.clearActivePrompt(this.minecraft);
                    }
                    button.setMessage(getEnabledText());
                }).bounds(centerX - buttonWidth / 2, contentY, buttonWidth, buttonHeight).build();
                this.addRenderableWidget(this.enabledButton);
            }
            case VISITORS -> {
                this.acceptKeyButton = Button.builder(getAcceptText(), button -> {
                    bindingAcceptKey = true;
                    bindingDeclineKey = false;
                    button.setMessage(Component.literal("> PRESS A KEY <").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
                    if (this.declineKeyButton != null) {
                        this.declineKeyButton.setMessage(getDeclineText());
                    }
                }).bounds(centerX - buttonWidth / 2, contentY, buttonWidth, buttonHeight).build();
                this.addRenderableWidget(this.acceptKeyButton);

                this.declineKeyButton = Button.builder(getDeclineText(), button -> {
                    bindingDeclineKey = true;
                    bindingAcceptKey = false;
                    button.setMessage(Component.literal("> PRESS A KEY <").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
                    if (this.acceptKeyButton != null) {
                        this.acceptKeyButton.setMessage(getAcceptText());
                    }
                }).bounds(centerX - buttonWidth / 2, contentY + gap, buttonWidth, buttonHeight).build();
                this.addRenderableWidget(this.declineKeyButton);

                this.visitorAlertSoundButton = Button.builder(getVisitorAlertSoundText(), button -> {
                    cancelPendingKeyBinding();
                    config.visitorAlertSound = !config.visitorAlertSound;
                    button.setMessage(getVisitorAlertSoundText());
                }).bounds(centerX - buttonWidth / 2, contentY + gap * 2, buttonWidth, buttonHeight).build();
                this.addRenderableWidget(this.visitorAlertSoundButton);
            }
            case ADS_AND_CHAT -> {
                int adsY = getAdsContentY();

                this.focusModeButton = Button.builder(getFocusModeText(), button -> {
                    config.focusModeEnabled = !config.focusModeEnabled;
                    button.setMessage(getFocusModeText());
                }).bounds(centerX - buttonWidth / 2, adsY, buttonWidth, buttonHeight).build();
                this.addRenderableWidget(this.focusModeButton);

                this.adDeliveryButton = Button.builder(getAdDeliveryText(), button -> {
                    AdDeliveryMode current = config.adDeliveryMode != null
                            ? config.adDeliveryMode
                            : AdDeliveryMode.CHAT_PREFILL;
                    config.adDeliveryMode = current.next();
                    button.setMessage(getAdDeliveryText());
                }).bounds(centerX - buttonWidth / 2, adsY + 24, buttonWidth, buttonHeight).build();
                this.addRenderableWidget(this.adDeliveryButton);

                this.adCooldownButton = Button.builder(getAdCooldownText(), button -> {
                    config.adCooldownSeconds = nextCooldownPreset(config.adCooldownSeconds);
                    button.setMessage(getAdCooldownText());
                }).bounds(centerX - buttonWidth / 2, adsY + 48, buttonWidth, buttonHeight).build();
                this.addRenderableWidget(this.adCooldownButton);

                this.budgetEditBox = new EditBox(
                        this.font,
                        centerX - 20,
                        adsY + 76,
                        120,
                        18,
                        Component.literal("Budget")
                );
                this.budgetEditBox.setMaxLength(32);
                this.budgetEditBox.setValue(config.adBudget != null ? config.adBudget : "");
                this.budgetEditBox.setResponder(val -> config.adBudget = val);
                this.addRenderableWidget(this.budgetEditBox);

                this.ignOverrideEditBox = new EditBox(
                        this.font,
                        centerX - 20,
                        adsY + 100,
                        120,
                        18,
                        Component.literal("IGN Override")
                );
                this.ignOverrideEditBox.setMaxLength(16);
                this.ignOverrideEditBox.setHint(Component.literal("Auto").withStyle(ChatFormatting.DARK_GRAY));
                this.ignOverrideEditBox.setValue(config.adIgnOverride != null ? config.adIgnOverride : "");
                this.ignOverrideEditBox.setResponder(val -> config.adIgnOverride = val);
                this.addRenderableWidget(this.ignOverrideEditBox);
            }
            case UPDATES -> {
                this.updateCheckerButton = Button.builder(getUpdateCheckerText(), button -> {
                    cancelPendingKeyBinding();
                    config.checkForUpdates = !config.checkForUpdates;
                    button.setMessage(getUpdateCheckerText());
                }).bounds(centerX - buttonWidth / 2, contentY, buttonWidth, buttonHeight).build();
                this.addRenderableWidget(this.updateCheckerButton);

                this.betaUpdatesButton = Button.builder(getBetaUpdatesText(), button -> {
                    cancelPendingKeyBinding();
                    config.notifyBetaUpdates = !config.notifyBetaUpdates;
                    button.setMessage(getBetaUpdatesText());
                }).bounds(centerX - buttonWidth / 2, contentY + gap, buttonWidth, buttonHeight).build();
                this.addRenderableWidget(this.betaUpdatesButton);
            }
        }

        // Done Button
        this.addRenderableWidget(Button.builder(Component.literal("Done"), button -> {
            cancelPendingKeyBinding();
            this.onClose();
        }).bounds(centerX - buttonWidth / 2, this.height - 30, buttonWidth, buttonHeight).build());
    }

    private int getAdsContentY() {
        return Math.max(70, Math.min(82, (this.height - 150) / 2));
    }

    private static int nextCooldownPreset(int current) {
        for (int preset : COOLDOWN_PRESETS) {
            if (preset > current) {
                return preset;
            }
        }
        return COOLDOWN_PRESETS[0];
    }

    private void selectTab(ConfigTab tab) {
        if (tab == null || tab == this.selectedTab) {
            return;
        }
        cancelPendingKeyBinding();
        this.selectedTab = tab;
        this.clearWidgets();
        this.init();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.selectedTab == ConfigTab.VISITORS && (bindingAcceptKey || bindingDeclineKey)) {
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
        graphics.centeredText(this.font, this.title, this.width / 2, 16, 0xFFFFFFFF);
        int dividerHalf = Math.min(140, Math.max(80, (this.width - 40) / 2));
        graphics.fill(this.width / 2 - dividerHalf, 62, this.width / 2 + dividerHalf, 63, 0x44FFFFFF);

        if (this.selectedTab == ConfigTab.ADS_AND_CHAT) {
            int centerX = this.width / 2;
            int adsY = getAdsContentY();
            int labelX = centerX - 100;
            int labelOffsetY = (18 - this.font.lineHeight) / 2;
            graphics.text(this.font, "Budget:", labelX, adsY + 76 + labelOffsetY, 0xFFE0E0E0);
            graphics.text(this.font, "IGN Override:", labelX, adsY + 100 + labelOffsetY, 0xFFE0E0E0);
        }
    }

    @Override
    public void onClose() {
        cancelPendingKeyBinding();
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
        config.sanitize();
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

    private Component getVisitorAlertSoundText() {
        return Component.literal("Visitor Alert Sound: ")
                .append(Component.literal(config.visitorAlertSound ? "ON" : "OFF")
                        .withStyle(config.visitorAlertSound ? ChatFormatting.GREEN : ChatFormatting.RED));
    }

    private Component getFocusModeText() {
        return Component.literal("Focus Mode: ")
                .append(Component.literal(config.focusModeEnabled ? "ON" : "OFF")
                        .withStyle(config.focusModeEnabled ? ChatFormatting.GREEN : ChatFormatting.RED));
    }

    private Component getAdDeliveryText() {
        AdDeliveryMode mode = config.adDeliveryMode != null ? config.adDeliveryMode : AdDeliveryMode.CHAT_PREFILL;
        return Component.literal("Ad Delivery: ")
                .append(Component.literal(mode.displayName()).withStyle(ChatFormatting.AQUA));
    }

    private Component getAdCooldownText() {
        return Component.literal("Ad Cooldown: ")
                .append(Component.literal(config.adCooldownSeconds + "s").withStyle(ChatFormatting.YELLOW));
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
