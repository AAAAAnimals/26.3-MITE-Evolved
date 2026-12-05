package com.mite.mixin;

import com.mite.content.MiteLivestock;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.TemptGoal;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * canonical {@code qu.java:25-36}（EntityAITempt.a()）：
 * <pre>
 * if (this.a instanceof EntityLivestock && this.a.hasFullHealth()) {
 *     if (!livestock.isWell() &amp;&amp; !livestock.isHungry()) return false;
 * }
 * </pre>
 * 即「满血 && 既不生病也不饿」的家畜**不跟随**诱食物品。
 *
 * <p>26.3 的牛/羊/鸡用原版 {@code TemptGoal}，猪的 {@code R196PigGoalsMixin} 重建的
 * TemptGoal 也没有这道门 ⇒ 端口家畜在生病/饥饿时仍会跟着玩家跑。这里在
 * {@code canUse()} 的 RETURN 处按 canonical 把结果改成 false（放在 RETURN 是为了
 * 保留原版开头 {@code calmDown--} 的副作用）。
 */
@Mixin(TemptGoal.class)
public abstract class R196LivestockTemptMixin {

	@Shadow
	protected Mob mob;

	@Inject(method = "canUse", at = @At("RETURN"), cancellable = true)
	private void mite$livestockTemptGate(CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValueZ()) {
			return;
		}
		Mob self = this.mob;
		if (!MiteLivestock.isR196Livestock(self)) {
			return;
		}
		MiteLivestock livestock = (MiteLivestock) self;
		if (self.getHealth() >= self.getMaxHealth() && !livestock.mite$isWell() && !livestock.mite$isHungry()) {
			cir.setReturnValue(false);
		}
	}
}
