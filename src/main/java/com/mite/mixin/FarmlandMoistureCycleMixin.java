package com.mite.mixin;

import com.mite.content.MiteAgricultureClimate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 {@code aof.updateTick:45-61}：农田湿度循环，不使用现代固定湿度衰减替代。
 * 水源/流体搜索范围为 x/z ±4、y..y+1；无水时按 biome 温度与湿润度计算干涸概率。
 */
@Mixin(FarmlandBlock.class)
public class FarmlandMoistureCycleMixin {
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void mite$moistureCycle(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		if (!state.hasProperty(FarmlandBlock.MOISTURE)) return;
		// aof:46-47 checks legality before watering, rain or a drying RNG draw.
		if (level.getBlockState(pos.above()).getBlock() instanceof com.mite.content.MiteBlueberryBushBlock) {
			level.setBlock(pos, Blocks.DIRT.defaultBlockState(), 3);
			ci.cancel();
			return;
		}

		if (com.mite.content.MiteFarmland.hasNearbyWater(level, pos)) {
			if (state.getValue(FarmlandBlock.MOISTURE) != 7) {
				level.setBlock(pos, state.setValue(FarmlandBlock.MOISTURE, 7), 2);
			}
			ci.cancel();
			return;
		}

		// aof:53-54: rain adds one moisture before any drying random draw.
		if (level.isRainingAt(pos.above())) {
			int moisture = state.getValue(FarmlandBlock.MOISTURE);
			if (moisture < 7) level.setBlock(pos, state.setValue(FarmlandBlock.MOISTURE, moisture + 1), 3);
			ci.cancel();
			return;
		}
		float chance = com.mite.content.MiteAgricultureClimate.temperature(level, pos) - 0.15F;
		if (MiteAgricultureClimate.isHumid(level, pos)) chance -= 0.5F;
		chance = Math.max(chance, 0.0F);
		if (random.nextFloat() < chance) {
			int moisture = state.getValue(FarmlandBlock.MOISTURE);
			if (moisture > 0) {
				level.setBlock(pos, state.setValue(FarmlandBlock.MOISTURE, moisture - 1), 2);
			} else if (level.getBlockState(pos.above()).isAir() && !mite$hasPlant(level, pos)) {
				level.setBlock(pos, Blocks.DIRT.defaultBlockState(), 3);
			}
		}
		ci.cancel();
	}


	private static boolean mite$hasPlant(ServerLevel level, BlockPos pos) {
		// aof.k:89-101：±1 的上方 3x3 内有作物/藤蔓时不把农田转为泥土。
		for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
			BlockState above = level.getBlockState(pos.offset(x, 1, z));
			if (above.getBlock() instanceof net.minecraft.world.level.block.CropBlock
					|| above.getBlock() instanceof net.minecraft.world.level.block.StemBlock) return true;
		}
		return false;
	}
}
