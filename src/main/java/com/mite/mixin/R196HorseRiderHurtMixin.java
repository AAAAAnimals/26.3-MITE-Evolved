package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MOB-AUDIT（2026-10-29，动物/飞行链 P0-3）：马匹受击反应（R196 {@code rs.java:287-324}）。
 *
 * <pre>
 * public EntityDamageResult attackEntityFrom(Damage damage) {
 *    if (this.n != null &amp;&amp; this.n.equals(damage.getResponsibleEntity())) return null;  // 骑手打不到自己的马
 *    EntityDamageResult r = super.attackEntityFrom(damage);
 *    if (r != null &amp;&amp; !r.entityWasDestroyed()) {
 *       if (r.getAmountOfHealthLost() >= 4.0F &amp;&amp; damage.getResponsibleEntity() instanceof og
 *             &amp;&amp; this.n != null &amp;&amp; this.ab.nextInt(2) == 0) {
 *          // 杆起 + 甩乘客 + 播放受击音；若骑手是玩家且 nextInt(3)==0 则把玩家掀下去
 *          ...
 *       }
 *       if (r.entityWasNegativelyAffected() &amp;&amp; damage.wasCausedByPlayer() &amp;&amp; !this.bW()) this.t(-10);  // 驯服度 −10
 *       if (r.entityWasNegativelyAffected() &amp;&amp; this.cg()) this.o(false);
 *    }
 *    return r;
 * }
 * </pre>
 *
 * <p>现代 {@code AbstractHorse.hurtServer} 没有任何上述分支 ⇒ 本 mixin 补：
 * ① 骑手对坐骑的伤害直接免伤（HEAD cancel）；
 * ② 单次掉血 ≥4 且伤害来源是生物、马上有人骑 ⇒ {@code nextInt(2)==0} 掀人；
 * ③ 玩家造成的伤害、马未驯服 ⇒ 驯服度 −10。
 *
 * <p><b>已登记偏差</b>：canonical 的 {@code bF = 1}/{@code b(64,true)}（杆起状态位）与现代
 * {@code setRearing} 语义未逐一核对，本实现只调用 {@code ejectPassengers()} 并播放受击音，
 * 视觉位差另记；{@code cg()} 分支（负效果时解除）未实现。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(AbstractHorse.class)
public abstract class R196HorseRiderHurtMixin {
	/** rs.attackEntityFrom has its own conditional reaction; suppress modern unconditional I3/rearing. */
	@org.spongepowered.asm.mixin.injection.Redirect(method = "hurtServer", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/util/RandomSource;nextInt(I)I"))
	private int mite$skipHostReaction(net.minecraft.util.RandomSource random, int bound) { return 1; }

	@Unique
	private float mite$healthBeforeHurt;

	@org.spongepowered.asm.mixin.Shadow
	private void openMouth() {
	}

	@Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
	private void mite$r196RiderCannotHurtMount(ServerLevel level, DamageSource source, float amount,
			CallbackInfoReturnable<Boolean> cir) {
		AbstractHorse self = (AbstractHorse) (Object) this;
		Entity rider = self.getFirstPassenger();

		// rs.java:289-291：骑手 = 伤害责任者 ⇒ 完全免伤（返回 null ⇒ 现代等价 false）
		if (rider != null && source.getEntity() == rider) {
			cir.setReturnValue(false);
			return;
		}

		this.mite$healthBeforeHurt = self.getHealth();
	}

	@Inject(method = "hurtServer", at = @At("RETURN"))
	private void mite$r196HorseHurtReaction(ServerLevel level, DamageSource source, float amount,
			CallbackInfoReturnable<Boolean> cir) {
		AbstractHorse self = (AbstractHorse) (Object) this;

		if (!Boolean.TRUE.equals(cir.getReturnValue())) {
			return;
		}

		// rs.java:294：只有「没被打死」才进入反应分支
		if (self.isDeadOrDying()) {
			return;
		}

		float lost = this.mite$healthBeforeHurt - self.getHealth();
		Entity rider = self.getFirstPassenger();

		// rs.java:295-310：重击（≥4）把骑手掀下去
		if (lost >= 4.0F && source.getEntity() instanceof net.minecraft.world.entity.Mob && rider != null
				&& self.getRandom().nextInt(2) == 0) {
			// A-363：rs.java:296-300 只张口（bF=1、o(false)、b(64,true)），不卸乘客
			if (!self.level().isClientSide()) {
				self.setEating(false);
				this.openMouth();
			}

			// J11-13: rs.cp() angry sound by type (horse→angry, donkey/mule→donkey angry, undead→none)
			net.minecraft.world.entity.EntityType<?> kind = self.getType();
			if (kind == EntityTypes.HORSE) self.playSound(SoundEvents.HORSE_ANGRY, 1.0F, 1.0F);
			else if (kind == EntityTypes.DONKEY || kind == EntityTypes.MULE) self.playSound(SoundEvents.DONKEY_ANGRY, 1.0F, 1.0F);

			// rs.java:307-309：骑手是玩家且 nextInt(3)==0 ⇒ 直接下马
			if (rider instanceof LivingEntity living && self.getRandom().nextInt(3) == 0) {
				living.stopRiding();
			}
		}

		// rs.java:312-314：玩家打未驯服的马 ⇒ 驯服度 −10
		if (source.getEntity() instanceof Player && !self.isTamed()) {
			self.modifyTemper(-10);
		}

		// J11-13: rs:316-318 negatively affected && eating haystack (flag 32) → stop eating
		if (self.isEating()) {
			self.setEating(false);
		}
	}
}
