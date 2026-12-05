package com.mite.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

/**
 * R196 挥臂包络（{@code of.aW():1411-1424}）：{@code aE = av / h()}，{@code h()}=6 ⇒ {@code 0,1/6,2/6,3/6,4/6,5/6}，
 * 随后 {@code av >= h → av=0}（结束，{@code aE=0}）——**永不为 1.0**；且 R196 **亦插值**（{@code of:154 aD = aE}，
 * 渲染按 partialTick 在 {@code aD→aE} 间插值，与端口 {@code oldAnimation→animation} 同构）。
 *
 * <p>现代 {@code LivingEntity$SwingState.tick():4136} {@code animation = min(ticks/duration, 1.0F)} 多出 **1.0** 一档
 * （工单 ②「包络差 1 档」）。此处在 **端点**（{@code Math.min} 结果）把 {@code >= 1.0F} 归 0，使端点序列
 * {@code 0,1/6..5/6,0}（与 R196 {@code av/h} 一致），并由既有 {@code oldAnimation→animation} 插值（同 R196 {@code aD→aE}）。
 *
 * <p><b>不保留</b>此前对 {@code getSwingAnimation}（**lerp 输出**）的 {@code >=1→0} 补丁——那会在插值中段出错。
 * 时长 {@code h()} 由现代 {@code getModifiedSwingDuration}（haste/fatigue）同构承担。
 */
@Mixin(targets = "net.minecraft.world.entity.LivingEntity$SwingState")
public class R196SwingAnimationMixin {
	@ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
			target = "Ljava/lang/Math;min(FF)F"))
	private float mite$r196SwingEndpoint(float original) {
		return original >= 1.0F ? 0.0F : original;
	}
}
