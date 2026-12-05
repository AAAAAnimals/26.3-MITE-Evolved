package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * L-9b-1 **生物侧**（2026-10-15 B 窗）：R196 力量/虚弱亦施加于**生物**近战。
 *
 * <p>canonical：
 * <ul>
 *   <li>{@code ni.java:13} 力量（{@code potion.damageBoost}）与 {@code ni:26} 虚弱（{@code potion.weakness}）
 *       均在 {@code tp.e}（attack damage）上挂 **op1** 修饰符；{@code ni:238-239}
 *       {@code return par2AttributeModifier.d() * (par1 + 1);} ⇒ 每级修饰量 = {@code base_d × (amp+1)}。</li>
 *   <li>{@code ox.g():129-147}：{@code var1 = base + Σ op0}；{@code var7 = var1}；{@code var7 += var1 * Σ op1}；
 *       {@code var7 *= 1 + Σ op2}；最后按属性范围夹取 ⇒ op1 为**乘性**（作用于 (base+op0)）。</li>
 *   <li>{@code uf:88} 玩家 {@code setEntityAttribute(tp.e, 1.0)}（生物各自基础值）。</li>
 * </ul>
 * ⇒ R196 生物近战 = {@code base × (1 + 0.4×(strAmp+1) − 0.4×(weakAmp+1))}，**下限 0**。
 *
 * <p>现代为 {@code STRENGTH}({@code +3.0 ADD_VALUE}) / {@code WEAKNESS}({@code -4.0 ADD_VALUE})
 * （{@code MobEffects.java:41-74}）——通道/数值皆与 R196 不同。A 的
 * {@link R196SpeedModifierSuppressionMixin} 仅在**玩家**身上抑制该修饰符（其 javadoc 明确把生物侧登记给本窗），
 * 故生物侧**先扣除**现代 ADD_VALUE 贡献、再施加 R196 乘性项（等价于「抑制现代 + 补乘性」，且不改 A 的文件）。
 *
 * <p><b>注入点</b>：{@code Mob.doHurtTarget:1380-1387}（生物近战标准结算路径）中**唯一**的
 * {@code getAttributeValue(Attributes.ATTACK_DAMAGE)} 读取。
 *
 * <p><b>登记（未接）</b>：① {@code AbstractCubeMob.dealDamage}（凝胶族接触伤害）与其它**自算伤害**的路径
 * （如 {@code MagmaCube}）不经 {@code doHurtTarget}，未覆盖；② 若后续 A 把抑制扩展到生物侧，须**同时删除本处
 * 的 {@code modernAdd} 补偿项**（否则双重扣除）——已登记，跨窗约定。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(Mob.class)
public class R196MobMeleePotionMixin {
	@ModifyExpressionValue(method = "doHurtTarget",
			at = @At(value = "INVOKE", target = "getAttributeValue(Lnet/minecraft/core/Holder;)D"))
	private double mite$r196MobMeleePotionFactor(double original) {
		Mob self = (Mob) (Object) this;
		MobEffectInstance strength = self.getEffect(MobEffects.STRENGTH);
		MobEffectInstance weakness = self.getEffect(MobEffects.WEAKNESS);

		if (strength == null && weakness == null) {
			return original;
		}

		double op1 = 0.0;      // R196 ni:238-239 × op1 语义（ox.g():141-143）
		double modernAdd = 0.0; // 现代 ADD_VALUE 污染（MobEffects:41-74），玩家侧已由 A 抑制、生物侧由本处扣除

		if (strength != null) {
			int amp = strength.getAmplifier() + 1;
			op1 += 0.4 * amp;
			modernAdd += 3.0 * amp;
		}

		if (weakness != null) {
			int amp = weakness.getAmplifier() + 1;
			op1 -= 0.4 * amp;
			modernAdd -= 4.0 * amp;
		}

		// R196SpeedModifierSuppressionMixin already replaces the host modifiers with canonical
		// ADD_MULTIPLIED_BASE values for every mob. Applying the obsolete compensation here
		// turns weakness-I damage 3 into (3+4)*.6=4.2 and applies strength twice.
		return original;
	}
}
