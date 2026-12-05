package com.mite.mixin.client;

import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.network.chat.Component;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exposes the splash text of 26.3 {@code SplashRenderer} to {@link R196TitleScreenMixin} (R196 {@code blt.d}). */
@Mixin(SplashRenderer.class)
public interface MiteSplashAccessor {
	@Accessor("splash")
	Component mite$splash();
}
