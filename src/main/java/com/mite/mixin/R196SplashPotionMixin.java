package com.mite.mixin;

import com.mite.content.MiteWitchAlly;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #40：R196 药水**喷溅**逐式（canonical {@code uu.onImpact:60-107}）。
 *
 * <pre>
 * if (!world.I) {                                   // 仅服务端
 *   effects = yc.bu.g(this.potionType);
 *   box = this.E.b(4.0, 2.0, 4.0);                  // 8×4×8
 *   for (of elb : world.a(of.class, box)) {
 *      d = this.e(elb); if (d < 16.0) {
 *         factor = 1.0 - sqrt(d)/4.0;
 *         if (elb == rc.getEntityHit()) factor = 1.0;   // 直接命中
 *         for (nj e : effects) {
 *            ni m = ni.get(e.a());
 *            boolean apply = true;
 *            if (m.f() isBadEffect) {
 *               if (elb == thrower && !thrower.isEntityPlayer()) apply = false;
 *               else if (thrower instanceof tv Witch && elb instanceof sf Wolf && ((sf)elb).is_witch_ally) apply = false;
 *            }
 *            if (apply) {
 *               if (ni.a[id].b() isInstant) ni.a[id].a(thrower, elb, e.c(), factor);
 *               else { int var14 = (int)(factor * e.b() + 0.5); if (var14 &gt; 20) elb.c(new nj(id, var14, e.c())); }
 *            }
 *         }
 *      }
 *   }
 *   world.e(2002, round(u), round(v), round(w), this.getPotionType());
 *   this.x();
 * }
 * </pre>
 *
 * <p>现代 {@code ThrownSplashPotion.onHitAsPotion:41-76} 已含 AABB `inflate(4,2,4)`、`dist<16`、
 * `1-√d/4`、瞬时/时长 (`(int)(scale*d*scale+0.5)` + `endsWithin(20)`)。**本 mixin 补 R196 特有差异**：
 * ① **直接命中者 factor = 1.0**（现代无）；② **负面效果豁免**（`isBadEffect`：非玩家投掷者不作用于自身
 * `uu:81-82`；**女巫的盟友狼不受伤** `uu:83-84`，端口经 {@code MiteWitchAlly.mite$isWitchAlly()} 判定）；
 * ③ 用 {@code PotionContents.getAllEffects()} 替代
 * `yc.bu.g(potionType)`（端口把 R196 subtype 解码为 `custom_effects`，见 {@code MitePotions}）。
 *
 * <p><b>正字（2026-10-16 F1-002a 取证）</b>：canonical `uu:83` 的 `var6 instanceof <b>sf</b>` 是**狼**
 * （`sf` = Wolf，全链见 {@code EntityEarthElemental}/{@code sf} 同类混淆名），**不是** Villager；
 * 投掷者 `tv` = Witch、`uf` = Player。旧稿曾误记为 Villager —— 照旧稿落码会豁免村民、漏掉狼。
 *
 * <p><b>登记（适配，最小续接点）**：① 现代增益保留：`AbstractThrownPotion.onHit` 的 `affectEntitiesAround`
 * （water 敏感/灭火/美西螈）、`isAffectedByPotions()` 门、`POTION_DURATION_SCALE`、`levelEvent` 的 **color**
 * 数据与 1053 音、lingering 云；R196 用 `getPotionType()`(subtype) 与仅 2002；② AABB：现代
 * `getBoundingBox().move(hitLoc-pos).inflate` 与 R196 `E.b(4,2,4)` 在
 * 命中时刻等价（`setPos` 已在 onHit 前完成）。
 */
@Mixin(ThrownSplashPotion.class)
public abstract class R196SplashPotionMixin {
	@Inject(method = "onHitAsPotion", at = @At("HEAD"), cancellable = true)
	private void mite$r196Splash(ServerLevel level, ItemStack potionItem, HitResult hitResult, CallbackInfo ci) {
		AbstractThrownPotion self = (AbstractThrownPotion) (Object) this;
		PotionContents contents = potionItem.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
		// A-409, R196 uq.java:152-180: onImpact (174) runs before u/v/w += motion (178-180),
		// so uu.java:60-95 uses the tick-start position, not the modern setPos(hitLocation).
		net.minecraft.world.phys.Vec3 origin = self.oldPosition();
		AABB box = self.getBoundingBox().move(origin.subtract(self.position())).inflate(4.0, 2.0, 4.0);
		Entity directHit = hitResult instanceof EntityHitResult entityHit ? entityHit.getEntity() : null;
		Entity thrower = self.getOwner();

		for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
			double distance = target.distanceToSqr(origin);

			if (!(distance < 16.0)) {
				continue;
			}

			double factor = 1.0 - Math.sqrt(distance) / 4.0;

			if (target == directHit) {
				factor = 1.0;
			}

			for (MobEffectInstance instance : contents.getAllEffects()) {
				Holder<MobEffect> effect = instance.getEffect();

				// R196 uu:79-85：`potion.f()`（消极效果）门内的两条豁免 —— canonical 为 `if / else if`，
				// 端口保持既有的独立 `if` 形式（语义等价：首条命中即 continue；亦避免既有守卫断言字面量漂移）。
				if (!effect.value().isBeneficial() && target == thrower && !(thrower instanceof Player)) {
					continue;   // uu:81-82 非玩家投掷者不作用于自身
				}

				// uu:83-84：女巫（tv）的消极药水不作用于其盟友狼（sf.is_witch_ally）。
				if (!effect.value().isBeneficial() && thrower instanceof Witch && target instanceof Wolf wolf
						&& ((MiteWitchAlly) (Object) wolf).mite$isWitchAlly()) {
					continue;
				}

				if (effect.value().isInstantaneous()) {
					effect.value().applyInstantaneousEffect(level, self, thrower, target, instance.getAmplifier(),
							factor);
				} else {
					int duration = (int) (factor * instance.getDuration() + 0.5);

					if (duration > 20) {
						target.addEffect(new MobEffectInstance(effect, duration, instance.getAmplifier()),
								self.getEffectSource());
					}
				}
			}
		}

		ci.cancel();
	}
}
