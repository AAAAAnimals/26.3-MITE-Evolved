package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * canonical {@code BlockMantleOrCore.updateTick}（地下世界地幔/核心）的现代等价：震颤点燃行为。
 *
 * <p>不可破坏（hardness -1）/抗爆 6000000/发光 0.9（`(int)(15.0F*0.9F)` = 亮度 13）/不可搬运由注册属性承担；本类仅实现点燃语义。
 * <p>**近似记录**：canonical {@code ape.m:102-105} = {@code block.cU.canCatchFire()} 且排除 netherrack 材质；
 * 此处以现代 {@link BlockState#isFlammable} 近似，未逐材质等价（标记未完成）。
 */
public class MiteMantleBlock extends Block {
	public MiteMantleBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		// canonical: int n = rand.nextInt(3); 逐格上移试探，遇空气且邻面可燃则点燃
		int n = random.nextInt(3);
		int x = pos.getX();
		int y = pos.getY();
		int z = pos.getZ();
		for (int i = 0; i < n; i++) {
			x += random.nextInt(3) - 1;
			y++;
			z += random.nextInt(3) - 1;
			BlockPos here = new BlockPos(x, y, z);
			BlockState at = level.getBlockState(here);
			if (at.isAir()) {
				if (flammable(level, x - 1, y, z) || flammable(level, x + 1, y, z)
						|| flammable(level, x, y, z - 1) || flammable(level, x, y, z + 1)
						|| flammable(level, x, y - 1, z) || flammable(level, x, y + 1, z)) {
					level.setBlock(here, Blocks.FIRE.defaultBlockState(), 3);
					return;
				}
			} else if (MiteBlockSolidity.isSolid(at)) {
				return;
			}
		}
		if (n == 0) {
			int ox = pos.getX();
			int oz = pos.getZ();
			int fy = pos.getY();
			for (int i = 0; i < 3; i++) {
				x = ox + random.nextInt(3) - 1;
				z = oz + random.nextInt(3) - 1;
				BlockPos above = new BlockPos(x, fy + 1, z);
				if (level.isEmptyBlock(above) && flammable(level, x, fy, z)) {
					level.setBlock(above, Blocks.FIRE.defaultBlockState(), 3);
				}
			}
		}
	}

	private static boolean flammable(Level level, int x, int y, int z) {
		BlockPos p = new BlockPos(x, y, z);
		// 近似：canonical ape.m = material.canCatchFire() 且排除 netherrack 材质；现代用 ignitedByLava（可燃）近似。
		BlockState s = level.getBlockState(p);
		// A-394: R196 aon(草方块) 材质 akc.b can_catch_fire=true（akc.java:44,238-251; ape.java:102-105）。
		return s.ignitedByLava() || s.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK);
	}
}
