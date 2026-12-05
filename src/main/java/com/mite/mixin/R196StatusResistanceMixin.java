package com.mite.mixin;

import com.mite.content.MiteSilverArmorCoverage;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * R196 状态抗性（毒）——银甲覆盖。
 *
 * <ul>
 *   <li>{@code of.getResistanceToPoison:1210-1212} = {@code getSilverArmorCoverage() × 0.5F}；</li>
 *   <li>{@code of.c(nj):564-572}（{@code addPotionEffect}）：服务端且 {@code potion == ni.u}（= {@code potion.poison}）时
 *       {@code par1PotionEffect = new nj(...).scaleDuration(1.0F - getResistanceToPoison())}；</li>
 *   <li>{@code nj.scaleDuration:164-171} = {@code this.b = (int)(this.b × factor)}（截断）。</li>
 * </ul>
 *
 * <p>现代唯一施加效果的汇合点：{@code LivingEntity.addEffect(MobEffectInstance, Entity)}
 * （1-参重载 {@code addEffect(MobEffectInstance)} 委托到此）。在 HEAD 处对毒效果重新缩放时长。
 *
 * <p><b>登记（差异/未做）</b>：
 * <ul>
 *   <li>R196 为截断 {@code (int)(d × f)}，现代 {@code withScaledDuration} 为 {@code max(floor(d × f), 1)}；
 *       仅当 {@code d × f ∈ [0,1)} 时差 1 tick（登记）。</li>
 *   <li>镇抗性（paralysis，{@code of.getResistanceToParalysis:1214-1216} =
 *       {@code getFreeActionModifier(this) × (0.8F / free_action 等级数)}，消费点 {@code of:2024}
 *       {@code overall_speed_modifier ×= 1 - 抗性}）依赖 R196 速度修正系统
 *       {@code getSpeedBoostVsSlowDown:2013-2028}（**端口已接线**：R196SpeedModifierMixin + R196SpeedModifierSuppressionMixin 消费 uf:686）。
 *       两个原残差**已于 2026-10-14 C 窗批次八接线**：攀爬速度 {@code R196ClimbSpeedMixin}（of:972-975）、
 *       浮力门 {@code R196BuoyancyMixin}（pp:14-25）；详见 `07-SPEED-EVAL-20261014.md` 与 `tasks/MAINLINE-AUDIT-20261014.md` §12。</li>
 *   <li>吸取/暗影抗性（{@code of:1218-1224}）已由 {@link MiteSilverArmorCoverage} 承载（Wight/Shadow/Nightwing 消费点）。</li>
 * </ul>
 */
@Mixin(LivingEntity.class)
public class R196StatusResistanceMixin {
	@ModifyVariable(
			method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
			at = @At("HEAD"),
			argsOnly = true)
	private MobEffectInstance mite$r196PoisonResistance(MobEffectInstance effect) {
		LivingEntity self = (LivingEntity) (Object) this;

		if (self.level().isClientSide() || !effect.is(MobEffects.POISON)) {
			return effect;
		}

		// of.getResistanceToPoison:1210-1212 = 银甲覆盖 × 0.5F
		float resistance = MiteSilverArmorCoverage.coverage(self) * 0.5F;

		if (resistance <= 0.0F) {
			return effect;
		}

		// of.c(nj):570 scaleDuration(1.0F - getResistanceToPoison())
		return new MobEffectInstance(effect.getEffect(), (int) (effect.getDuration() * (1.0F - resistance)),
				effect.getAmplifier(), effect.isAmbient(), effect.isVisible(), effect.showIcon());
	}
}
