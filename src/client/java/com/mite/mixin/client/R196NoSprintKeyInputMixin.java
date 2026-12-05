package com.mite.mixin.client;

import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * R196 无疾跑键（aul:57-73；bew 的移动输入只有前后左右/跳/潜行）：宿主 {@code Input.sprint} 恒为 false。
 * 见 {@link R196NoSprintKeyMixin}。
 */
@Mixin(KeyboardInput.class)
public abstract class R196NoSprintKeyInputMixin {
	@ModifyArg(method = "tick()V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Input;<init>(ZZZZZZZ)V"), index = 6)
	private boolean mite$noHostSprintKey(boolean sprint) {
		return false;
	}
}
