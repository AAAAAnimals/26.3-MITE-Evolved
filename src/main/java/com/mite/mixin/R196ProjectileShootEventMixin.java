package com.mite.mixin;

import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownExperienceBottle;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A-164：现代 {@code Projectile.tick()} 在首 tick 广播 {@code GameEvent.PROJECTILE_SHOOT}，R196 没有该事件。
 *
 * <pre>
 * 26.3 Projectile.java:129-139
 *   public void tick() {
 *      if (!this.hasBeenShot) {
 *         this.gameEvent(GameEvent.PROJECTILE_SHOOT, this.getOwner());
 *         this.hasBeenShot = true;
 *      }
 *      this.checkLeftOwner();
 *      super.tick();
 *      this.leftOwnerChecked = false;
 *   }
 *
 * R196 uq（投掷物）。l_()（tick）:121-219 全程无 game-event 调用 —— 嗅探器/监守者的听觉链
 * 在 R196 里不会被投掷经验瓶触发。
 * </pre>
 *
 * <p>修法：在 {@code tick} 的 HEAD，对 MITE 玩法链里的投掷物先把 {@code hasBeenShot} 置真，
 * 使现代那段分支整段跳过（不广播事件、也不重复写字段）。只拦 R196 使用到的投掷物类型
 * （当前为 {@link ThrownExperienceBottle}），原版箭/雪球/蛋保持 26.3 行为。
 *
 * <p><b>未游戏验证</b>：需上机确认投掷经验瓶不再触发 sculk sensor / 监守者听觉（夜窗执行）。
 */
@Mixin(Projectile.class)
public abstract class R196ProjectileShootEventMixin {

	@Shadow
	private boolean hasBeenShot;

	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$r196SkipShootGameEvent(CallbackInfo ci) {
		if (!this.hasBeenShot && ((Object) this) instanceof ThrownExperienceBottle) {
			this.hasBeenShot = true;
		}
	}
}
