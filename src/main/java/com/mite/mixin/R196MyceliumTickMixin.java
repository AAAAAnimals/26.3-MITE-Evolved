package com.mite.mixin;

import com.mite.content.MiteMyceliumTick;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.MyceliumBlock;
import net.minecraft.world.level.block.SpreadingSnowyBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-190：菌丝 {@code apk.updateTick:43-120} 的完整替换。
 *
 * <p>26.3 的 {@code MyceliumBlock} 不覆写 {@code randomTick}（由 {@code SpreadingSnowyBlock}
 * 提供：亮度 ≥9 时向 4 个随机方向扩散、否则变泥土），与 R196 的「组合光 ≤13 且非露天才扩散、
 * 1/4 概率、8 次选点、蘑菇计数、雨中冲刷」完全不同 ⇒ 在 {@code SpreadingSnowyBlock.randomTick}
 * HEAD 以 {@code instanceof MyceliumBlock} 门控取消并改走 {@link MiteMyceliumTick}。
 *
 * <p>{@code animateTick} 直接覆写 {@code MyceliumBlock} 本身（canonical 的 townaura 粒子 + nextFloat 序列）。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(SpreadingSnowyBlock.class)
public class R196MyceliumTickMixin {
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void mite$r196MyceliumRandomTick(BlockState state, ServerLevel level, BlockPos pos,
			RandomSource random, CallbackInfo ci) {
		if (state.getBlock() instanceof MyceliumBlock) {
			ci.cancel();
			MiteMyceliumTick.tick(level, pos, random);
		}
	}
}
