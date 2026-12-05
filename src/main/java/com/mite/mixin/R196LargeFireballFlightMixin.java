package com.mite.mixin;

import com.mite.content.MiteR196Projectile;
import com.mite.content.MiteRaycastPolicies;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 工单 #40：R196 大火球飞行 + 爆炸源（canonical {@code um extends uj}，策略 {@code setForBluntProjectile}）。
 *
 * <p>飞行由 {@code R196HurtingProjectileFlightMixin} 改用 R196 射线 + 加速/阻力次序。
 *
 * <p><b>爆炸源</b>：canonical {@code um.onImpact}` = `this.q.newExplosion((nn)null, u, v, w, e, e, true, mobGriefing)`
 * ——**源实体为 `null`**（无击杀归属）；现代 {@code LargeFireball.onHit:36} 传 `this`（有归属）⇒ 本 mixin 把该调用的
 * source 改为 `null`（其余参数不变）。实体伤害（6.0F）与 `WitherSkull` 的 `explode(this, …)`（R196 亦为 `this`）**不动**。
 */
@Mixin(LargeFireball.class)
public abstract class R196LargeFireballFlightMixin implements MiteR196Projectile {
	@Override
	public MiteRaycastPolicies mite$r196ProjectilePolicies() {
		return MiteRaycastPolicies.FOR_BLUNT_PROJECTILE;
	}

	/** canonical {@code um.onImpact}：爆炸源为 {@code null}。 */
	@Redirect(method = "onHit", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/Level;explode(Lnet/minecraft/world/entity/Entity;DDDFZLnet/minecraft/world/level/Level$ExplosionInteraction;)V"))
	private void mite$r196NullExplosionSource(Level level, Entity source, double x, double y, double z, float radius,
			boolean fire, Level.ExplosionInteraction interaction) {
		var previous = com.mite.content.MiteExplosionSizes.setExplicit(new com.mite.content.MiteExplosionSizes.Size(radius, radius));
		try {
			level.explode(null, x, y, z, radius, true, interaction);
		} finally {
			com.mite.content.MiteExplosionSizes.setExplicit(previous);
		}
	}
}
