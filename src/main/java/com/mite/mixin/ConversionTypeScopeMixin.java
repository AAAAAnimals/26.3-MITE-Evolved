package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mite.content.ConversionScope;

import java.util.Collection;
import java.util.List;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ConversionType;
import net.minecraft.world.entity.Mob;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 共享 {@code ConversionType.convertCommon} 的**局部**抑制（S1-038）。
 *
 * <p>依据：canonical 感染 {@code tw:251-266} / 治愈 {@code tw.bW:338-351} **不继承**源活动效果与吸收
 * （治愈仅显式反胃 200/0）；现代 {@code convertCommon:94-99} 在回调**之前**复制
 * {@code :95 to.setAbsorptionAmount(from.getAbsorptionAmount())} 与
 * {@code :97-99 to.addEffect(new MobEffectInstance(effect))}。
 *
 * <p><b>仅当</b> {@link ConversionScope#suppressFor(Object, Object)} 命中（顶层 frame 已标记且 {@code from}/{@code to}
 * 精确引用匹配）时：
 * <ul>
 *   <li>① <b>跳过</b> {@code to.setAbsorptionAmount(F)V}（**不**把 getter 改成 0）；</li>
 *   <li>② 源 {@code from.getActiveEffects()} 返回**空集合**（使 {@code :97-99} 循环零次）；**不清**目标自身效果。</li>
 * </ul>
 * 未命中则调用原 setter / 返回原集合。
 *
 * <p>{@code convertCommon} 为 {@code private static}，形参含**两个同类型 {@code Mob}**，故用
 * {@code @Local(argsOnly=true, ordinal=0)} = {@code from}、{@code ordinal=1} = {@code to} 明确区分（避免歧义）。
 *
 * <p><b>不</b>全局关闭转换效果、<b>不</b>在回调粗清、<b>不</b>按实体类型对泛化。
 */
@Mixin(ConversionType.class)
public abstract class ConversionTypeScopeMixin {
	private static final String CONVERT_COMMON =
			"convertCommon(Lnet/minecraft/world/entity/Mob;Lnet/minecraft/world/entity/Mob;Lnet/minecraft/world/entity/ConversionParams;)V";

	/** ① 命中时跳过目标吸收 setter（不改成 0，不清接收者自身值）。 */
	@WrapOperation(
			method = CONVERT_COMMON,
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/Mob;setAbsorptionAmount(F)V"
			)
	)
	private static void mite$skipSourceAbsorption(Mob to, float amount, Operation<Void> original,
			@Local(argsOnly = true, ordinal = 0) Mob from) {
		if (!ConversionScope.suppressFor(from, to)) {
			original.call(to, amount);
		}
	}

	/** ② 命中时源 {@code getActiveEffects()} 返回空集合（不清目标自身效果）。 */
	@ModifyExpressionValue(
			method = CONVERT_COMMON,
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/Mob;getActiveEffects()Ljava/util/Collection;"
			)
	)
	private static Collection<MobEffectInstance> mite$emptySourceEffects(Collection<MobEffectInstance> original,
			@Local(argsOnly = true, ordinal = 0) Mob from, @Local(argsOnly = true, ordinal = 1) Mob to) {
		return ConversionScope.suppressFor(from, to) ? List.of() : original;
	}
}
