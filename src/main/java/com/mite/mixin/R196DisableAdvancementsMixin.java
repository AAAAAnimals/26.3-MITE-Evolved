package com.mite.mixin;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.PlayerAdvancements;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * O-307（FS-CLIENT-01）：**禁用原版 advancement**。
 *
 * <p>canonical：R196（1.6.4）**没有 advancement 系统**，所有成就都走 MITE 自己的
 * {@code kp}/{@code MITE} 成就（{@code kp.java}、{@code jw}/{@code MiteAchievementGrant}）。
 * 端口当前只按 26 条白名单剔除部分 advancement 数据（{@code MiteContentRemoval:128-129,220}），
 * 其余仍会被授予——包括"甜蜜的梦"这类 R196 不存在的判定（原版在同一处也能在**入睡失败**时触发）。
 *
 * <p>做法：在 {@code PlayerAdvancements.award(AdvancementHolder, String)} 的 HEAD 直接返回 false
 * ⇒ 原版 advancement 永远不会被授予/存档/广播；MITE 成就走 {@code MiteWorldAchievements} 独立通道，不受影响。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(PlayerAdvancements.class)
public abstract class R196DisableAdvancementsMixin {
	@Inject(method = "award", at = @At("HEAD"), cancellable = true)
	private void mite$r196NoVanillaAdvancements(AdvancementHolder advancement, String criterion,
			CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(false); // R196 无 advancement：一律不授予
	}
}
