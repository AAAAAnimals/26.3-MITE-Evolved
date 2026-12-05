package com.mite.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.Monster;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MOB-AUDIT（2026-10-29，元素/傀儡链 P2-4）：铁傀儡被敌对生物碰撞时 1/20 概率把对方设为目标。
 *
 * <pre>
 * canonical sd.java:63-70（重写 applyEntityCollision）
 *   protected void n(nn e) {
 *      if (e instanceof th && this.aD().nextInt(20) == 0) this.d((of) e);  // RNG 总是消耗
 *      super.n(e);
 *   }
 * </pre>
 *
 * <p>26.3 把碰撞响应统一成 {@code Entity.push(Entity)}（{@code Entity.java:1920}），铁傀儡不再覆写 ⇒ 需要本 mixin。
 * <b>RNG 语义</b>：canonical 只要对方是 {@code th}（敌对）就**无条件**消耗一次 {@code nextInt(20)}；
 * 这里同样「先判类型、再抽数」以保持随机流一致。
 *
 * <p><b>注入目标</b>：{@code Entity.push(Entity)} 是唯一声明点（IronGolem/Mob 均未覆写），用 {@code instanceof} 收窄。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(Entity.class)
public abstract class R196IronGolemPushMixin {

	@Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"))
	private void mite$r196GolemCollideTarget(Entity other, CallbackInfo ci) {
		if (!((Object) this instanceof IronGolem golem)) {
			return;
		}

		// canonical th = 敌对生物（26.3 对应 Monster）
		if (other instanceof Monster && golem.getRandom().nextInt(20) == 0 && other instanceof LivingEntity living) {
			golem.setTarget(living);
		}
	}
}
