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
    private static final int[] MAX_SPEND_PRESETS = {20, 30, 40, 50, 60, 75, 100};
    private static final int[] MARGIN_PRESETS_LOW = {5, 8, 10, 12, 15};
    private static final int[] MARGIN_PRESETS_MID = {10, 12, 15, 18, 20, 25};
    private static final int[] MARGIN_PRESETS_HIGH = {15, 20, 25, 30, 35};
    private static final int[] CACHE_TTL_PRESETS = {2, 5, 10, 15, 30};

    private final Screen parent;
    private final LazyBallerConfig config;

    private ConfigTab selectedTab = ConfigTab.defaultTab();

    private boolean bindingAcceptKey = false;
    private boolean bindingDeclineKey = false;
    private boolean bindingAdKey = false;

    private Button enabledButton;
    private Button acceptKeyButton;
    private Button declineKeyButton;
    private Button visitorAlertSoundButton;
    private Button focusModeButton;
    private Button adDeliveryButton;
    private Button adCooldownButton;
    private Button adKeyButton;
    private EditBox budgetEditBox;
    private EditBox minEditBox;
    private EditBox ignOverrideEditBox;
    private EditBox rulesEditBox;
    private Button tradeSwapShieldButton;
    private Button tradeSummaryOverlayButton;
    private Button itemInspectorButton;
    private Button blacklistTradeWarningButton;
    private Button islandScamGuardButton;
    private Button maxSpendGuardButton;
    private Button maxSpendPercentButton;
    private Button marketPricesButton;
    private Button manipulationDetectorButton;
    private Button offerCalculatorButton;
    private Button counterOfferCalcButton;
    private Button profitLedgerButton;
    private Button marketCacheTtlButton;
    private Button offerMarginLowButton;
    private Button offerMarginMidButton;
    private Button offerMarginHighButton;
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
        this.bindingAdKey = false;
        this.enabledButton = null;
        this.acceptKeyButton = null;
        this.declineKeyButton = null;
        this.visitorAlertSoundButton = null;
        this.focusModeButton = null;
        this.adDeliveryButton = null;
        this.adCooldownButton = null;
        this.adKeyButton = null;
        this.budgetEditBox = null;
        this.minEditBox = null;
        this.ignOverrideEditBox = null;
        this.rulesEditBox = null;
        this.tradeSwapShieldButton = null;
        this.tradeSummaryOverlayButton = null;
        this.itemInspectorButton = null;
        this.blacklistTradeWarningButton = null;
        this.islandScamGuardButton = null;
        this.maxSpendGuardButton = null;
        this.maxSpendPercentButton = null;
        this.marketPricesButton = null;
        this.manipulationDetectorButton = null;
        this.offerCalculatorButton = null;
        this.counterOfferCalcButton = null;
        this.profitLedgerButton = null;
        this.marketCacheTtlButton = null;
        this.offerMarginLowButton = null;
        this.offerMarginMidButton = null;
        this.offerMarginHighButton = null;
        this.updateCheckerButton = null;
        this.betaUpdatesButton = null;

        int centerX = this.width / 2;

        ConfigTab[] tabs = ConfigTab.values();
        int tabY = 36;
        int tabHeight = 20;
        int tabGap = 4;
        int tabWidth = Math.clamp((this.width - 32 - tabGap * (tabs.length - 1)) / tabs.length, 46, 82);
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
                int colWidth = 155;
                int colGap = 8;
                int leftColX = centerX - (colWidth * 2 + colGap) / 2;
                int rightColX = leftColX + colWidth + colGap;
                int adsY = getAdsContentY();

                this.focusModeButton = Button.builder(getFocusModeText(), button -> {
                    cancelPendingKeyBinding();
                    config.focusModeEnabled = !config.focusModeEnabled;
                    button.setMessage(getFocusModeText());
                }).bounds(leftColX, adsY, colWidth, buttonHeight).build();
                this.addRenderableWidget(this.focusModeButton);

                this.adDeliveryButton = Button.builder(getAdDeliveryText(), button -> {
                    cancelPendingKeyBinding();
                    AdDeliveryMode current = config.adDeliveryMode != null
                            ? config.adDeliveryMode
                            : AdDeliveryMode.CHAT_PREFILL;
                    config.adDeliveryMode = current.next();
                    button.setMessage(getAdDeliveryText());
                }).bounds(rightColX, adsY, colWidth, buttonHeight).build();
                this.addRenderableWidget(this.adDeliveryButton);

                this.adCooldownButton = Button.builder(getAdCooldownText(), button -> {
                    cancelPendingKeyBinding();
                    config.adCooldownSeconds = nextCooldownPreset(config.adCooldownSeconds);
                    button.setMessage(getAdCooldownText());
                }).bounds(leftColX, adsY + 24, colWidth, buttonHeight).build();
                this.addRenderableWidget(this.adCooldownButton);

                this.adKeyButton = Button.builder(getAdKeyText(), button -> {
                    cancelPendingKeyBinding();
                    bindingAdKey = true;
                    button.setMessage(Component.literal("> PRESS A KEY <").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
                }).bounds(rightColX, adsY + 24, colWidth, buttonHeight).build();
                this.addRenderableWidget(this.adKeyButton);

                this.budgetEditBox = new EditBox(
                        this.font,
                        leftColX + 46,
                        adsY + 50,
                        109,
                        18,
                        Component.literal("Budget")
                );
                this.budgetEditBox.setMaxLength(32);
                this.budgetEditBox.setValue(config.adBudget != null ? config.adBudget : "");
                this.budgetEditBox.setResponder(val -> config.adBudget = val);
                this.addRenderableWidget(this.budgetEditBox);

                this.minEditBox = new EditBox(
                        this.font,
                        rightColX + 30,
                        adsY + 50,
                        125,
                        18,
                        Component.literal("Min")
                );
                this.minEditBox.setMaxLength(32);
                this.minEditBox.setValue(config.adMin != null ? config.adMin : "");
                this.minEditBox.setResponder(val -> config.adMin = val);
                this.addRenderableWidget(this.minEditBox);

                this.ignOverrideEditBox = new EditBox(
                        this.font,
                        leftColX + 46,
                        adsY + 74,
                        109,
                        18,
                        Component.literal("IGN")
                );
                this.ignOverrideEditBox.setMaxLength(16);
                this.ignOverrideEditBox.setHint(Component.literal("Auto").withStyle(ChatFormatting.DARK_GRAY));
                this.ignOverrideEditBox.setValue(config.adIgnOverride != null ? config.adIgnOverride : "");
                this.ignOverrideEditBox.setResponder(val -> config.adIgnOverride = val);
                this.addRenderableWidget(this.ignOverrideEditBox);

                this.rulesEditBox = new EditBox(
                        this.font,
                        rightColX + 38,
                        adsY + 74,
                        117,
                        18,
                        Component.literal("Rules")
                );
                this.rulesEditBox.setMaxLength(64);
                this.rulesEditBox.setValue(config.adRules != null ? config.adRules : "");
                this.rulesEditBox.setResponder(val -> config.adRules = val);
                this.addRenderableWidget(this.rulesEditBox);
            }
            case TRADE_SHIELD -> {
                int colWidth = 155;
                int colGap = 8;
                int leftColX = centerX - (colWidth * 2 + colGap) / 2;
                int rightColX = leftColX + colWidth + colGap;
                int shieldY = Math.max(70, Math.min(84, (this.height - 130) / 2));

                this.tradeSwapShieldButton = Button.builder(getTradeSwapShieldText(), button -> {
                    config.tradeSwapShieldEnabled = !config.tradeSwapShieldEnabled;
                    button.setMessage(getTradeSwapShieldText());
                }).bounds(leftColX, shieldY, colWidth, buttonHeight).build();
                this.addRenderableWidget(this.tradeSwapShieldButton);

                this.tradeSummaryOverlayButton = Button.builder(getTradeSummaryOverlayText(), button -> {
                    config.tradeSummaryOverlayEnabled = !config.tradeSummaryOverlayEnabled;
                    button.setMessage(getTradeSummaryOverlayText());
                }).bounds(rightColX, shieldY, colWidth, buttonHeight).build();
                this.addRenderableWidget(this.tradeSummaryOverlayButton);

                this.itemInspectorButton = Button.builder(getItemInspectorText(), button -> {
                    config.itemInspectorEnabled = !config.itemInspectorEnabled;
                    button.setMessage(getItemInspectorText());
                }).bounds(leftColX, shieldY + gap, colWidth, buttonHeight).build();
                this.addRenderableWidget(this.itemInspectorButton);

                this.blacklistTradeWarningButton = Button.builder(getBlacklistTradeWarningText(), button -> {
                    config.blacklistTradeWarningEnabled = !config.blacklistTradeWarningEnabled;
                    button.setMessage(getBlacklistTradeWarningText());
                }).bounds(rightColX, shieldY + gap, colWidth, buttonHeight).build();
                this.addRenderableWidget(this.blacklistTradeWarningButton);

                this.islandScamGuardButton = Button.builder(getIslandScamGuardText(), button -> {
                    config.islandScamGuardEnabled = !config.islandScamGuardEnabled;
                    button.setMessage(getIslandScamGuardText());
                }).bounds(leftColX, shieldY + gap * 2, colWidth, buttonHeight).build();
                this.addRenderableWidget(this.islandScamGuardButton);

                this.maxSpendGuardButton = Button.builder(getMaxSpendGuardText(), button -> {
                    config.maxSpendGuardEnabled = !config.maxSpendGuardEnabled;
                    button.setMessage(getMaxSpendGuardText());
                }).bounds(rightColX, shieldY + gap * 2, colWidth, buttonHeight).build();
                this.addRenderableWidget(this.maxSpendGuardButton);

                this.maxSpendPercentButton = Button.builder(getMaxSpendPercentText(), button -> {
                    config.maxSpendPercent = nextMaxSpendPreset(config.maxSpendPercent);
                    button.setMessage(getMaxSpendPercentText());
                }).bounds(centerX - buttonWidth / 2, shieldY + gap * 3, buttonWidth, buttonHeight).build();
                this.addRenderableWidget(this.maxSpendPercentButton);
            }
            case MARKET -> {
                int colWidth = 155;
                int colGap = 8;
                int leftColX = centerX - (colWidth * 2 + colGap) / 2;
                int rightColX = leftColX + colWidth + colGap;
                int marketY = Math.max(70, Math.min(84, (this.height - 130) / 2));

                this.marketPricesButton = Button.builder(getMarketPricesText(), button -> {
                    config.marketPricesEnabled = !config.marketPricesEnabled;
                    button.setMessage(getMarketPricesText());
                }).bounds(leftColX, marketY, colWidth, buttonHeight).build();
                this.addRenderableWidget(this.marketPricesButton);

                this.manipulationDetectorButton = Button.builder(getManipulationDetectorText(), button -> {
                    config.manipulationDetectorEnabled = !config.manipulationDetectorEnabled;
                    button.setMessage(getManipulationDetectorText());
                }).bounds(rightColX, marketY, colWidth, buttonHeight).build();
                this.addRenderableWidget(this.manipulationDetectorButton);

                this.offerCalculatorButton = Button.builder(getOfferCalculatorText(), button -> {
                    config.offerCalculatorEnabled = !config.offerCalculatorEnabled;
                    button.setMessage(getOfferCalculatorText());
                }).bounds(leftColX, marketY + gap, colWidth, buttonHeight).build();
                this.addRenderableWidget(this.offerCalculatorButton);

                this.counterOfferCalcButton = Button.builder(getCounterOfferCalcText(), button -> {
                    config.counterOfferCalcEnabled = !config.counterOfferCalcEnabled;
                    button.setMessage(getCounterOfferCalcText());
                }).bounds(rightColX, marketY + gap, colWidth, buttonHeight).build();
                this.addRenderableWidget(this.counterOfferCalcButton);

                this.profitLedgerButton = Button.builder(getProfitLedgerText(), button -> {
                    config.profitLedgerEnabled = !config.profitLedgerEnabled;
                    button.setMessage(getProfitLedgerText());
                }).bounds(leftColX, marketY + gap * 2, colWidth, buttonHeight).build();
                this.addRenderableWidget(this.profitLedgerButton);

                this.marketCacheTtlButton = Button.builder(getMarketCacheTtlText(), button -> {
                    config.marketCacheTtlMinutes = nextPreset(config.marketCacheTtlMinutes, CACHE_TTL_PRESETS);
                    button.setMessage(getMarketCacheTtlText());
                }).bounds(rightColX, marketY + gap * 2, colWidth, buttonHeight).build();
                this.addRenderableWidget(this.marketCacheTtlButton);

                int marginWidth = 102;
                int marginGap = 6;
                int marginRowY = marketY + gap * 3;

                this.offerMarginLowButton = Button.builder(getOfferMarginLowText(), button -> {
                    config.offerMarginLow = nextPreset(config.offerMarginLow, MARGIN_PRESETS_LOW);
                    button.setMessage(getOfferMarginLowText());
                }).bounds(leftColX, marginRowY, marginWidth, buttonHeight).build();
                this.addRenderableWidget(this.offerMarginLowButton);

                this.offerMarginMidButton = Button.builder(getOfferMarginMidText(), button -> {
                    config.offerMarginMid = nextPreset(config.offerMarginMid, MARGIN_PRESETS_MID);
                    button.setMessage(getOfferMarginMidText());
                }).bounds(leftColX + marginWidth + marginGap, marginRowY, marginWidth, buttonHeight).build();
                this.addRenderableWidget(this.offerMarginMidButton);

                this.offerMarginHighButton = Button.builder(getOfferMarginHighText(), button -> {
                    config.offerMarginHigh = nextPreset(config.offerMarginHigh, MARGIN_PRESETS_HIGH);
                    button.setMessage(getOfferMarginHighText());
                }).bounds(leftColX + (marginWidth + marginGap) * 2, marginRowY, marginWidth, buttonHeight).build();
                this.addRenderableWidget(this.offerMarginHighButton);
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
        return Math.max(70, Math.min(84, (this.height - 130) / 2));
    }

    private static int nextCooldownPreset(int current) {
        return nextPreset(current, COOLDOWN_PRESETS);
    }

    private static int nextMaxSpendPreset(int current) {
        return nextPreset(current, MAX_SPEND_PRESETS);
    }

    private static int nextPreset(int current, int[] presets) {
        for (int preset : presets) {
            if (preset > current) {
                return preset;
            }
        }
        return presets[0];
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

        if (this.selectedTab == ConfigTab.ADS_AND_CHAT && bindingAdKey) {
            InputConstants.Key pressed = InputConstants.getKey(event);
            InputConstants.Key escapeKey = InputConstants.getKey("key.keyboard.escape");
            InputConstants.Key backspaceKey = InputConstants.getKey("key.keyboard.backspace");
            InputConstants.Key deleteKey = InputConstants.getKey("key.keyboard.delete");
            KeyMapping adKey = LazyBallerClient.getAdKey();
            if (adKey != null) {
                if (pressed.equals(backspaceKey) || pressed.equals(deleteKey)) {
                    adKey.setKey(InputConstants.UNKNOWN);
                    KeyMapping.resetMapping();
                    if (this.minecraft != null && this.minecraft.options != null) {
                        this.minecraft.options.save();
                    }
                } else if (!pressed.equals(escapeKey) && !pressed.equals(InputConstants.UNKNOWN)) {
                    adKey.setKey(pressed);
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
            int colWidth = 155;
            int colGap = 8;
            int leftColX = centerX - (colWidth * 2 + colGap) / 2;
            int rightColX = leftColX + colWidth + colGap;
            int adsY = getAdsContentY();
            int labelOffsetY = (18 - this.font.lineHeight) / 2;
            graphics.text(this.font, "Budget:", leftColX, adsY + 50 + labelOffsetY, 0xFFE0E0E0);
            graphics.text(this.font, "Min:", rightColX, adsY + 50 + labelOffsetY, 0xFFE0E0E0);
            graphics.text(this.font, "IGN:", leftColX, adsY + 74 + labelOffsetY, 0xFFE0E0E0);
            graphics.text(this.font, "Rules:", rightColX, adsY + 74 + labelOffsetY, 0xFFE0E0E0);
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
        if (bindingAcceptKey || bindingDeclineKey || bindingAdKey) {
            bindingAcceptKey = false;
            bindingDeclineKey = false;
            bindingAdKey = false;
            if (this.acceptKeyButton != null) {
                this.acceptKeyButton.setMessage(getAcceptText());
            }
            if (this.declineKeyButton != null) {
                this.declineKeyButton.setMessage(getDeclineText());
            }
            if (this.adKeyButton != null) {
                this.adKeyButton.setMessage(getAdKeyText());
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

    private Component getAdKeyText() {
        KeyMapping adKey = LazyBallerClient.getAdKey();
        Component keyDisplay = (adKey == null || adKey.isUnbound())
                ? Component.literal("None").withStyle(ChatFormatting.GRAY)
                : adKey.getTranslatedKeyMessage().copy().withStyle(ChatFormatting.YELLOW);
        return Component.literal("Ad Key: ").append(keyDisplay);
    }

    private Component getTradeSwapShieldText() {
        return toggleText("Swap Shield: ", config.tradeSwapShieldEnabled);
    }

    private Component getTradeSummaryOverlayText() {
        return toggleText("Trade Summary: ", config.tradeSummaryOverlayEnabled);
    }

    private Component getItemInspectorText() {
        return toggleText("Item Inspector: ", config.itemInspectorEnabled);
    }

    private Component getBlacklistTradeWarningText() {
        return toggleText("Blacklist Alert: ", config.blacklistTradeWarningEnabled);
    }

    private Component getIslandScamGuardText() {
        return toggleText("Island Guard: ", config.islandScamGuardEnabled);
    }

    private Component getMaxSpendGuardText() {
        return toggleText("Budget Guard: ", config.maxSpendGuardEnabled);
    }

    private Component getMaxSpendPercentText() {
        return Component.literal("Max Spend Limit: ")
                .append(Component.literal(config.maxSpendPercent + "%").withStyle(ChatFormatting.YELLOW));
    }

    private Component getMarketPricesText() {
        return toggleText("Market Prices: ", config.marketPricesEnabled);
    }

    private Component getManipulationDetectorText() {
        return toggleText("Manipulation Alert: ", config.manipulationDetectorEnabled);
    }

    private Component getOfferCalculatorText() {
        return toggleText("Offer Calc: ", config.offerCalculatorEnabled);
    }

    private Component getCounterOfferCalcText() {
        return toggleText("Chat Counter Calc: ", config.counterOfferCalcEnabled);
    }

    private Component getProfitLedgerText() {
        return toggleText("Profit Ledger: ", config.profitLedgerEnabled);
    }

    private Component getMarketCacheTtlText() {
        return Component.literal("Cache TTL: ")
                .append(Component.literal(config.marketCacheTtlMinutes + "m").withStyle(ChatFormatting.YELLOW));
    }

    private Component getOfferMarginLowText() {
        return Component.literal("Low: ")
                .append(Component.literal("-" + config.offerMarginLow + "%").withStyle(ChatFormatting.YELLOW));
    }

    private Component getOfferMarginMidText() {
        return Component.literal("Mid: ")
                .append(Component.literal("-" + config.offerMarginMid + "%").withStyle(ChatFormatting.YELLOW));
    }

    private Component getOfferMarginHighText() {
        return Component.literal("High: ")
                .append(Component.literal("-" + config.offerMarginHigh + "%").withStyle(ChatFormatting.YELLOW));
    }

    private static Component toggleText(String label, boolean enabled) {
        return Component.literal(label)
                .append(Component.literal(enabled ? "ON" : "OFF")
                        .withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED));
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
