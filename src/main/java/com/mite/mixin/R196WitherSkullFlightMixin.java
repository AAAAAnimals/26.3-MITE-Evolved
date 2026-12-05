package com.mite.mixin;

import com.mite.content.MiteEntityFX;
import com.mite.content.MiteR196Projectile;
import com.mite.content.MiteRaycastPolicies;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.phys.EntityHitResult;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #40：R196 凋灵头（canonical {@code uv extends uj}，策略 {@code setForBluntProjectile}）。
 *
 * <p>飞行由 {@code R196HurtingProjectileFlightMixin} 改用 R196 射线 + R196 加速/阻力次序；命中仍交回现代
 * {@code onHit}（爆炸 + 凋零）。
 *
 * <p><b>命中补充（canonical {@code uv.onImpact}）</b>：命中**生物**时按难度**无条件**施加凋零——
 * {@code q.r==2 → 10s}、{@code ==3 → 40s}，放大等级 1（{@code nj(ni.v.H, 20*var2, 1)}），**不**以「伤害是否生效」为门。
 * 现代 {@code WitherSkull.onHitEntity:78-89} 把凋零包在 {@code wasHurt &&} 内（{@code hurtServer} 返回 false 时不施加）
 * ⇒ 本注入在 TAIL 补齐 R196 的无条件语义（目标已有同效果时不重复刷新，结果等价）。
 */
@Mixin(WitherSkull.class)
public abstract class R196WitherSkullFlightMixin implements MiteR196Projectile {
	@Override
	public MiteRaycastPolicies mite$r196ProjectilePolicies() {
		return MiteRaycastPolicies.FOR_BLUNT_PROJECTILE;
	}

	/** canonical {@code uv.onImpact}：命中生物无条件施加凋零（难度 10/40 秒、放大 1）。 */
	@Inject(method = "onHitEntity", at = @At("TAIL"))
	private void mite$r196UnconditionalWither(EntityHitResult hitResult, CallbackInfo ci) {
		WitherSkull self = (WitherSkull) (Object) this;

		if (!(self.level() instanceof ServerLevel level)
				|| !(hitResult.getEntity() instanceof LivingEntity living)) {
			return;
		}

		int seconds = level.getDifficulty() == Difficulty.NORMAL ? 10
				: level.getDifficulty() == Difficulty.HARD ? 40 : 0;

		if (seconds > 0) {
			living.addEffect(new MobEffectInstance(MobEffects.WITHER, 20 * seconds, 1), self.getEffectSource());
		}
	}

	/**
	 * canonical {@code uv.onImpact:34-36}：{@code this.a.heal(5.0F, EnumEntityFX.vampiric_gain)} —— 击杀后同时回血
	 * <b>并</b>发出回血特效；26.3 {@code WitherSkull.onHitEntity:71} 只调普通 {@code heal(5.0F)}，缺少该特效信号。
	 * 伤害/回血/施加凋零/爆炸的相对次序与 canonical 一致（本重定向不改次序，只补特效）。
	 */
	@Redirect(method = "onHitEntity",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;heal(F)V"))
	private void mite$r196VampiricGainOnKill(LivingEntity owner, float amount) {
		owner.heal(amount);

		if (owner.level() instanceof ServerLevel serverLevel) {
			MiteEntityFX.vampiricGain(serverLevel, owner);
		}
	}

	/**
	 * canonical {@code uv.onImpact:33}：{@code new Damage(nb.a(this.a), 8.0F)} —— {@code nb.a(of)}
	 * （{@code nb.java:44-46}）= {@code new nc("mob", owner)}，即<b>普通 mob attack</b> 伤害类型（有攻击者、无直接投掷物），
	 * 26.3 的 {@code damageSources().witherSkull(this, owner)} 是独立 {@code wither_skull} 类型（抗性/护甲/死亡消息分支都按它走）。
	 * 无主分支保持 {@code uv:38} 的 {@code nb.k}（magic），即沿用宿主传入的 source。
	 */
	@Redirect(method = "onHitEntity",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/world/entity/Entity;hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
	private boolean mite$r196MobAttackDamage(Entity target, ServerLevel level, DamageSource source, float amount) {
		WitherSkull self = (WitherSkull) (Object) this;

		if (self.getOwner() instanceof LivingEntity owner) {
			return target.hurtServer(level, owner.damageSources().mobAttack(owner), amount);
		}

		return target.hurtServer(level, source, amount);
	}

	/**
	 * canonical {@code uv.onImpact:28-60} 全程<b>没有</b>附魔后效调用（R196 凋灵头命中不触发武器附魔/击退附魔后效）；
	 * 26.3 {@code WitherSkull.onHitEntity:69} 在目标存活时调 {@code EnchantmentHelper.doPostAttackEffects}。
	 * 只清空该调用的语义，{@code hurtServer} 的返回值处理与后续回血/凋零分支保持原样。
	 */
	@Redirect(method = "onHitEntity",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;doPostAttackEffects(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;)V"))
	private static void mite$r196NoPostAttackEffects(ServerLevel level, Entity victim, DamageSource source) {
	}
}
