package com.mite.mixin.client;
import com.mite.client.MiteClientInputRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
/** atv1129 guards both click entries; world chat remains separate from a mouse-handling GUI. */
@Mixin(Minecraft.class) public abstract class R196ClientInputMixin {
 @Inject(method="startAttack",at=@At("HEAD"),cancellable=true) private void mite$attack(CallbackInfoReturnable<Boolean> ci){if(!MiteClientInputRules.clicksEnabled())ci.setReturnValue(false);}
 @Inject(method="startUseItem",at=@At("HEAD"),cancellable=true) private void mite$use(CallbackInfo ci){if(!MiteClientInputRules.clicksEnabled())ci.cancel();}
 @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method={"tick","handleKeybinds"},at=@At(value="INVOKE",target="Lnet/minecraft/client/gui/Gui;screen()Lnet/minecraft/client/gui/screens/Screen;"))
 private Screen mite$worldChatInput(Screen screen){return MiteClientInputRules.mouseScreen(screen);}
}
