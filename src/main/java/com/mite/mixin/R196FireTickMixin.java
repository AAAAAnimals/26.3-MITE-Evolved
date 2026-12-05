package com.mite.mixin;

import com.mite.content.MiteFireSpread;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-237：把 26.3 的 {@code FireBlock.tick} 整体换成 R196 {@code aoi.updateTick:97-188}。
 *
 * <p>为何在 HEAD 取消而不是逐点改：现代 tick 与 R196 的**结构**不同（现代先排下一次 tick、再涨 age；
 * 雨中用 {@code nextFloat()<0.2+age*0.03} 概率熄灭；扫描用现代赔率表），逐点改无法保序 ⇒ 整体接管。
 * 下一次 tick 由 {@link MiteFireSpread} 按 {@code 30 + nextInt(10)} 自行排（`aoi:122`）。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(FireBlock.class)
public class R196FireTickMixin {
	@Inject(method = "canSurvive", at = @At("HEAD"), cancellable = true)
	private void mite$r196FireSurvival(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(MiteFireSpread.canSurvive(level, pos));
	}

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void mite$r196FireTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		ci.cancel();
		MiteFireSpread.tick(level, pos, random);
	}
}
