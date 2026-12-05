package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 花盆的支撑规则（{@code aoj:107-109}）。
 *
 * <pre>
 * public boolean isLegalOn(int metadata, aqz block_below, int block_below_metadata) {
 *    return block_below != null &amp;&amp; block_below != P &amp;&amp; block_below.isTopFlatAndSolid(block_below_metadata);
 * }
 * </pre>
 *
 * <p>即：下方必须是**顶面平整实心**的方块，且**不能是另一个花盆**（{@code P} = 花盆自身）。
 * 26.3 的 {@code FlowerPotBlock} 未覆写 {@code canSurvive}（{@code BlockBehaviour.canSurvive} 恒 true），
 * 导致花盆可以贴墙/吊顶放置 —— 本 mixin 在 {@code BlockBehaviour.canSurvive} 上以
 * {@code instanceof FlowerPotBlock} 门控补回该规则（同时覆盖原版空花盆与 {@code mite:potted_*}）。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(BlockBehaviour.class)
public abstract class R196FlowerPotSupportMixin {
	@Inject(method = "canSurvive", at = @At("HEAD"), cancellable = true)
	private void mite$r196FlowerPotSupport(BlockState state, LevelReader level, BlockPos pos,
			CallbackInfoReturnable<Boolean> cir) {
		if (!(state.getBlock() instanceof FlowerPotBlock)) {
			return;
		}

		BlockPos belowPos = pos.below();
		BlockState below = level.getBlockState(belowPos);

		// aoj:107-109：block_below != P && isTopFlatAndSolid。
		cir.setReturnValue(!(below.getBlock() instanceof FlowerPotBlock)
				&& below.isFaceSturdy(level, belowPos, Direction.UP));
	}
}
