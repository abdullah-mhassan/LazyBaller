package com.odba.lazyballer.gui;

import com.odba.lazyballer.config.LazyBallerConfig;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;

public class LazyBallerConfigScreen extends Screen {

    private final Screen parent;
    private final LazyBallerConfig config;

    private boolean bindingAcceptKey = false;
    private boolean bindingDeclineKey = false;

    private ButtonWidget enabledButton;
    private ButtonWidget modeButton;
    private ButtonWidget acceptKeyButton;
    private ButtonWidget declineKeyButton;

    public LazyBallerConfigScreen(Screen parent) {
        // The title of the screen
        super(Text.literal("LazyBaller Settings").formatted(Formatting.BOLD, Formatting.GOLD));
        this.parent = parent;
        this.config = LazyBallerConfig.getInstance();
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int startY = 50;
        int buttonWidth = 200;
        int buttonHeight = 20;
        int gap = 24;

        // 1. Mod Enabled Toggle
        this.enabledButton = ButtonWidget.builder(getEnabledText(), button -> {
            config.enabled = !config.enabled;
            button.setMessage(getEnabledText());
        }).dimensions(centerX - buttonWidth / 2, startY, buttonWidth, buttonHeight).build();
        this.addDrawableChild(this.enabledButton);

        // 2. Warp Mode Toggle (Instant vs Prompt)
        this.modeButton = ButtonWidget.builder(getModeText(), button -> {
            config.instantWarp = !config.instantWarp;
            button.setMessage(getModeText());
        }).dimensions(centerX - buttonWidth / 2, startY + gap, buttonWidth, buttonHeight).build();
        this.addDrawableChild(this.modeButton);

        // 3. Bind Accept Key
        this.acceptKeyButton = ButtonWidget.builder(getAcceptText(), button -> {
            bindingAcceptKey = true;
            bindingDeclineKey = false;
            button.setMessage(Text.literal("> PRESSED A KEY <").formatted(Formatting.YELLOW, Formatting.BOLD));
        }).dimensions(centerX - buttonWidth / 2, startY + gap * 2, buttonWidth, buttonHeight).build();
        this.addDrawableChild(this.acceptKeyButton);

        // 4. Bind Decline Key
        this.declineKeyButton = ButtonWidget.builder(getDeclineText(), button -> {
            bindingDeclineKey = true;
            bindingAcceptKey = false;
            button.setMessage(Text.literal("> PRESSED A KEY <").formatted(Formatting.YELLOW, Formatting.BOLD));
        }).dimensions(centerX - buttonWidth / 2, startY + gap * 3, buttonWidth, buttonHeight).build();
        this.addDrawableChild(this.declineKeyButton);

        // 5. Done Button
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Done"), button -> {
            this.close();
        }).dimensions(centerX - buttonWidth / 2, this.height - 30, buttonWidth, buttonHeight).build());
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyInput input) {
        int keyCode = input.key();

        if (bindingAcceptKey) {
            if (keyCode != GLFW.GLFW_KEY_ESCAPE) {
                // Swap if trying to bind the same key for both
                if (keyCode == config.declineKeyCode) {
                    config.declineKeyCode = config.acceptKeyCode;
                }
                config.acceptKeyCode = keyCode;
            }
            bindingAcceptKey = false;
            this.acceptKeyButton.setMessage(getAcceptText());
            this.declineKeyButton.setMessage(getDeclineText()); // update the other button in case of swap
            return true;
        }

        if (bindingDeclineKey) {
            if (keyCode != GLFW.GLFW_KEY_ESCAPE) {
                // Swap if trying to bind the same key for both
                if (keyCode == config.acceptKeyCode) {
                    config.acceptKeyCode = config.declineKeyCode;
                }
                config.declineKeyCode = keyCode;
            }
            bindingDeclineKey = false;
            this.declineKeyButton.setMessage(getDeclineText());
            this.acceptKeyButton.setMessage(getAcceptText()); // update the other button in case of swap
            return true;
        }

        return super.keyPressed(input);
    }

    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 20, 0xFFFFFF);
    }

    @Override
    public void close() {
        LazyBallerConfig.save(); // Save config when closing
        if (this.client != null) {
            this.client.setScreen(this.parent);
        }
    }

    private Text getEnabledText() {
        return Text.literal("LazyBaller: " + (config.enabled ? "§aON" : "§cOFF"));
    }

    private Text getModeText() {
        return Text.literal("Warp Mode: " + (config.instantWarp ? "§bInstant" : "§eOn Key Press"));
    }

    private Text getAcceptText() {
        String keyName = getKeyName(config.acceptKeyCode);
        return Text.literal("Accept Warp Key: §a" + keyName);
    }

    private Text getDeclineText() {
        String keyName = getKeyName(config.declineKeyCode);
        return Text.literal("Decline Warp Key: §c" + keyName);
    }

    private String getKeyName(int keyCode) {
        return InputUtil.Type.KEYSYM.createFromCode(keyCode).getLocalizedText().getString();
    }
}
