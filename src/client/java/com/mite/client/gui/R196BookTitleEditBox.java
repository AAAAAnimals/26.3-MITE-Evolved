package com.mite.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.network.chat.Component;

/** Signing-title key input: canonical axf.c(char, int), lines 225-252. */
public final class R196BookTitleEditBox extends EditBox {
	public R196BookTitleEditBox(Font font, int x, int y, int width, int height, Component narration) {
		super(font, x, y, width, height, narration);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (event.codepoint() == '*' || event.codepoint() == '"') {
			return this.canConsumeInput();
		}
		return super.charTyped(event);
	}
}
