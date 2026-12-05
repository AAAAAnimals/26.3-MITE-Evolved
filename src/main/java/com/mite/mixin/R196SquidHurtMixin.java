package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.squid.Squid;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 鱿鱼没有专用受伤覆写（SF-0069，canonical `sc.java:1-289` 无 hurt 覆写；受伤走 `of.java:799-859` 普通损伤结果）
 * ⇒ 不会播放喷墨音、不会生成 30 个墨粒子（每粒 3 次 `nextFloat`）。
 *
 * <p>现代 `Squid.java:179-207` 在成功受伤且 {@code lastHurtByMob != null} 时播放 {@code SQUID_SQUIRT} 并喷 30 墨。
 * 本注入直接走 {@code LivingEntity.hurtServer} 基类实现，等价于「无鱿鱼专用覆写」。
 */
@Mixin(Squid.class)
public abstract class R196SquidHurtMixin extends LivingEntity {
	private R196SquidHurtMixin() {
		super(null, null);
	}

	@Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
	private void mite$noInkReducedHurt(ServerLevel level, DamageSource source, float damage,
			CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(super.hurtServer(level, source, damage));
	}
}