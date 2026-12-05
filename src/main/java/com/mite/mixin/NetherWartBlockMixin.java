package com.mite.mixin;

import com.mite.content.MiteOutdoors;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 主线05 · R196 下界疣生长与「非下界自毁」（canonical {@code apl.updateTick:50-60}）。
 *
 * <p>R196：
 * <ul>
 *   <li>{@code !world.t.f}（{@code aei.f = is_nether}）即**不在下界**时：直接
 *       {@code dropBlockAsEntityItem(setDroppedSelf())} 掉自身、{@code world.i(x,y,z)} 移除，不再生长；</li>
 *   <li>否则 {@code metadata < 3 && random.nextInt(40) == 0} → {@code ++metadata}（age 0→3）。</li>
 * </ul>
 * 端口原状走现代 {@code NetherWartBlock.randomTick}：{@code random.nextInt(10) == 0}（**1/10，快 4 倍**），
 * 且主世界也能生长、永不自毁。
 *
 * <p>另补 canonical {@code apl.canBePlacedAt:40-43}：{@code world.isOutdoors(x,y,z) ? false : super}
 * ⇒ 下界疣**只能放在有遮蔽处**（露天放置非法）。映射到 {@code mayPlaceOn}（现代 {@code VegetationBlock.canSurvive}
 * 以**下方方块坐标**调用，故取 {@code pos.above()} = 疣自身坐标）。
 *
 * <p>随机源：canonical 用世界随机（{@code world.s}）；现代 {@code randomTick} 参数即 {@code level.getRandom()}。
 * <b>未游戏验证</b>。
 */
@Mixin(NetherWartBlock.class)
public class NetherWartBlockMixin {
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void mite$netherWartGrowth(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		ci.cancel();

		// apl:53-56：非下界 → 掉自身（setDroppedSelf）并移除。
		if (!level.dimension().equals(Level.NETHER)) {
			// 掉落语义集中在 StartingPlantDropsMixin（掉 1 个下界疣 + aqz:1303 消费一次世界随机）。
			Block.dropResources(state, level, pos, null, null, ItemStack.EMPTY);
			level.removeBlock(pos, false);
			return;
		}

		// apl:58-59：metadata < 3 且 1/40 → 生长一级。
		int age = state.getValue(NetherWartBlock.AGE);

		if (age < 3 && level.getRandom().nextInt(40) == 0) {
			level.setBlock(pos, state.setValue(NetherWartBlock.AGE, age + 1), 2);
		}
	}

	@Inject(method = "mayPlaceOn", at = @At("HEAD"), cancellable = true)
	private void mite$notOutdoors(BlockState below, BlockGetter level, BlockPos belowPos, CallbackInfoReturnable<Boolean> cir) {
		// VegetationBlock.canSurvive 以「下方方块坐标」调用 mayPlaceOn → 疣自身 = belowPos.above()。
		if (level instanceof Level lv && MiteOutdoors.isOutdoors(lv, belowPos.above())) {
			cir.setReturnValue(false);
		}
	}
}
