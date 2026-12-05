package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 主线05 · R196 可可豆荚生长（canonical {@code anm.updateTick:45-59}）。
 *
 * <p>R196：每随机刻若 {@code world.s.nextInt(40) == 0}（1/40）且 {@code growth < 2} 则
 * {@code growth+1}（metadata 位 2/3 = {@code (meta & 12) >> 2}，共 0..2 三阶段）。
 * 端口原状走现代 {@code CocoaBlock.randomTick}：{@code level.getRandom().nextInt(5) == 0}（**1/5，快 8 倍**）。
 *
 * <p>{@code super.updateTick}（{@code BlockMounted} 的支撑合法性 / 脱落后掉落）由现代
 * {@code canSurvive} + {@code neighborChanged} 交付，本 mixin 只替换随机生长，不改支撑语义。
 *
 * <p>随机源：canonical 用世界随机 {@code world.s}；现代 {@code randomTick} 的 {@code random} 即
 * {@code level.getRandom()}（{@code ServerLevel.tickChunk:530}），故用 {@code level.getRandom()} 同源。
 *
 * <p>随机刻资格：canonical {@code anm:8} 构造器调用 {@code this.b(true)}（{@code aqz:782-789}
 * 置 {@code cK=true}，{@code s()} 恒真），{@code js:1015-1018} 据此对**任意年龄**的可可豆荚
 * 派发随机刻；成熟的豆荚仍会抽一次 {@code world.s.nextInt(40)}（RNG 次数红线）。
 * 现代 {@code CocoaBlock.isRandomlyTicking}（{@code CocoaBlock.java:40-42}）为
 * {@code AGE < 2}，成熟豆荚不抽随机数，故此处恒真覆盖。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(CocoaBlock.class)
public class CocoaBlockMixin {
	/** {@code aqz:787-789} / {@code anm:8}：{@code cK=true} ⇒ 每个可可豆荚（含成熟）都参与随机刻。 */
	@Inject(method = "isRandomlyTicking", at = @At("HEAD"), cancellable = true)
	private void mite$alwaysRandomlyTicking(BlockState state, CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(true);
	}

	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void mite$cocoaGrowth(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		ci.cancel();

		// anm:52-57：world.s.nextInt(40) == 0 且 growth < 2 → growth+1（stage 0→1→2）。
		if (level.getRandom().nextInt(40) == 0) {
			int growth = state.getValue(CocoaBlock.AGE);

			if (growth < 2) {
				level.setBlock(pos, state.setValue(CocoaBlock.AGE, growth + 1), 2);
			}
		}
	}
}
