package com.mite.mixin;

import com.mite.content.MiteMoon;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * R196 月相亮度（{@code abw.getMoonBrightness:2282-2296}）：血月 0.6 / 收获之月 1.0 / 蓝月 1.1，
 * 否则 {@code x() * 0.5 + 0.75}。
 *
 * <p>作用于 {@code ServerLevel.getMoonBrightness(BlockPos)}（用于 {@code DifficultyInstance} → 刷怪/难度）；
 * 客户端天空亮度（{@code SkyRenderer}）的等价覆写登记为待办（R196 同源，但落在客户端渲染链）。
 */
@Mixin(ServerLevel.class)
public abstract class R196MoonBrightnessMixin {
	@ModifyReturnValue(method = "getMoonBrightness", at = @At("RETURN"))
	private float mite$r196MoonBrightness(float original, BlockPos pos) {
		ServerLevel self = (ServerLevel) (Object) this;
		return MiteMoon.moonBrightness(self.getOverworldClockTime(), original);
	}
}
