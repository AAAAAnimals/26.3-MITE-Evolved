package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * canonical {@code apk.updateTick:43-120}（菌丝）逐支路实现。
 *
 * <ol>
 *   <li>{@code apk:54-56}：上方是水 ⇒ 变回泥土；</li>
 *   <li>{@code apk:58-60}：{@code nextInt(4) > 0} ⇒ 直接返回（**每次随机刻都消费一次 nextInt(4)**）；</li>
 *   <li>{@code apk:62-114}：{@code world.n(y+1) <= 13 && !isOutdoors} 时：
 *     <ul>
 *       <li>{@code nextInt(256) == 0} 且上方可放 ⇒ 统计 9×5×9 内蘑菇，&gt;2 则放弃，否则在上方放棕蘑菇；</li>
 *       <li>否则 8 次 {@code nextInt(3)/nextInt(5)/nextInt(3)} 选点（{@code dy∈{-1,0,1} 时须 dx/dz 非 0}），
 *           目标为泥土/草/耕地、上方组合光 ≤13 且菌丝可存活则跳出；再校验液体、光照与露天，满足则转化；</li>
 *     </ul></li>
 *   <li>{@code apk:115-117}：否则若为白天且（雨强不大于 0.2 或冻结）⇒ 变回泥土；</li>
 *   <li>{@code apk:122-128}：{@code nextInt(10)==0} ⇒ 在上方生成 townaura（现代 {@code MYCELIUM}）粒子，
 *       坐标各消费一次 {@code nextFloat}。</li>
 * </ol>
 *
 * <p><b>未游戏验证</b>。
 */
public final class MiteMyceliumTick {
	/** canonical {@code apk:39-41}。 */
	public static final int LIGHT_TOLERANCE = 13;

	private MiteMyceliumTick() {
	}

	public static void tick(ServerLevel level, BlockPos pos, RandomSource random) {
		// apk:50 -> aqz.updateTick:1111: legality precedes water and every RNG call.
		if (!isLegalAt(level, pos)) {
			level.setBlock(pos, Blocks.DIRT.defaultBlockState(), 2);
			return;
		}
		BlockPos above = pos.above();

		// apk:54-56：上方为水 ⇒ 泥土。
		if (level.getBlockState(above).getFluidState().is(FluidTags.WATER)) {
			level.setBlock(pos, Blocks.DIRT.defaultBlockState(), 2);
			return;
		}

		if (random.nextInt(4) > 0) {
			return;
		}

		if (combinedLight(level, above) <= LIGHT_TOLERANCE && !MiteOutdoors.isOutdoors(level, pos)) {
			if (random.nextInt(256) == 0 && level.getBlockState(above).isAir()) {
				int mushrooms = 0;

				for (int dx = -4; dx <= 4; dx++) {
					for (int dy = -2; dy <= 2; dy++) {
						for (int dz = -4; dz <= 4; dz++) {
							if (level.getBlockState(pos.offset(dx, dy, dz)).getBlock() instanceof MushroomBlock) {
								if (++mushrooms > 2) {
									return;
								}
							}
						}
					}
				}

				level.setBlock(above, Blocks.BROWN_MUSHROOM.defaultBlockState(), 2);
				return;
			}

			int dx = 0;
			int dy = 0;
			int dz = 0;

			for (int attempt = 0; attempt < 8; attempt++) {
				dx = random.nextInt(3) - 1;
				dy = random.nextInt(5) - 2;
				dz = random.nextInt(3) - 1;

				if ((dy != -1 && dy != 0 && dy != 1) || dx == 0 || dz == 0) {
					BlockPos test = pos.offset(dx, dy, dz);

					if (isSoil(level.getBlockState(test))
							&& combinedLight(level, test.above()) <= LIGHT_TOLERANCE
							&& isLegalAt(level, test)) {
						break;
					}
				}
			}

			BlockPos target = pos.offset(dx, dy, dz);

			if (!isLegalAt(level, target)) {
				return;
			}

			if (level.getBlockState(target.above()).liquid()) {
				return;
			}

			if (isSoil(level.getBlockState(target))
					&& combinedLight(level, target.above()) <= LIGHT_TOLERANCE
					&& !MiteOutdoors.isOutdoors(level, target)) {
				level.setBlock(target, Blocks.MYCELIUM.defaultBlockState(), 2);
			}
		} else if (MiteMoon.isDaytime(level.getOverworldClockTime())
				&& (!(level.getRainLevel(1.0F) > 0.2D) || isFreezing(level, pos))) {
			level.setBlock(pos, Blocks.DIRT.defaultBlockState(), 2);
		}
	}

	/** canonical {@code apk:123-128}：随机显示刻的 townaura 粒子。 */
	public static void animateTick(net.minecraft.world.level.Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(10) == 0) {
			level.addParticle(net.minecraft.core.particles.ParticleTypes.MYCELIUM,
					pos.getX() + random.nextFloat(), pos.getY() + 1.1F, pos.getZ() + random.nextFloat(),
					0.0, 0.0, 0.0);
		}
	}

	/** canonical {@code apk:92} {@code aqz.A / aqz.z / aqz.aF} = 泥土 / 草 / 耕地（仅这三类）。 */
	private static boolean isSoil(BlockState state) {
		Block block = state.getBlock();
		return block == Blocks.DIRT || block == Blocks.GRASS_BLOCK || block == Blocks.FARMLAND;
	}

	/**
	 * canonical {@code apk.isLegalAt:167-175}：{@code block_above == null || block_above instanceof aou ||
	 * !block_above.isFaceFlatAndSolid(world.h(x,y+1,z), EnumFace.BOTTOM)}。
	 *
	 * <p>{@code aqz.isFaceFlatAndSolid:1080-1082} 的默认实现 **忽略 face**，等于
	 * {@code isAlwaysSolidStandardFormCube() || (isNeverSolidStandardFormCube() ? false : isSolid(metadata) &&
	 * isStandardFormCube(metadata))}，即“实心标准形态立方体”，但该虚方法另有 9 个覆写族
	 * （{@code BlockSlab.java:80}、{@code aoc.java:93}、{@code aof.java:306}、{@code aqp.java:362}、
	 * {@code arf.java:150}、{@code ari.java:222}、{@code ast.java:480}、{@code asv.java:178}）按面判定，
	 * 因此必须走带面的入口而不是“忽略 face 的简化式”。
	 *
	 * <p>{@code aou} = 巨大蘑菇（brown/red giant），对应宿主 {@code HugeMushroomBlock}。
	 * 现代 {@code isFaceSturdy(DOWN)} 不等价（半砖/楼梯等的底面可支撑却不是标准立方体；树叶等标准立方体的
	 * DOWN 面也不一定 sturdy），故改用 W09 已交付的方块级静态表
	 * {@code MiteR196BlockFaces.isFaceFlatAndSolid(state, Direction.DOWN)}：它按
	 * {@code aqz.java:1080-1082} 默认式 + 上述覆写族、以及 {@code aqz.java:1027-1029/1047-1049} 的
	 * 方块级 {@code isAlwaysStandardFormCube}/{@code isAlwaysSolidStandardFormCube} 常量逐 state 复算，
	 * 与 canonical 的 per-block 常量语义一致（canonical 的 per-state {@code isOpaqueStandardFormCube} 是
	 * 未实现的报错分支，见 {@code aqz.java:1013-1017}，故不能按“如今只测不透明”反向简化）。
	 */
	private static boolean isLegalAt(ServerLevel level, BlockPos pos) {
		BlockPos above = pos.above();
		BlockState state = level.getBlockState(above);
		return state.getBlock() instanceof net.minecraft.world.level.block.HugeMushroomBlock
				|| !MiteR196BlockFaces.isFaceFlatAndSolid(state, net.minecraft.core.Direction.DOWN);
	}

	private static int combinedLight(ServerLevel level, BlockPos pos) {
		return level.getMaxLocalRawBrightness(pos);
	}

	/** canonical acq:247-248: the boundary is inclusive. */
	private static boolean isFreezing(ServerLevel level, BlockPos pos) {
		return level.getBiome(pos).value().getBaseTemperature() <= 0.15F;
	}
}
