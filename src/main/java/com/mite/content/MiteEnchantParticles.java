package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/**
 * R196 附魔台随机刻粒子（{@code aoc.java:16-47}，{@code b(world,x,y,z,Random)}）。
 *
 * <p>逐字结构：</p>
 * <ul>
 *   <li>{@code :20-25} 5×5 环带（{@code x-2..x+2} × {@code z-2..z+2}）；当 {@code x2} 在中间三列
 *       （{@code x-1..x+1}）且 {@code z2 == z-1} 时把 {@code z2} 直接跳到 {@code z+2} —— 于是每轮内层
 *       只处理 2 个点，总候选 = 2×3 + 5×2 = **16 点**（不是 24；链记录里的 24 是未扣跳位的误算）。</li>
 *   <li>{@code :26} 每点先 {@code nextInt(16) == 0}。</li>
 *   <li>{@code :27-31} 对 {@code y..y+1} 两层，若该处是书架（{@code aqz.as} = 53 号方块、id 47）
 *       且**中点**（{@code (x2-x)/2+x}，{@code (z2-z)/2+z}）不是空气则 break。</li>
 *   <li>{@code :33-41} {@code spawnParticle(enchantmenttable, x+0.5, y+2.0, z+0.5,
 *       x2-x+nextFloat()-0.5, y2-y-nextFloat()-1.0, z2-z+nextFloat()-0.5)}。</li>
 * </ul>
 */
public final class MiteEnchantParticles {
	private MiteEnchantParticles() {
	}

	public static void tick(Level level, BlockPos pos, RandomSource random) {
		int x = pos.getX();
		int y = pos.getY();
		int z = pos.getZ();

		for (int x2 = x - 2; x2 <= x + 2; x2++) {
			for (int z2 = z - 2; z2 <= z + 2; z2++) {
				// aoc:22-24：中间三列的 z-1 直接跳位到 z+2。
				if (x2 > x - 2 && x2 < x + 2 && z2 == z - 1) {
					z2 = z + 2;
				}

				if (random.nextInt(16) != 0) {
					continue;
				}

				for (int y2 = y; y2 <= y + 1; y2++) {
					BlockPos shelfPos = new BlockPos(x2, y2, z2);

					if (!level.getBlockState(shelfPos).is(Blocks.BOOKSHELF)) {
						continue;
					}

					BlockPos midPos = new BlockPos((x2 - x) / 2 + x, y2, (z2 - z) / 2 + z);

					if (!level.isEmptyBlock(midPos)) {
						break;
					}

					level.addParticle(ParticleTypes.ENCHANT,
							x + 0.5, y + 2.0, z + 0.5,
							x2 - x + random.nextFloat() - 0.5,
							y2 - y - random.nextFloat() - 1.0F,
							z2 - z + random.nextFloat() - 0.5);
				}
			}
		}
	}

	/**
	 * 开启门：{@code aoc:61-63} {@code if (!world.isAirOrPassableBlock(x, y+1, z, false)) return false;}
	 * —— 上方格是空气，或"非液体且非实心"才放行。
	 */
	public static boolean canOpen(Level level, BlockPos pos) {
		net.minecraft.world.level.block.state.BlockState above = level.getBlockState(pos.above());

		if (above.isAir()) {
			return true;
		}

		return !above.liquid() && !above.isSolid();
	}
}
