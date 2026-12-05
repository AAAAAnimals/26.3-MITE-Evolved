package com.mite.mixin;

import com.mite.content.MiteAIRetarget;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 {@code og.java:1577-1596} {@code setTarget(of target)} 的外部写入语义。
 *
 * <p>宿主 {@code Mob.setTarget(LivingEntity)}（{@code reference/mc-26.3-src/net/minecraft/world/entity/Mob.java:252-254}）
 * 只做 {@code this.target = this.asValidTarget(target)}，没有 R196 的 {@code AI_retarget} 旁路；
 * 该旁路由 {@link MiteAIRetarget} 承载，消费方是 {@code MiteNearestAttackableTargetGoal}（对应 canonical
 * {@code qy.java:95-113}）。
 *
 * <p>顺序：HEAD 注入 ⇒ 记录「外部指定」hint；随后原方法照常写宿主 target，行为不变。
 * 目标 AI 自身的写入由 {@link MiteAIRetarget#beginAiAssignment(Mob)} 括起来，不会回流（对应 canonical
 * {@code qy.java:140} 走 {@code d(target)} 而非 {@code setTarget}）。
 */
@Mixin(Mob.class)
public abstract class R196MobSetTargetMixin {
	@Inject(method = "setTarget", at = @At("HEAD"))
	private void mite$noteExternalTarget(LivingEntity target, CallbackInfo ci) {
		MiteAIRetarget.noteExternalAssignment((Mob) (Object) this, target);
	}
}
