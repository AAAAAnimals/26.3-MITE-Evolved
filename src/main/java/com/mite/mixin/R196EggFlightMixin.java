package com.mite.mixin;

import com.mite.content.MiteR196Projectile;
import com.mite.content.MiteRaycastPolicies;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEgg;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 工单 #40：R196 蛋飞行 + 命中伤害（canonical {@code ur extends uq}）。
 *
 * <p>飞行共用 {@code uq.l_():152-176}（策略 {@code setForBluntProjectile}）⇒ 本 mixin 把 {@code ThrownEgg}
 * 标记为实现 {@link MiteR196Projectile}，由 {@code R196ThrowableFlightMixin} 改用 R196 射线 + R196 阻力/重力次序。
 *
 * <p><b>伤害</b>：R196 {@code ur.onImpact:16-18} 命中实体 `attackEntityFrom(..., <b>1.0F</b>)`；现代
 * {@code ThrownEgg.onHitEntity:61-64} 用 {@code hurt(source, 0.0F)} ⇒ 此处重定向为 1.0F。
 *
 * <p>小鸡生成（{@code ur:20-32}：{@code nextInt(8)==0 → 1}、{@code nextInt(32)==0 → 4}、`setGrowingAgeToNewborn`）
 * 与 8×碎裂粒子（{@code ur:34-36}）由现代 {@code ThrownEgg.onHit:66-94} 表达（等价；现代多出
 * `CHICKEN_VARIANT`/`fudgePositionAfterSizeChange` 属现代增益）。
 */
@Mixin(ThrownEgg.class)
public abstract class R196EggFlightMixin implements MiteR196Projectile {
	@Override
	public MiteRaycastPolicies mite$r196ProjectilePolicies() {
		return MiteRaycastPolicies.FOR_BLUNT_PROJECTILE;
	}

	/** R196 {@code ur:17}：`attackEntityFrom(..., 1.0F)`；现代 {@code ThrownEgg} 为 0.0F。 */
	@Redirect(method = "onHitEntity", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)V"))
	private void mite$r196EggHurt(Entity entity, DamageSource source, float vanillaDamage) {
		entity.hurt(source, 1.0F);
	}
}
