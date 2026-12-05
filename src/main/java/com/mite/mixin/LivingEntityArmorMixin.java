package com.mite.mixin;

import com.mite.content.MiteArmorDamage;
import com.mite.content.MiteArmorProtection;
import com.mite.content.MiteEnchantments;
import com.mite.content.MiteNaturalDefense;
import com.mite.content.MiteToolBlocking;
import com.mite.content.MiteToolStats;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 Damage.applyTargetDefenseModifiers:180-229、of:781-787/1146-1183。
 * 先格挡，再快照天然防御 + 取整护甲/附魔 + 药水保护，随后扣甲、穿刺和玩家免伤抽取。
 * absolute 直接返回；unblockable 仅使护甲部分为0，仍可得到药水保护。
 * 现代魔法百分比阶段由同类取消，避免再次处理已结算的抗性与附魔。
 */
@Mixin(LivingEntity.class)
public class LivingEntityArmorMixin {
	/** 26.3 hurtServer also grants full immunity to lava; R196's fire-resistance gate does not cover lava. */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "hurtServer", at = @org.spongepowered.asm.mixin.injection.At(
			value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;hasEffect(Lnet/minecraft/core/Holder;)Z"), require = 1)
	private boolean mite$r196FireResistanceExcludesLava(LivingEntity self,
			net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Boolean> original,
			net.minecraft.server.level.ServerLevel level, DamageSource source, float damage) {
		if (effect == net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE
				&& source.is(net.minecraft.world.damagesource.DamageTypes.LAVA)) return false;
		return original.call(self, effect);
	}
	@Inject(method = "getDamageAfterArmorAbsorb", at = @At("HEAD"), cancellable = true)
	private void mite$fixedArmorReduction(DamageSource source, float damage, CallbackInfoReturnable<Float> cir) {
		LivingEntity self = (LivingEntity) (Object) this;

		// of:777-778: fire-tag damage + fire resistance returns zero before armor wear; lava is not R196 fire damage.
		if (MiteArmorProtection.isFireDamage(source)
				&& self.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE)) {
			cir.setReturnValue(0.0F);
			return;
		}

		// of:781-789 helmet preprocessing belongs to the living entry, before cooldown.
		// Native hurtServer and the explicit typed entry each scale once before reaching defense.

		// R196 Damage.java:185-186：amount <= 0 → 直接 0（在任何护甲/绝对分支之前；不消耗随机）。
		if (damage <= 0.0F) {
			cir.setReturnValue(0.0F);
			return;
		}

		// Damage:189-191 bypasses the entire calculation only for absolute, not nb.e().
		if (MiteArmorProtection.isAbsolute(source)) {
			cir.setReturnValue(damage);
			return;
		}

		// R196 Damage.java:193-208：玩家用工具格挡（uf.bv()）且伤害不绕过普通护甲 → 减半（下限 1）
		// 并对手持工具扣耐久 amount × getToolDecayFromAttackingEntity。位于护甲计算之前。
		if (self instanceof Player player && !MiteArmorProtection.bypassesMundaneArmor(source)
				&& MiteToolBlocking.isBlocking(player)) {
			damage /= 2.0F;
			if (damage < 1.0F) {
				damage = 1.0F;
			}

			ItemStack tool = player.getMainHandItem();
			MiteToolStats.Tool blocked = MiteToolStats.of(tool);
			if (blocked != null) {
				int wear = (int) (damage * MiteToolStats.attackDecayAmount(blocked, tool));
				var invocation = com.mite.content.R196DamageResults.currentFor(self);
				if (invocation == null) tool.hurtAndBreak(wear, player, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
				else com.mite.content.R196DamageResults.damageItem(invocation,
						com.mite.content.R196DamageResults.ItemRole.HELD, tool, wear, player,
						net.minecraft.world.entity.EquipmentSlot.MAINHAND);
			}
		}

		float total = 0.0F;

		// R196 wh.java:303-314：基础护甲（含 protection(全部)）仅对未绕过普通护甲的伤害生效。
		if (!MiteArmorProtection.bypassesMundaneArmor(source)) {
			total += MiteArmorProtection.totalProtection(self);
		}

		// R196 abg.java:94-126：火/摔落/爆炸/弹射专项防护（绕过普通护甲仍生效）。
		if (!MiteArmorProtection.isAbsoluteOrUnblockable(source)) {
			total += MiteArmorProtection.enchantmentProtection(self, source);
		}

		// R196 wh.java:319：容差内取最近整数。
		total = MiteArmorProtection.tryFitToNearestInteger(Math.max(total, 0.0F), 1.0E-4F);

		// R196 of:1149-1152：天然防御在**护甲取整之后**累加（include_natural_protection）。
		total += MiteNaturalDefense.defense(self, source);
		// of:1169-1183: potion points are outside the armor nb.e() gate.
		if (self.hasEffect(net.minecraft.world.effect.MobEffects.RESISTANCE)) {
			total += (self.getEffect(net.minecraft.world.effect.MobEffects.RESISTANCE).getAmplifier() + 1) * 5.0F;
		}
		if (MiteArmorProtection.isFireDamage(source)
				&& self.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE)) {
			total += (self.getEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE).getAmplifier() + 1) * 5.0F;
		}

		// Damage:211-214 snapshots the complete protection BEFORE armor wear.
		if (self instanceof Player player) {
			float armorProtection = MiteArmorProtection.bypassesMundaneArmor(source)
					? 0.0F : MiteArmorProtection.totalProtectionWithoutEnchants(self);
			float amountDealtToArmor = MiteArmorDamage.amountDealtToArmor(armorProtection, damage);
			MiteArmorDamage.tryDamageArmor(player, source, amountDealtToArmor,
					com.mite.content.R196DamageResults.currentFor(self));
		}

		float effective = Math.max(total - mite$piercing(source), 0.0F);

		if (self instanceof Player && effective >= damage) {
			int delta = (int) (effective - damage);

			for (int i = -1; i < delta; i++) {
				if (self.getRandom().nextFloat() < 0.2F) {
					cir.setReturnValue(0.0F);
					return;
				}
			}
		}

		cir.setReturnValue(Math.max(damage - effective, 1.0F));
	}

	/** Damage:211 already includes the complete R196 potion and enchantment protection. */
	@Inject(method = "getDamageAfterMagicAbsorb", at = @At("HEAD"), cancellable = true)
	private void mite$noSecondMagicReduction(DamageSource source, float damage, CallbackInfoReturnable<Float> cir) {
		cir.setReturnValue(damage);
	}

	/** of:781-789: native entry wears the helmet using the unscaled amount, before cooldown. */
	@WrapOperation(method = "hurtServer", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;hurtHelmet(Lnet/minecraft/world/damagesource/DamageSource;F)V"), require = 1)
	private void mite$r196HelmetBeforeCooldown(LivingEntity self, DamageSource source, float amount,
			Operation<Void> original) {
		if (!source.is(net.minecraft.world.damagesource.DamageTypes.FALLING_ANVIL)
				&& !source.is(net.minecraft.world.damagesource.DamageTypes.FALLING_BLOCK)) {
			original.call(self, source, amount);
			return;
		}
		ItemStack helmet = self.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
		if (!helmet.isEmpty()) {
			int wear = (int) (amount * 4.0F + self.getRandom().nextFloat() * amount * 2.0F);
			var invocation = com.mite.content.R196DamageResults.currentFor(self);
			MiteArmorDamage.damageWornStack(invocation, helmet, wear, self,
					net.minecraft.world.entity.EquipmentSlot.HEAD, source);
		}
		// The immediately following host damage *= 0.75F is the sole native scaling operation.
		// R196WeakStrikeTargetMixin's typed entry owns its separate preprocessing and skips this host call.
	}

	/** Damage:216 and nb:219-238: query the immediate damage item after armor wear. */
	private static float mite$piercing(DamageSource source) {
		var direct = source.getDirectEntity();
		if (direct instanceof LivingEntity attacker) {
			int level = MiteEnchantments.itemLevel(attacker.getMainHandItem(), "mite:piercing");
			// aaw:41-47 checks presence, then divides by aau:65-67 before Damage:216 multiplies.
			return level > 0 ? ((float) level / 5) * 5.0F : 0.0F;
		}
		if (direct instanceof Arrow || direct instanceof ThrowableItemProjectile) {
			// nb:222-229 and uq:273-275 create fresh, unenchanted ammo/model stacks.
			return 0.0F;
		}
		// Keep the existing adapter for unmapped modern sources (e.g. trident).
		ItemStack weapon = source.getWeaponItem();
		return weapon == null ? 0.0F : Math.min(MiteEnchantments.itemLevel(weapon, "mite:piercing"), 5);
	}
}
