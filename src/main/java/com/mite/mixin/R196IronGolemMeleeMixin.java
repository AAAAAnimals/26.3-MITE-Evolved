package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.sounds.SoundEvents;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MOB-AUDIT（2026-10-29，元素/傀儡链 P1-2）：铁傀儡近战按 R196 结算。
 *
 * <pre>
 * canonical sd.java:122-137
 *   this.br = 10;                                   // 挥手 10 刻
 *   this.q.setEntityState(this, golem_throw);       // 状态广播（客户端同样 br=10 + throw 音）
 *   EntityDamageResult r = target.attackEntityFrom(new Damage(nb.a(this), 7 + this.ab.nextInt(15)));
 *   if (r.entityWasKnockedBack()) target.y += 0.4F; // 命中后把目标「抛起」
 *   this.a("mob.irongolem.throw", 1.0F, 1.0F);
 * </pre>
 *
 * <p>现代 {@code IronGolem.doHurtTarget:188-205} 的差异：
 * <ul>
 *   <li>伤害 {@code attackDamage/2 + nextInt((int)attackDamage)} = {@code 7.5 + nextInt(15)}（下限 7.5，非 7）；</li>
 *   <li>抛起按 {@code 1 - 击退抗性} 缩放并写进速度（canonical 直接 {@code y += 0.4F}，不看抗性）；</li>
 *   <li>音效 {@code entity.iron_golem.attack}（canonical 用 {@code mob.irongolem.throw}，端口无该音效资源，登记为名差）。</li>
 * </ul>
 *
 * <p><b>注入范围</b>：作用于全部 {@code IronGolem} 子类（土元素/火元素/黏土傀儡的 {@code super.doHurtTarget} 也走这里，
 * 与 canonical 一致——它们未覆写 {@code attackEntityAsMob}，继承本条 7+rand(15)）。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(IronGolem.class)
public abstract class R196IronGolemMeleeMixin {

	@Shadow
	private int attackAnimationTick;

	@Inject(method = "doHurtTarget", at = @At("HEAD"), cancellable = true)
	private void mite$r196GolemAttack(ServerLevel level, Entity target, CallbackInfoReturnable<Boolean> cir) {
		IronGolem self = (IronGolem) (Object) this;

		// sd.java:124-125：挥手 10 刻 + golem_throw 状态广播
		this.attackAnimationTick = 10;
		level.broadcastEntityEvent(self, (byte) 4);

		// sd.java:126：伤害 = 7 + nextInt(15)
		float damage = 7.0F + self.getRandom().nextInt(15);
		DamageSource source = self.damageSources().mobAttack(self);
		boolean hurt = target.hurtServer(level, source, damage);

		if (hurt) {
			// sd.java:131-133：被击退则 y += 0.4F（canonical 不按击退抗性缩放）
			target.setDeltaMovement(target.getDeltaMovement().add(0.0, 0.4F, 0.0)); // J11-14: nn.y = motionY

			// Mob.doHurtTarget:1394 的后置附魔效果（火焰附加/击退等），canonical 走 attackEntityFrom 内部等价路径
			EnchantmentHelper.doPostAttackEffects(level, target, source);
		}

		// sd.java:135：音效（canonical mob.irongolem.throw；端口资源缺失，用原版 iron_golem.attack，登记名差）
		self.playSound(SoundEvents.IRON_GOLEM_ATTACK, 1.0F, 1.0F);

		cir.setReturnValue(hurt);
	}
}
