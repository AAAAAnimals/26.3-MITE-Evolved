package com.mite.mixin;

import net.minecraft.world.entity.AgeableMob;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * O-293（FS-BREED-01a）：幼崽出生成长年龄 = canonical {@code nk.getGrowingAgeOfNewborn():47-49} = {@code -64000}。
 *
 * <p>现代 {@code AgeableMob:BABY_START_AGE = -24000}（{@code AgeableMob:31,257-259}）。
 * 端口把 {@code getBabyStartAge()} 统一改成 -64000 ⇒ {@code setBaby(true):266-270} 与
 * {@code setAgeLockedData():82-85} 两条出生路径同时对齐。
 *
 * <p>（刷怪蛋路径 {@code R196SpawnEggUseMixin:50} 原本已显式 -64000，此处不冲突。）
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(AgeableMob.class)
public abstract class R196NewbornAgeMixin {
	@Inject(method = "getBabyStartAge", at = @At("RETURN"), cancellable = true)
	private void mite$r196BabyStartAge(CallbackInfoReturnable<Integer> cir) {
		cir.setReturnValue(-64000);
	}
}
