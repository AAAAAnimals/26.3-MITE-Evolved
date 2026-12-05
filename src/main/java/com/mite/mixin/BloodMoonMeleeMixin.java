package com.mite.mixin;

import com.mite.content.MiteFrenzy;
import com.mite.content.MiteMobAttack;
import com.mite.content.MiteMoon;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MITE R127.8：血月「疯狂」的不死怪物近战伤害 +50%（基础攻击属性 ×0.5）。
 *
 * <p>出处：{@code tm.java:48-51}（主动攻击 {@code attackEntityAsMob}）与
 * {@code tm.java:116-119}（被反击方 {@code attackEntityAsMob}）：
 * {@code Damage damage = new Damage(攻击属性值)}，若 {@code isFrenzied()} 则
 * {@code damage.addAmount((float)getEntityAttributeBaseValue(攻击属性) * 0.5F)}；
 * 其后才 {@code addAmount(aar.getDamageModifiers(...))}（附魔修正）。
 * {@code tm.isFrenzied()} = {@code world.isBloodMoon(true)}（{@code tm.java:259-260}）。
 *
 * <p>这里与 {@link BloodMoonSpeedMixin} 复用同一狂暴谓词（主世界 + 血月 + 夜晚，
 * {@code MiteMoon.isFrenzied}），在原本的攻击伤害计算内以加法叠加基础攻击属性的一半，
 * 不额外交互、不改变击退/附魔路径。
 */
@Mixin(Mob.class)
public class BloodMoonMeleeMixin {
	@Redirect(
			method = "doHurtTarget(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;)Z",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;modifyDamage(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;F)F"
			)
	)
	private float mite$frenziedMeleeBonus(ServerLevel level, ItemStack weapon, Entity victim,
			DamageSource source, float damage) {
		Mob self = (Mob) (Object) this;
		// tm.attackEntityAsMob:49-56 adds the frenzy bonus before enchantment modifiers.
		if (MiteFrenzy.isFrenzied(self)) {
			damage += (float) self.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) * 0.5F;
		}
		return EnchantmentHelper.modifyDamage(level, weapon, victim, source, damage);
	}

	/** tm:60-89: capture the pre-hit fire level, then fire -> burning -> thorns. */
	@Unique private int mite$r196FireAspect;

	@Inject(method = "doHurtTarget(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;)Z",
			at = @At("HEAD"))
	private void mite$r196CaptureFire(ServerLevel level, Entity target, CallbackInfoReturnable<Boolean> cir) {
		this.mite$r196FireAspect = com.mite.content.MiteEnchantments.itemLevel(
				((Mob) (Object) this).getMainHandItem(), "minecraft:fire_aspect");
	}

	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "doHurtTarget",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
	private boolean mite$r196Damage(Entity target, ServerLevel level, DamageSource source, float damage,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Boolean> original) {
		if (this.mite$r196FireAspect > 0) source = com.mite.content.MiteDamageImmunity.withFireAspect(source);
		return original.call(target, level, source, damage);
	}

	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "doHurtTarget",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;doPostAttackEffects(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;)V"))
	private void mite$r196BeforeThorns(ServerLevel level, Entity target, DamageSource source,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		MiteMobAttack.beforeThorns(level, (Mob) (Object) this, target, this.mite$r196FireAspect);
		original.call(level, target, source);
	}
}
