package com.mite.mixin.client;
import com.mite.client.MiteClientInputRules;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
/** atv521-527 imposes world chat without dropping the existing mouse capture (bfe738). */
@Mixin(Gui.class) public abstract class R196ChatMouseCaptureMixin {
 @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method="setScreen",at=@At(value="INVOKE",target="Lnet/minecraft/client/MouseHandler;releaseMouse()V"))
 private void mite$keepWorldChatCapture(MouseHandler mouse,com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original){if(!MiteClientInputRules.worldChat(((Gui)(Object)this).screen()))original.call(mouse);}
}
