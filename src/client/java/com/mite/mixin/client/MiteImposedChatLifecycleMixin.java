package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mite.client.MiteImposedChatScreen;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep the parent widgets and menu active during imposed chat. */
@Mixin(Gui.class)
abstract class MiteImposedChatLifecycleMixin {
    @Inject(method = "setScreen", at = @At("HEAD"))
    private void mite$captureScreenTransition(Screen next, CallbackInfo ci,
            @Share("previousScreen") LocalRef<Screen> previous,
            @Share("requestedScreen") LocalRef<Screen> requested) {
        previous.set(((Gui) (Object) this).screen());
        requested.set(next);
    }

    @WrapOperation(method = "setScreen", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;clearFocus()V"))
    private void mite$preserveParentFocus(Screen previous, Operation<Void> original,
            @Share("requestedScreen") LocalRef<Screen> requested) {
        if (!(requested.get() instanceof MiteImposedChatScreen chat) || chat.parent() != previous) {
            original.call(previous);
        }
    }

    @WrapOperation(method = "setScreen", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;removed()V"))
    private void mite$preserveParent(Screen previous, Operation<Void> original,
            @Share("requestedScreen") LocalRef<Screen> requested) {
        Screen next = requested.get();
        if (next instanceof MiteImposedChatScreen chat && chat.parent() == previous) {
            return;
        }
        if (previous instanceof MiteImposedChatScreen chat && chat.parent() == next) {
            original.call(previous);
            return;
        }
        original.call(previous);
    }

    @WrapOperation(method = "setScreen", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;init(II)V"))
    private void mite$restoreWithoutReinitializing(Screen next, int width, int height, Operation<Void> original,
            @Share("previousScreen") LocalRef<Screen> previous) {
        if (!(previous.get() instanceof MiteImposedChatScreen chat) || chat.parent() != next) {
            original.call(next, width, height);
        }
    }
}
