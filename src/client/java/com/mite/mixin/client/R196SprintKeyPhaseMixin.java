package com.mite.mixin.client;

import com.mite.client.MiteKeyBinds;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** atv:1583-1585: consume Tab presses in the in-game key phase, before entity update. */
@Mixin(Minecraft.class)
public abstract class R196SprintKeyPhaseMixin {
	@Inject(method = "handleKeybinds()V", at = @At("HEAD"))
	private void mite$sprintKeyPhase(CallbackInfo ci) {
		MiteKeyBinds.consumeKeyClicks((Minecraft) (Object) this);
	}
}
