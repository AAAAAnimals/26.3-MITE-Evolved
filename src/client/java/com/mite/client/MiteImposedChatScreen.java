package com.mite.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;

/** ChatScreen which returns to and renders over the screen it temporarily replaced. */
public final class MiteImposedChatScreen extends ChatScreen {
    private final Screen parent;

    public MiteImposedChatScreen(Screen parent) {
        super("", false, true);
        this.parent = parent;
    }

    @Override
    public void onClose() {
        this.exitReason = ExitReason.INTENTIONAL;
        this.minecraft.gui.setScreen(this.parent);
    }

    public Screen parent() {
        return this.parent;
    }

    @Override
    public void resize(int width, int height) {
        this.parent.resize(width, height);
        super.resize(width, height);
    }

    @Override
    public boolean isPauseScreen() {
        return this.parent.isPauseScreen();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.parent.extractRenderStateWithTooltipAndSubtitles(graphics, mouseX, mouseY, partialTick);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void tick() {
        this.parent.tick();
        super.tick();
    }
}
