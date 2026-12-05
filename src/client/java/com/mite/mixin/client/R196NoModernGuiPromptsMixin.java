package com.mite.mixin.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Gui;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Gui.class)
public abstract class R196NoModernGuiPromptsMixin {
    @Redirect(method = "addInitialScreens", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/Options;onboardAccessibility:Z", opcode = Opcodes.GETFIELD))
    private boolean mite$skipAccessibilityIntroduction(Options options) {
        return false;
    }

    @Redirect(method = "handleKeybinds", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/KeyMapping;consumeClick()Z", ordinal = 2))
    private boolean mite$skipSocialPrompt(KeyMapping binding) {
        boolean click = binding.consumeClick();
        return click && Minecraft.getInstance().isMultiplayerServer();
    }
}
