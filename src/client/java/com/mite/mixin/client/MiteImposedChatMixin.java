package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.client.MiteImposedChatScreen;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(KeyboardHandler.class)
public abstract class MiteImposedChatMixin {
    @WrapOperation(method = "keyPress", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;keyPressed(Lnet/minecraft/client/input/KeyEvent;)Z"))
    private boolean mite$openChatOverContainer(Screen screen, KeyEvent event, Operation<Boolean> original) {
        Minecraft minecraft = Minecraft.getInstance();
        if ((screen instanceof AbstractContainerScreen<?> || screen instanceof DeathScreen)
                && minecraft.player != null && !minecraft.player.isSpectator() && !screen.isInputCaptured()
                && !event.hasControlDownWithQuirk() && minecraft.options.keyChat.matches(event)) {
            minecraft.gui.setScreen(new MiteImposedChatScreen(screen));
            return true;
        }
        return original.call(screen, event);
    }
}
