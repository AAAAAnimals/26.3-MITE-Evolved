package com.mite.mixin;

import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import com.mite.content.MiteFluidQuery;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * R196 = 1.6.4 战斗：**无 1.9 攻击蓄力/冷却**（连点即全额伤害）、**无横扫**，暴击条件为
 * {@code of.willDeliverCriticalStrike:1136-1138}。
 *
 * <ul>
 *   <li>{@code Player.baseDamageScaleFactor}（现代 {@code 0.2 + s²×0.8}，1.9 蓄力伤害缩放）→ 恒 {@code 1.0F}；</li>
 *   <li>{@code Player.getAttackStrengthScale} → 恒 {@code 1.0F}（{@code fullStrengthAttack=true}、附魔加成全额）；</li>
 *   <li>{@code Player.isSweepAttack} → {@code false}（1.6.4 无横扫）；</li>
 *   <li>{@code Player.canCriticalAttack} → R196 {@code T>0 && !F && !e() && !H() && !a(ni.q) && o==null}
 *       （{@code T}=fallDistance、{@code F}=onGround、{@code e()}=onLadder、{@code H()}=**材质水**盒扫、{@code ni.q}=blindness、{@code o}=vehicle）
 *       —— **R196 允许疾跑暴击**（现代多出 {@code !isSprinting()}）且无现代 {@code isMobilityRestricted}；</li>
 *   <li>{@code Player.cannotAttackWithItem}（现代 {@code MINIMUM_ATTACK_CHARGE} 门）→ {@code false}（1.6.4 无）。</li>
 * </ul>
 *
 * <p>NF-019：{@code H()} 是 {@code nn:1368-1370} 的<b>方块材质</b>水（{@code nn.I():1388-1407} 的盒扫），现代 {@code isInWater()} 走流体态且把 waterlogged 当水 ⇒ 改用 {@link MiteFluidQuery#scanWater} 的 {@code entity=null} 只读形态（{@code push=false}，不得顺手施加 {@code ax()} 推流）。
 *
 * <p><b>登记</b>：伤害缩放关闭后，现代 {@code attackVisualEffects}/暴击粒子与 1.6.4 视觉不同（未接）。
 */
@Mixin(Player.class)
public class R196AttackCooldownMixin {
	@ModifyReturnValue(method = "baseDamageScaleFactor", at = @At("RETURN"))
	private float mite$r196NoChargeScaling(float original) {
		return 1.0F;
	}

	@ModifyReturnValue(method = "getAttackStrengthScale", at = @At("RETURN"))
	private float mite$r196FullStrength(float original, float partialTick) {
		return 1.0F;
	}

	@ModifyReturnValue(method = "isSweepAttack", at = @At("RETURN"))
	private boolean mite$r196NoSweep(boolean original, boolean fullStrengthAttack, boolean criticalAttack, boolean knockbackAttack) {
		return false;
	}

	@ModifyReturnValue(method = "canCriticalAttack", at = @At("RETURN"))
	private boolean mite$r196Critical(boolean original, Entity entity) {
		Player self = (Player) (Object) this;
		return self.fallDistance > 0.0F
				&& !self.onGround()
				&& !self.onClimbable()
				&& !MiteFluidQuery.scanWater(MiteFluidQuery.skewWaterBox(self.getBoundingBox()), null, self.level(), false)
				&& !self.hasEffect(MobEffects.BLINDNESS)
				&& self.getVehicle() == null
				&& entity instanceof LivingEntity;
	}

	@ModifyReturnValue(method = "cannotAttackWithItem", at = @At("RETURN"))
	private boolean mite$r196NoMinimumCharge(boolean original, ItemStack itemStack, int tolerance) {
		return false;
	}
}
