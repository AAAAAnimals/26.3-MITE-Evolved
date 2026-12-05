package com.mite.mixin.client;

import com.mite.client.MiteImposedChatScreen;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ChatScreen.class)
public abstract class MiteImposedChatSubmitMixin {
    @ModifyArg(method = "keyPressed", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Gui;setScreen(Lnet/minecraft/client/gui/screens/Screen;)V"))
    private Screen mite$returnToParentAfterSubmit(Screen next) {
        return (Object) this instanceof MiteImposedChatScreen chat && next == null ? chat.parent() : next;
    }
}
