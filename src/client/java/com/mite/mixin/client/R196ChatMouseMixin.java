package com.mite.mixin.client;
import com.mite.client.MiteClientInputRules;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
/** atv1434-1462: mouse buttons and wheel still reach world bindings during imposed world chat. */
@Mixin(MouseHandler.class) public abstract class R196ChatMouseMixin {
 @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method={"onButton","onScroll","handleAccumulatedMovement"},at=@At(value="INVOKE",target="Lnet/minecraft/client/gui/Gui;screen()Lnet/minecraft/client/gui/screens/Screen;"))
 private Screen mite$chatMouse(Screen screen){return MiteClientInputRules.mouseScreen(screen);}
}
