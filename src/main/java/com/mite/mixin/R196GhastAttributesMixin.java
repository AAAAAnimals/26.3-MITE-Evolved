package com.mite.mixin;

import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Ghast;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * R196 恶魂（{@code tj}，{@code extends tm}）。
 *
 * <ul>
 *   <li>属性：{@code tj.java:46-49} 只写 maxHealth <b>10</b>；{@code tj} 不写 {@code tp.d}
 *       ⇒ 移速取 {@code of.java:98-105} 的 bf()==false 默认 <b>0.1</b>；followRange 取
 *       {@code og.java:60-63} 的 <b>16</b>（不是 tm 的 32）。</li>
 *   <li>和平难度消失：{@code tj.java:52-55}（{@code q.r} = 难度，0 = 和平 ⇒ {@code this.x()}），见 {@code R196GhastDespawnMixin}。</li>
 * </ul>
 *
 * <p><b>MOB-AUDIT 修复（2026-10-29：属性核定 + animal/aerial 链 P0-1）</b>。
 */
@Mixin(Ghast.class)
public class R196GhastAttributesMixin {

	@ModifyReturnValue(method = "createAttributes", at = @At("RETURN"))
	private static AttributeSupplier.Builder mite$r196GhastAttributes(AttributeSupplier.Builder original) {
		return original.add(Attributes.MAX_HEALTH, 10.0)
				.add(Attributes.MOVEMENT_SPEED, 0.1)
				.add(Attributes.FOLLOW_RANGE, 16.0);
	}

	/**
	 * tj.java:83-92：恶魂索敌只有 bl() 内 getClosestVulnerablePlayer(100.0)/br=20（由
	 * {@code R196GhastTargetingMixin} 承接）。宿主 NearestAttackableTargetGoal（randomInterval 10、
	 * FOLLOW_RANGE 16、|dy|≤4）会额外消费 RNG，并在 TargetGoal.canContinueToUse 越出 16 格时
	 * stop() ⇒ setTarget(null)，与 100 格选取互相打架、使射击 goal 反复重启。⇒ 移除。
	 */
	@Inject(method = "registerGoals", at = @At("TAIL"))
	private void mite$r196RemoveHostTargeting(CallbackInfo ci) {
		((MobGoalSelectorAccessor) (Object) this).mite$targetSelector().removeAllGoals(goal -> true);
	}
}
