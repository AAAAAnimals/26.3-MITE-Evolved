package com.mite.mixin;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 水下呼吸的 RNG 调用类型（canonical {@code of.java:319-325}）：
 *
 * <pre>
 * int resp = aaw.b(this);                     // 呼吸附魔等级
 * return resp &gt; 0 &amp;&amp; this.ab.nextInt(resp + 1) &gt; 0 ? air : air - 1;
 * </pre>
 *
 * 26.3 用 {@code random.nextDouble() >= 1.0/(oxygenBonus+1.0)}（{@code LivingEntity:591-601}）：
 * 保气概率同为 {@code level/(level+1)}，但 {@code nextDouble()} 消耗 2 次 {@code next(26)}，
 * 而 {@code nextInt(n)} 只消耗 1 次 {@code next(31)} ⇒ 实体的随机流会与 R196 错位。
 * 本 mixin 把该 {@code nextDouble()} 调用换成 {@code nextInt(level+1) > 0} 的等价判定，
 * 用返回值 1.0 / 0.0 驱动原比较式，随机消耗与 R196 一致。
 */
@Mixin(LivingEntity.class)
public class LivingEntityRespirationMixin {
	@Redirect(
		method = "decreaseAirSupply",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextDouble()D")
	)
	private double mite$respirationRoll(net.minecraft.util.RandomSource random, int currentSupply) {
		LivingEntity self = (LivingEntity) (Object) this;
		AttributeInstance respiration = self.getAttribute(Attributes.OXYGEN_BONUS);
		double oxygenBonus = respiration != null ? respiration.getValue() : 0.0;
		int level = Mth.floor(oxygenBonus);          // aaw.b(this) = 附魔等级（整数）
		if (level <= 0) {
			return 0.0;                              // resp == 0 ⇒ 不保气（与 canonical resp > 0 门一致）
		}
		// of.java:321  this.ab.nextInt(resp + 1) > 0 ? air : air - 1
		return random.nextInt(level + 1) > 0 ? 1.0 : 0.0;
	}
}
