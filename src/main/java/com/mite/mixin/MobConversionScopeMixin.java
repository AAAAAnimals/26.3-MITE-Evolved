package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.ConversionScope;

import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.ConversionType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 转换作用域（S1-038）：{@code Mob.convertTo(4 参)} 的**方法级** frame 清理 + {@code type.convert} 目标绑定。
 *
 * <p>依据 {@code reviews/S1-037-R1-review.md}（方法级 finally 关闭异常清理根因）与
 * {@code features/S1-037-conversion-scope-probe.md}（隔离逻辑 62/62）。**不**改其它状态复制。
 *
 * <p><b>①方法级包装</b>：{@code enterConversion(this,type,params,after)} → {@code try} 原调用 → {@code finally}
 * {@code exitConversion(frame)}。所有调用（含未标记/独立/异常）均自清理；原三参委托四参**不重复建 frame**
 * （仅四参入口建）。不吞异常。
 *
 * <p><b>②目标绑定</b>：{@code ConversionType.convert(from,to,params)} 调用点短作用域
 * {@code bindTarget(frame,to)} → {@code try} 原调用一次 → {@code finally} {@code restoreTarget(frame,prev)}。
 * <b>核对 {@code frame.source()==from}</b>；缺 frame 或不符时**按原调用执行**，不抛新增异常。
 *
 * <p><b>边界</b>：请求 token 只保证当前已核委托链（三参→四参原样传递 {@code type/params/after}）；
 * **不**承诺外部以完全相同四引用抢先调用也精准（{@code spawnReason} 不在匹配内）。
 */
@Mixin(Mob.class)
public abstract class MobConversionScopeMixin {
	private static final String CONVERT_TO_4ARG =
			"convertTo(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/entity/ConversionParams;Lnet/minecraft/world/entity/EntitySpawnReason;Lnet/minecraft/world/entity/ConversionParams$AfterConversion;)Lnet/minecraft/world/entity/Mob;";

	/** ① 方法级：每次四参调用建 frame，任何路径 finally 按身份退出。 */
	@WrapMethod(method = CONVERT_TO_4ARG)
	private <T extends Mob> T mite$conversionScope(EntityType<T> type, ConversionParams params, EntitySpawnReason reason,
			ConversionParams.AfterConversion<T> after, Operation<T> original) throws Throwable {
		ConversionScope.Frame frame = ConversionScope.enterConversion(this, type, params, after);
		try {
			return original.call(type, params, reason, after);
		} finally {
			ConversionScope.exitConversion(frame);
		}
	}

	/** ② 短作用域：绑定本次转换目标（仅当顶层 frame 的源与 from 相符）。 */
	@WrapOperation(
			method = CONVERT_TO_4ARG,
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/ConversionType;convert(Lnet/minecraft/world/entity/Mob;Lnet/minecraft/world/entity/Mob;Lnet/minecraft/world/entity/ConversionParams;)V"
			)
	)
	private void mite$bindConversionTarget(ConversionType type, Mob from, Mob to, ConversionParams params,
			Operation<Void> original) {
		ConversionScope.Frame frame = ConversionScope.current();

		if (frame == null || frame.source() != from) {
			original.call(type, from, to, params); // 缺 frame / 不符：按原调用执行
			return;
		}

		Object prev = ConversionScope.bindTarget(frame, to);

		try {
			original.call(type, from, to, params);
		} finally {
			ConversionScope.restoreTarget(frame, prev);
		}
	}
}
