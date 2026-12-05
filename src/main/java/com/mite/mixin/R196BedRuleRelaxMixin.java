package com.mite.mixin;

import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * R196 允许**白天躺在床上**（但不会入睡）：{@code jv.tryToSleepInBedAt:1034-1050} 只做
 * 「床边敌对 / 无遮蔽 / 饥饿 / 阻塞 / 中毒 / 挖掘」六项拒绝，**没有时间门**；真正的时间窗在
 * {@code js:187}（只在夜间窗口发出入睡信号，见 {@code MiteSleepFastForward.inSleepWindow}）。
 *
 * <p>26.3 的 {@code Player.tick:249-253} 会每 tick 检查
 * {@code abstractBedBlock.getBedRule(level,pos).canSleep(level)}，白天直接
 * {@code stopSleepInBed(false,true)} ⇒ 躺下即被弹起。此 mixin 仅对 {@code WHEN_DARK}（普通床）放行，
 * {@code NEVER}（下界/末地爆炸床）保持原判定。
 */
@Mixin(Player.class)
public abstract class R196BedRuleRelaxMixin {
	@Redirect(method = "tick",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/world/attribute/BedRule;canSleep(Lnet/minecraft/world/level/Level;)Z"))
	private boolean mite$allowDaytimeLying(BedRule rule, Level level) {
		return rule.canSleep(level) || rule.canSleep() == BedRule.Rule.WHEN_DARK;
	}
}
