package com.mite.mixin;

import com.mite.content.MiteParticles;
import com.mite.content.MiteR196Projectile;
import com.mite.content.MiteRaycastPolicies;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 工单 #40：R196 末影珍珠飞行 + 命中（canonical {@code us extends uq}）。
 *
 * <p><b>飞行</b>：共用 {@code uq.l_():152-176}（策略 {@code setForBluntProjectile}）⇒ 本 mixin 把
 * {@code ThrownEnderpearl} 标记为实现 {@link MiteR196Projectile}，由 {@code R196ThrowableFlightMixin}
 * 改用 R196 射线 + R196 阻力/重力次序。
 *
 * <p>传送目标口径一致：R196 {@code us:35} 用 {@code this.u/v/w}（本 tick 未位移前的落点 = {@code onImpact}
 * 在 {@code u+=x} 之前调用），现代 {@code ThrownEnderpearl.onHit:104} 用 {@code this.oldPosition()}
 * （tick 起始位置）⇒ 同义。
 *
 * <p><b>命中差异（{@code us.onImpact:15-43} → 本 mixin 逐项对齐）</b>：
 * <ul>
 *   <li>R196 **无**对施放者伤害 ⇒ 现代 {@code hurtServer(..., enderPearl, 5.0F)} 重定向为 no-op；</li>
 *   <li>R196 **无**末影螨 ⇒ 现代 {@code random.nextFloat() < 0.05F} 分支重定向为 1.0F，不调用随机源；</li>
 *   <li>R196 音效 = {@code mob.endermen.portal} ⇒ 现代 {@code playSound} 内 `PLAYER_TELEPORT` 换为
 *       {@code SoundEvents.ENDERMAN_TELEPORT}；</li>
 *   <li>R196 无传送门冷却 ⇒ 现代 {@code isOnPortalCooldown() → owner.setPortalCooldown()} 保留（登记：现代增益）。</li>
 * </ul>
 *
 * <p><b>命中实体窄修复</b>：R196 {@code us.onImpact:15-18} 使用 {@code 1.0F} 的 knockback-only
 * 伤害载荷；现代 {@code onHitEntity:79-82} 传入 {@code 0.0F}。此处沿用投射物伤害桥，将现代调用改为
 * {@code 1.0F}；项目现有伤害桥接只直接恢复该数值参数，R196 的完整 knockback-only Damage 标志仍单独登记为适配残余。
 *
 * <p><b>登记（适配，最小续接点）**：① R196 粒子 {@code EnumParticle.portal_underworld}（MITE 自定义纹理）未接，
 * 沿用现代 {@code ParticleTypes.PORTAL}（同为 32 个、同分布）；② R196 knockback-only 的完整 Damage
 * 标志在现代伤害 API 中没有直接等价物，仍需独立适配；③ 现代安全落点/`isAcceptingMessages`/chunk ticket/死亡消失规则属现代增益，保留；
 * ④ {@code resetCurrentImpulseContext} 等现代清理保留。
 */
@Mixin(ThrownEnderpearl.class)
public abstract class R196EnderPearlFlightMixin implements MiteR196Projectile {
	@Override
	public MiteRaycastPolicies mite$r196ProjectilePolicies() {
		return MiteRaycastPolicies.FOR_BLUNT_PROJECTILE;
	}

	/** R196 {@code us:15-43} 无对施放者伤害；现代 {@code onHit} 施加 5.0F `enderPearl` 伤害 ⇒ 置空。 */
	@Redirect(method = "onHit", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerPlayer;hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
	private boolean mite$r196NoEnderPearlSelfDamage(ServerPlayer player, ServerLevel level, DamageSource source,
			float amount) {
		return false;
	}


	/** R196 {@code us:15-18} 的实体命中伤害参数为 1.0F；现代 {@code onHitEntity} 传 0.0F。 */
	@Redirect(method = "onHitEntity", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)V"))
	private void mite$r196PearlHit(Entity entity, DamageSource source, float vanillaDamage) {
		entity.hurt(source, 1.0F);
	}

	@Redirect(method = "onHit", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/util/RandomSource;nextFloat()F", ordinal = 0), require = 1, allow = 1)
	private float mite$r196NoEndermite(net.minecraft.util.RandomSource random) {
		return 1.0F;
	}

	/** R196 音效 `mob.endermen.portal`（现代 `playSound` 内用 `PLAYER_TELEPORT`）。 */
	@Redirect(method = "playSound", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/Entity;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;)V"))
	private void mite$r196EndermanPortalSound(Level level, Entity except, double x, double y, double z,
			SoundEvent sound, SoundSource source) {
		level.playSound(except, x, y, z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS);
	}

	/** R196 {@code us:20-25}：32× {@code EnumParticle.portal_underworld}（{@code bej} type 0）——现代用 {@code ParticleTypes.PORTAL} ⇒ 换类型。 */
	@Redirect(method = "onHit", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
	private void mite$r196PortalUnderworldParticle(Level level, ParticleOptions particle, double x, double y, double z,
			double xd, double yd, double zd) {
		level.addParticle(particle == ParticleTypes.PORTAL ? MiteParticles.UNDERWORLD_PORTAL : particle, x, y, z, xd, yd,
				zd);
	}
}
