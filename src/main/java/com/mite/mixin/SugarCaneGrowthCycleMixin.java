package com.mite.mixin;

import com.mite.content.MiteSugarCaneGrowth;
import com.mite.content.MiteSugarCanePlacement;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** aqe.updateTick:22-51：温度/概率/亮度/16阶段/最高三格甘蔗链。 */
@Mixin(SugarCaneBlock.class)
public class SugarCaneGrowthCycleMixin {
	/** aqe.isLegalAt/isLegalOn:59-84; modern tags permit extra supports and ice. */
	@Inject(method = "canSurvive", at = @At("HEAD"), cancellable = true)
	private void mite$legalSupport(BlockState state, LevelReader level, BlockPos pos,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(MiteSugarCanePlacement.isLegalAt(level, pos));
	}

	/**
	 * A-81：canonical {@code aqe.updateTick:22-25} 的第一步是 {@code super.updateTick}，
	 * 即 {@code aqz.updateTick:1111-1113} → {@code checkIfNotLegal:1102-1109} → 非法时
	 * {@code onNotLegal:1092-1100}（{@code dropBlockAsEntityItem(wasNotLegal)} + {@code world.i} 移除）
	 * 并 return，**不再进入**甘蔗的温度/0.8/亮度随机数分支。
	 *
	 * <p>非法甘蔗的掉落按 {@code aqe.dropBlockAsEntityItem:98-104}：{@code wasNotLegal} 先
	 * {@code destroyBlock(info,false,true)}（不掉默认掉落）再走
	 * {@code dropBlockAsEntityItem(info, yc.aL)}，即**掉 1 个甘蔗物品**。
	 */
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void mite$sugarCaneCycle(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		// aqz.updateTick / checkIfNotLegal：先在抽随机数之前判当前块合法性。
		if (!MiteSugarCanePlacement.isLegalAt(level, pos)) {
			// aqe.java:98-104 + abw.java:1194-1224：destroyBlock(info,false,true) → 2001(静音|非法) 后写空气，再掉 1 甘蔗。
			com.mite.content.MiteBreakContext.enterCrushSilentNotLegal();
			try {
				level.destroyBlock(pos, false);
			} finally {
				com.mite.content.MiteBreakContext.exit();
			}
			Block.popResource(level, pos, new ItemStack(Items.SUGAR_CANE));
			ci.cancel();
			return;
		}

		// Migrate the earlier port's position map once; AGE is serialized with the chunk.
		MiteSugarCaneGrowth legacy = level.getDataStorage().get(MiteSugarCaneGrowth.TYPE);
		if (legacy != null && legacy.contains(pos)) {
			state = state.setValue(SugarCaneBlock.AGE, legacy.stage(pos));
			level.setBlock(pos, state, 2);
			legacy.clear(pos);
		}
		float temperature = com.mite.content.MiteAgricultureClimate.temperature(level, pos);
		// aqe:35 `par1World.n(x,y,z)`：R196 n() = max(blockLight, skyLight - skyDarken)（abw:1366-1367 ->
		// abw:1412 -> adr:1137 `var6 -= par4`，this.j = abw.a(1.0F)）。现代取原亮度时传减暗 0 会丢掉
		// skyDarken ⇒ 夜间/雷雨也恒为 15。必须传 level.getSkyDarken()（同 LevelSkyBrightnessMixin 的契约）。
		if (random.nextFloat() > temperature - 0.2F || random.nextFloat() < 0.8F
				|| level.getRawBrightness(pos, level.getSkyDarken()) < 15) {
			ci.cancel();
			return;
		}
		int height = 1;
		while (level.getBlockState(pos.below(height)).is(Blocks.SUGAR_CANE)) height++;
		if (height >= 3 || !level.getBlockState(pos.above()).isAir()
				|| !level.canSeeSky(pos.above(2))) {
			ci.cancel();
			return;
		}
		int stage = state.getValue(SugarCaneBlock.AGE) + 1;
		if (stage >= 16) {
			level.setBlock(pos.above(), Blocks.SUGAR_CANE.defaultBlockState(), 3);
			stage = 0;
		}
		level.setBlock(pos, state.setValue(SugarCaneBlock.AGE, stage), 4);
		ci.cancel();
	}
}
