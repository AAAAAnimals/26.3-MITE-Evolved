package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteProjectileFlight;
import com.mite.content.MiteR196Projectile;
import com.mite.content.MiteRaycastCollision;

import java.util.function.Predicate;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.phys.HitResult;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #40：R196 投掷物飞行（canonical {@code uq.EntityThrowable.l_():152-176}）。
 *
 * <p>仅对实现 {@link MiteR196Projectile} 的投掷物（{@code MiteThrownWeb} 自行处理命中；{@code Snowball} 交回现代命中）生效；
 * 其它投掷物完全走原版路径。现代 {@code ThrowableProjectile.tick:44-63} 的语义映射：
 * <ul>
 *   <li>{@code applyGravity()}/{@code applyInertia()} 置空 → 延后到 {@code tick} 末，复刻 R196「先位移、后
 *       {@code *0.99}（水中 0.8）再 {@code y-=0.03}」的次序；</li>
 *   <li>{@code ProjectileUtil.getHitResultOnMoveVector} 换成 R196 射线（{@link MiteProjectileFlight#raycastImpact}）：
 *       投掷物自行处理命中者返回 MISS（现代以「当前位置 + 全动量」位移 = R196 {@code u+=x}）；否则把命中转成现代
 *       {@code HitResult} 交回命中间；</li>
 *   <li>TAIL 施加 R196 阻力 + 重力（{@link MiteProjectileFlight#applyInertiaAndGravity}）。</li>
 * </ul>
 * 详细适配与最小续接点见 {@link MiteProjectileFlight} 类注释。
 */
@Mixin(ThrowableProjectile.class)
public abstract class R196ThrowableFlightMixin extends net.minecraft.world.entity.projectile.Projectile {
	protected R196ThrowableFlightMixin(net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.projectile.Projectile> type,
			net.minecraft.world.level.Level level) {
		super(type, level);
	}

	@Unique
	private boolean mite$r196Flight;
	@Unique
	private boolean mite$r196WaterBeforeMovement;

	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$r196Begin(CallbackInfo ci) {
		this.mite$r196Flight = (Object) this instanceof MiteR196Projectile;
		if (this.mite$r196Flight) {
			// uq:122-126: consume the previous portal flag and refresh cached water before raycast/movement.
			super.tick();
			this.mite$r196WaterBeforeMovement = com.mite.content.MiteWetTicks.isInWaterMaterial(this);
		}
	}

	@WrapOperation(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/projectile/Projectile;tick()V"))
	private void mite$r196ParentAlreadyTicked(net.minecraft.world.entity.projectile.ThrowableProjectile self,
			Operation<Void> original) {
		if (!this.mite$r196Flight) original.call(self);
	}

	/** {@code applyGravity} 置空（仅 R196 投掷物）；交由 TAIL 以 R196 次序施加。 */
	@WrapOperation(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/projectile/ThrowableProjectile;applyGravity()V"))
	private void mite$r196DeferGravity(ThrowableProjectile self, Operation<Void> original) {
		if (this.mite$r196Flight) {
			return;
		}

		original.call(self);
	}

	/** {@code applyInertia} 置空（仅 R196 投掷物）；交由 TAIL 以 R196 次序施加。 */
	@WrapOperation(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/projectile/ThrowableProjectile;applyInertia()V"))
	private void mite$r196DeferInertia(ThrowableProjectile self, Operation<Void> original) {
		if (this.mite$r196Flight) {
			return;
		}

		original.call(self);
	}

	/**
	 * 现代 {@code ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity)} 换成 R196 射线。
	 * 命中若由投掷物自行处理（{@link MiteR196Projectile#mite$onImpact} 返回 {@code true}，如蜘蛛网）则返回
	 * MISS（现代以「当前位置 + 全动量」位移、不再走现代命中）；否则把 R196 命中转成现代 {@code HitResult}
	 * 交回 {@code hitTargetOrDeflectSelf}（保留各投掷物既有 {@code onHit*}/mixin，如雪球伤害）。
	 */
	@WrapOperation(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/projectile/ProjectileUtil;getHitResultOnMoveVector(Lnet/minecraft/world/entity/Entity;Ljava/util/function/Predicate;)Lnet/minecraft/world/phys/HitResult;"))
	private static HitResult mite$r196HitResult(Entity source, Predicate<Entity> matching,
			Operation<HitResult> original) {
		if (source instanceof MiteR196Projectile projectile) {
			MiteRaycastCollision collision = MiteProjectileFlight.raycastImpact(source, projectile, 5,
					MiteProjectileFlight.OwnerMatch.EQ);

			if (collision == null || projectile.mite$onImpact(collision)) {
				return MiteProjectileFlight.missHitResult(source);
			}

			return MiteProjectileFlight.toHitResult(collision);
		}

		return original.call(source, matching);
	}

	/** R196 {@code uq:203-217} 的阻力 + 重力（逐类重力 {@code e()}），延后至此施加。 */
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$r196End(CallbackInfo ci) {
		if (this.mite$r196Flight) {
			MiteProjectileFlight.applyInertiaAndGravity((ThrowableProjectile) (Object) this,
					(MiteR196Projectile) (Object) this, this.mite$r196WaterBeforeMovement);
		}
	}
}
