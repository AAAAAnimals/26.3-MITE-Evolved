package com.mite.mixin.client;

import net.minecraft.client.gui.screens.InBedChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** avm:3-13 only adds bed buttons for a dedicated connection; local Esc still uses onClose. */
@Mixin(InBedChatScreen.class)
public abstract class R196BedWakeButtonMixin extends Screen {
    @Shadow private Button leaveBedButton;
    protected R196BedWakeButtonMixin(Component title) { super(title); }

    @Inject(method = "init", at = @At("TAIL"))
    private void mite$localBedHasNoWakeButton(CallbackInfo ci) {
        if (this.minecraft.hasSingleplayerServer()) {
            this.removeWidget(this.leaveBedButton);
        }
    }

    @ModifyConstant(method = "init", constant = @Constant(intValue = 40))
    private int mite$wakeButtonBottom(int bottom) {
        return 44;
    }
}
