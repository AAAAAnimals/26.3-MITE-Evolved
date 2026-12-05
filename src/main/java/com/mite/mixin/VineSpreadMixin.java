package com.mite.mixin;

import com.mite.content.MiteVineSpread;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #37：藤蔓蔓延（canonical {@code arm.updateTick:216-311}）。
 *
 * <p>现代 {@code VineBlock.randomTick} 为原版藤蔓生长算法（{@code random.nextInt(4)} + 方向随机 + 1/20 向上），
 * 与 R196 完全不同 → 在 HEAD 覆盖为 R196 判定并取消原逻辑（同 {@code LeavesDecayMixin} 的做法）。
 *
 * <p>基类合法性检查及裁剪在 MiteVineSpread.tick 的扩散抽样前完成；
 * fast_forwarding 由 MiteFastForwarding 提供，回补期用 canonical 1/16 分支。
 */
@Mixin(VineBlock.class)
public class VineSpreadMixin {
	/** arm:141-164: downward placement copies the vine above, including every supported side. */
	@Inject(method = "getStateForPlacement", at = @At("HEAD"), cancellable = true)
	private void mite$downwardPlacement(net.minecraft.world.item.context.BlockPlaceContext context,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<BlockState> cir) {
		if (context.getClickedFace() != net.minecraft.core.Direction.DOWN) return;
		BlockPos pos = context.getClickedPos();
		BlockState above = context.getLevel().getBlockState(pos.above());
		if (!above.is(net.minecraft.world.level.block.Blocks.VINE)) { cir.setReturnValue(null); return; }
		int bits = MiteVineSpread.metadataOf(above);
		BlockState existing = context.getLevel().getBlockState(pos);
		if (existing.is(net.minecraft.world.level.block.Blocks.VINE)) {
			if (Integer.bitCount(bits) > 1) { cir.setReturnValue(null); return; }
			int old = MiteVineSpread.metadataOf(existing);
			cir.setReturnValue((old | bits) == old ? null : MiteVineSpread.stateOf(old | bits));
		} else cir.setReturnValue(MiteVineSpread.stateOf(bits));
	}
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void mite$r196VineSpread(BlockState state, ServerLevel level, BlockPos pos, RandomSource random,
			CallbackInfo ci) {
		MiteVineSpread.tick(level, pos, state, random);
		ci.cancel();
	}

	@Inject(method = "updateShape", at = @At("HEAD"), cancellable = true)
	private void mite$r196VineSupport(BlockState state, net.minecraft.world.level.LevelReader level,
			net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos,
			net.minecraft.core.Direction direction, BlockPos neighbourPos, BlockState neighbourState,
			RandomSource random, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<BlockState> cir) {
		cir.setReturnValue(MiteVineSpread.updatedState(level, pos, state));
	}

	@Inject(method = "canSurvive", at = @At("HEAD"), cancellable = true)
	private void mite$r196VineCanStay(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(!MiteVineSpread.updatedState(level, pos, state).isAir());
	}
}
