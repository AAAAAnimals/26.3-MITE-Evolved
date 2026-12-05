package com.mite.mixin;

import com.mite.content.MiteGrass;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SpreadingSnowyBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * canonical {@code aon.updateTick:105-131} 的「草扩散时消退践踏」分支：草方块随机 tick、上方亮度 ≥ 13 时，
 * 4 次随机偏移取一格；若该格已是草方块且 tramplings &gt; 0，则减一（每次随机 tick 至多一次）并结束。
 *
 * <p>替换宿主扩散循环，按 aon:105-131 保留四次候选、首个草/泥土命中即返回。
 * 候选同时核 aon.isLegalAt:153-164、canonical 组合光与 aqz.u 遮光值。
 */
@Mixin(SpreadingSnowyBlock.class)
public class GrassSpreadTrampleMixin {
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void mite$tramplingRecovery(BlockState state, ServerLevel level, BlockPos pos, RandomSource random,
			CallbackInfo ci) {
		if (!state.is(Blocks.GRASS_BLOCK)) {
			return;
		}

		// canonical aon.updateTick:96：world.n(x,y+1,z) < 13 时走清草分支，不递减践踏。
		BlockPos above = pos.above();
		int aboveBrightness = com.mite.content.W07R196Light.combinedLight(level, above.getX(), above.getY(), above.getZ()); // 同一 tick 内同一格只取一次
		if (aboveBrightness < 13) {
			// canonical aon.updateTick:97-104：上方亮度 < 4 且 aqz.u[above_id] > 2（遮光值 > 2）、
			// 且上方方块不是 aZ/aY（R196 的雪块/雪层）⇒ 草方块退回泥土（A.cF = 泥土 id 3，meta 0）。
			// 读取已核 aqz.u 投影；宿主 getLightDampening 并不恒等。雪/冰例外保留既有修复。
			if (aboveBrightness < 4) {
				BlockState aboveState = level.getBlockState(above);
				if (com.mite.content.MiteBlockProperties.lightOpacity(aboveState) > 2
						&& !aboveState.is(Blocks.SNOW_BLOCK) && !aboveState.is(Blocks.SNOW) && !aboveState.is(Blocks.ICE)) {
					level.setBlock(pos, Blocks.DIRT.defaultBlockState(), 2);
					ci.cancel();
					return;
				}
			}

			// canonical aon.updateTick:96-104 —— 上方亮度 < 13 时**只**走清草/退回泥土分支，
			// 不再扩散任何草；现代 SpreadingSnowyBlock.randomTick 在亮度 ≥4 仍会扩散，故必须取消（审计 05-P1-5）。
			ci.cancel();
			return;
		}

		// canonical aon.updateTick:105-131 — fully replaces host spread (always cancel).
		ci.cancel();
		for (int attempts = 0; attempts < 4; attempts++) {
			BlockPos target = pos.offset(random.nextInt(3) - 1, random.nextInt(5) - 3, random.nextInt(3) - 1);
			BlockState targetState = level.getBlockState(target);
			boolean isGrass = targetState.is(Blocks.GRASS_BLOCK);
			if (!isGrass && !targetState.is(Blocks.DIRT)) {
				continue;
			}
			if (!mite$legalGrassBelow(level.getBlockState(target.above()))) continue;
			if (com.mite.content.W07R196Light.combinedLight(level, target.getX(), target.getY() + 1, target.getZ()) < 4
					|| com.mite.content.MiteBlockProperties.lightOpacity(level.getBlockState(target.above())) > 2) {
				continue;
			}
			if (isGrass) {
				if (com.mite.content.MiteFastForwarding.isFastForwarding(level)) {
					return; // aon:117-119
				}
				int tramplings = MiteGrass.getTramplings(targetState);
				if (tramplings > 0) {
					level.setBlock(target, MiteGrass.setTramplings(targetState, tramplings - 1), 2);
				}
				return;
			}
			level.setBlock(target, Blocks.GRASS_BLOCK.defaultBlockState(), 3); // aon:128 world.c
			return;
		}
	}

	/** aon:153-164; hidesAdjacentSide(side=1) is read on the block ABOVE the grass. */
	private static boolean mite$legalGrassBelow(BlockState above) {
		var block = above.getBlock();
		if (above.isAir() || block instanceof net.minecraft.world.level.block.LeavesBlock
				|| above.is(Blocks.SNOW) || above.is(Blocks.SNOW_BLOCK)) return true;
		if (block instanceof net.minecraft.world.level.block.piston.PistonBaseBlock) return false;
		// aqp/BlockSlab: side=1 hides exactly when the BOTTOM face is flat and solid.
		if (block instanceof net.minecraft.world.level.block.StairBlock
				|| block instanceof net.minecraft.world.level.block.SlabBlock) {
			return !com.mite.content.MiteR196BlockFaces.isBottomFlatAndSolid(above);
		}
		// aoc and aru hide side=1; ang requires neighbor==cactus (false for grass),
		// anj/aot hide only side=0. All others inherit aqz's block-level opaque flag.
		boolean hides = block instanceof net.minecraft.world.level.block.EnchantingTableBlock
				|| above.is(Blocks.LILY_PAD)
				|| com.mite.content.MiteR196BlockFaces.isAlwaysOpaqueStandardFormCube(above);
		return !hides || !com.mite.content.MiteR196BlockFaces.isBottomFlatAndSolid(above);
	}
}
