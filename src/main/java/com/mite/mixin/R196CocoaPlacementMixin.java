package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 可可果放置门（{@code anm.java:62-78}，{@code BlockCocoa.canBePlacedAt}）：
 *
 * <pre>
 * aqz block_above = aqz.s[world.a(x, y + 1, z)];
 * if (block_above != aqz.bU &amp;&amp; !aoz.isBlockUnplacedJungleLeaves(world, x, y + 1, z)) return false;
 * boolean has_jungle_leaves_some_distance_above = false;
 * for (int dy = 1; dy &lt; 4; dy++)
 *    if (aoz.isBlockUnplacedJungleLeaves(world, x, y + dy, z)) { has = true; break; }
 * return !has ? false : super.canBePlacedAt(...);
 * </pre>
 *
 * <p>{@code aqz.bU} = 可可果方块本身（{@code aqz.java:166}）；{@code aoz.isBlockUnplacedJungleLeaves}
 * （{@code aoz.java:285-293}）= 方块为树叶 {@code aqz.P} 且 metadata 为 **3 或 11**（3 = 丛林树叶可衰减，
 * 11 = 3|8；二者 bit4 均为 0）⇒ 丛林叶且 {@code PERSISTENT=false}。玩家放置的叶片不合法。
 *
 * <p>用 {@code getStateForPlacement} 而不是 {@code canSurvive}：canonical 的 {@code canBePlacedAt} 只在放置时被调用，
 * 不会因为上方树叶消失而弹掉既有可可果；{@code getStateForPlacement} 同样只在放置路径生效（世界生成走
 * {@code setBlock} 不经过它，与 canonical 的 {@code setBlockAndMetadata} 绕过 canBePlacedAt 一致）。
 */
@Mixin(CocoaBlock.class)
public class R196CocoaPlacementMixin {
	@Inject(method = "getStateForPlacement", at = @At("HEAD"), cancellable = true)
	private void mite$r196CocoaGate(BlockPlaceContext context, CallbackInfoReturnable<BlockState> cir) {
		BlockPos pos = context.getClickedPos();
		var level = context.getLevel();

		boolean aboveIsCocoaOrLeaves = level.getBlockState(pos.above()).is(Blocks.COCOA)
				|| isJungleLeaves(level, pos.above());
		if (!aboveIsCocoaOrLeaves) {
			cir.setReturnValue(null);
			return;
		}

		boolean leavesAbove = false;
		for (int dy = 1; dy < 4; dy++) {
			if (isJungleLeaves(level, pos.above(dy))) {
				leavesAbove = true;
				break;
			}
		}

		if (!leavesAbove) {
			cir.setReturnValue(null);
		}
	}

	private static boolean isJungleLeaves(LevelReader level, BlockPos pos) {
		BlockState leaves = level.getBlockState(pos);
		return leaves.is(Blocks.JUNGLE_LEAVES) && !leaves.getValue(LeavesBlock.PERSISTENT);
	}
}
