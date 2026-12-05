package com.mite.mixin.client;
import com.mite.client.MiteClientInputRules;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
/** awy679-683: only horse and merchant container removal starts the 1000ms gate. */
@Mixin(AbstractContainerScreen.class) public abstract class R196MenuCloseClickMixin {
 @Inject(method="removed",at=@At("TAIL")) private void mite$closed(CallbackInfo ci){MiteClientInputRules.removed((Screen)(Object)this);}
}
