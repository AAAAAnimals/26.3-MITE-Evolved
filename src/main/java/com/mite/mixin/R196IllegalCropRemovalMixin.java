package com.mite.mixin;

import com.mite.content.MiteBlocks;
import com.mite.content.MiteDeadCropBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A-86：作物失去支撑时不得掉落。
 *
 * <p>canonical {@code aqz.onNotLegal:1092-1100} 以 {@code BlockBreakInfo.setWasNotLegal()} 调
 * {@code dropBlockAsEntityItem}；作物 {@code anr.dropBlockAsEntityItem:324-336} 对「非玩家收获 / 非旱死 /
 * 非雪压 / 非 self-drop」一律返回 0 ⇒ 失去耕地支撑时**不掉落任何物品**，随后 {@code world.i(x,y,z)}
 * （flags 3）写空气。</p>
 *
 * <p>26.3 侧：{@code VegetationBlock.updateShape:24-36} 在 {@code !canSurvive} 时返回 AIR，
 * {@code NeighborUpdater} 把 shape 返回值交给 {@code Block.updateOrDestroy:212-229}；该处 AIR 分支在
 * bit32 未置时调用 {@code level.destroyBlock(pos, true, null, limit)} ⇒ {@code Block.dropResources}
 * ⇒ wheat 未成熟也掉 1 wheat_seeds、carrot/potato 掉 1 个、AGE=0 未 blighted 的 onion 掉 1 个。</p>
 *
 * <p>本 mixin 把「作物因形状更新被判非法而移除」改成「写空气、不掉落」，与 canonical 的 wasNotLegal
 * 分支对齐。仅拦截 {@code newState.isAir()} 且 bit32 未置的路径；玩家破坏（{@code Player.destroyBlock}）、
 * 爆炸、活塞等直接 {@code destroyBlock} 的路径不经过 {@code updateOrDestroy}，不受影响。</p>
 */
@Mixin(Block.class)
public class R196IllegalCropRemovalMixin {
	@Inject(method = "updateOrDestroy(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;II)V",
			at = @At("HEAD"), cancellable = true)
	private static void mite$r196NoDropOnIllegalRemoval(BlockState oldState, BlockState newState, LevelAccessor level,
			BlockPos pos, int updateFlags, int updateLimit, CallbackInfo ci) {
		if (!newState.isAir() || (updateFlags & 32) != 0 || level.isClientSide()) {
			return;
		}
		if (!mite$isR196Crop(oldState)) {
			return;
		}
		// canonical aqz.onNotLegal: 先按 wasNotLegal 掉落（作物为 0），再 world.i(x,y,z) 写空气。
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), updateFlags & -33, updateLimit);
		ci.cancel();
	}

	private static boolean mite$isR196Crop(BlockState state) {
		Block block = state.getBlock();
		return block instanceof CropBlock
				|| block == MiteBlocks.ONIONS
				|| block instanceof MiteDeadCropBlock;
	}
}
