package com.mite.mixin;

import com.mite.content.MiteCurse;
import com.mite.player.MitePlayerData;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 {@code Curse.cannot_run}：受诅咒玩家不能疾跑（{@code bex:444} / {@code bdc:474-480}）。
 * 服务端/远端玩家在 Entity setter 拦截；本地玩家由已配套注册的 client LivingEntity setter
 * 先规范参数并记录 f600，故此处跳过，避免无诅咒 true 请求重复 learn-query。
 */
@Mixin(Entity.class)
public class R196CurseCantRunMixin {
	@Inject(method = "setSprinting", at = @At("HEAD"), cancellable = true)
	private void mite$curseCantRun(boolean sprinting, CallbackInfo ci) {
		if (!sprinting || !((Object) this instanceof Player player) || player.isLocalPlayer()) {
			return;
		}

		if (((MitePlayerData) player).mite$hasCurse(MiteCurse.CANNOT_RUN, true)) {
			ci.cancel();
		}
	}
}
