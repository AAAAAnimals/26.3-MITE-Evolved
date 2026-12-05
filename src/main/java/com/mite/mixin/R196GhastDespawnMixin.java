package com.mite.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Ghast;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 恶魂和平难度消失。
 *
 * <pre>
 * canonical tj.java:52-55（updateEntityActionState）
 *   if (!this.q.I &amp;&amp; this.q.r == 0) this.x();   // abw.r = 难度（abw:5508 r==3 困难），0 = 和平
 * </pre>
 *
 * <p>2026-11-12 上机修复：旧实现把 {@code q.r} 误读为维度，导致恶魂在主世界被立即删除（召唤即消失）。
 *
 * <p>26.3 的 {@code Ghast} 没有覆写 {@code tick}（声明在 {@code Mob.java:344}），
 * 所以注入点挂在 {@code Mob#tick} 上并用 {@code instanceof} 收窄。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(Mob.class)
public abstract class R196GhastDespawnMixin {

	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$r196GhastPeacefulDespawn(CallbackInfo ci) {
		Mob self = (Mob) (Object) this;

		if (!(self instanceof Ghast)) {
			return;
		}

		if (!self.level().isClientSide() && self.level() instanceof net.minecraft.server.level.ServerLevel serverLevel
				&& serverLevel.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
			self.discard();
		}
	}
}
