package com.mite.mixin;

import com.mite.content.MiteProjectileFlight;
import com.mite.content.MiteR196Projectile;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #40：R196 投掷物**发射散布**（canonical {@code uq.uq(world, owner):29-61} + {@code uq.c(...):84-102}）。
 *
 * <p>现代 {@code Projectile.shootFromRotation} 用 {@code normalize() + random.triangle(0, 0.0172275F*uncertainty)}
 * ×pow，并**叠加发射者当前动量**（{@code Projectile.java:188-189}）；R196 为
 * {@code normalize() + nextGaussian()*0.0075F*wander} ×pow，且**不**叠加发射者动量，{@code wander} 由等级/水中决定
 * （见 {@link MiteProjectileFlight#r196ThrowerWander}）。仅对实现 {@link MiteR196Projectile} 的投掷物生效
 * （网页/雪球/蛋/末影珍珠/药水/经验瓶）。
 *
 * <p><b>登记（适配，最小续接点）**：① R196 {@code isSuspendedInLiquid()} 以 {@code isInWater()} 表达；
 * ② 依赖 vanilla 传入的 {@code pow}/{@code yOffset} 与 R196 逐类 {@code c()}/{@code d()} 同值
 * （雪球/蛋/珍珠 1.5、经验瓶 0.7、药水 0.5、网 0.8；俯仰偏移经验瓶/药水 -20、网 0）；③ 现代
 * {@code needsSync=true} 保留（R196 无对应标志，但客户端同步需要）；④ 不叠加发射者动量（R196 行为）。
 */
@Mixin(Projectile.class)
public abstract class R196ThrowableLaunchMixin {
	@Inject(method = "getMovementToShoot", at = @At("HEAD"), cancellable = true)
	private void mite$r196ArrowDistribution(double x, double y, double z, float speed, float wander,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Vec3> cir) {
		Projectile self = (Projectile) (Object) this;
		if (self instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow)
			cir.setReturnValue(MiteProjectileFlight.r196ArrowMovement(self, x, y, z, speed, wander));
		else if (self instanceof net.minecraft.world.entity.projectile.ThrowableProjectile && self instanceof MiteR196Projectile) {
			MiteProjectileFlight.r196Launch(self, new Vec3(x, y, z), speed, wander);
			cir.setReturnValue(self.getDeltaMovement());
		}
	}

	@Inject(method = "shootFromRotation", at = @At("HEAD"), cancellable = true)
	private void mite$r196ShootFromRotation(Entity source, float xRot, float yRot, float yOffset, float pow,
			float uncertainty, CallbackInfo ci) {
		Projectile self = (Projectile) (Object) this;

		// 仅 `uq` 投掷物族（ThrowableProjectile）；箭（AbstractArrow）/火球（AbstractHurtingProjectile）各有自己的发射式。
		if (!(self instanceof net.minecraft.world.entity.projectile.ThrowableProjectile)
				|| !(self instanceof MiteR196Projectile)) {
			return;
		}

		// uq:39-42: float division then multiplication; retain 0.4F before float sqrt.
		float yaw = yRot / 180.0F * (float) Math.PI;
		float pitch = xRot / 180.0F * (float) Math.PI;
		float xd = -Mth.sin(yaw) * Mth.cos(pitch) * 0.4F;
		float yd = -Mth.sin((xRot + yOffset) / 180.0F * (float) Math.PI) * 0.4F;
		float zd = Mth.cos(yaw) * Mth.cos(pitch) * 0.4F;

		MiteProjectileFlight.r196Launch(self, new Vec3(xd, yd, zd), pow,
				MiteProjectileFlight.r196ThrowerWander(source));
		self.needsSync = true;
		ci.cancel();
	}
}
