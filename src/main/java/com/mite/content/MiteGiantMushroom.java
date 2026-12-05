package com.mite.content;

import java.util.Random;
import java.util.function.IntUnaryOperator;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HugeMushroomBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * canonical {@code afl}（{@code WorldGenBigMushroom}，MITE 巨型蘑菇生成器）的忠实移植。
 *
 * <p><b>消费者</b>：
 * <ul>
 *   <li>{@code acu.u}（{@code protected afe u = new afl();}，{@code acu:29}）——由
 *       {@code BiomeGenUnderworld.placeMycelium:49} 的 {@code !this.I.u.a(world, random, x, y+1, z)} 调用；
 *       无参 {@code afl()} → {@code this.a = 0} → {@code var6} 恒为 0 → **仅棕色巨型蘑菇**（{@code aqz.bs}=id99）。</li>
 *   <li>{@code apj.tryGrowGiantMushroom:157-210}——自然生长（棕，{@code apj:70-71}）用 {@code new afl(0)}；
 *       粪便施肥（红/棕，{@code apj:194-198}）用 {@code new afl(0)} / {@code new afl(1)}。**这是本移植此前缺失的路径**：
 *       端口曾用现代 {@code MushroomBlock.growMushroom} 特征，与 R196 生成形状和随机消费均不一致。</li>
 * </ul>
 *
 * <p><b>逐式保留</b>（{@code afl:17-153}）：首抽 {@code nextInt(2)}（消费顺序保留，随后被 {@code this.a} 覆盖）；
 * 空间检查（下方 3 层半径 0、以上半径 3；仅允许空气/树叶）；地面检查（{@code aqz.A}泥土/{@code aqz.z}草/{@code aqz.bD}菌丝）；
 * 帽（{@code var6==0} → 单层 {@code var12=3}；{@code var6==1} → {@code var16x=par4+var7-3} 起 4 层，底层半径 2、顶层半径 1）
 * 与躯干循环（metadata 10）。
 *
 * <p><b>元数据 → 现代方块状态映射</b>（1.6.4 巨型蘑菇 metadata → 现代 {@code HugeMushroomBlock} 布尔面，
 * 依据 {@code mc-26.3-src/.../fixes/BlockStateData.java:4115-4182} 的扁平化表）：
 * <pre>
 * 1→UP+N+W  2→UP+N  3→UP+N+E  4→UP+W  5→UP  6→UP+E  7→UP+S+W  8→UP+S  9→UP+S+E  0→无（inside）  10→stem
 * </pre>
 * {@code aqz.bs/bt}（{@code aou}，棕/红巨型）→ {@code BROWN_MUSHROOM_BLOCK}/{@code RED_MUSHROOM_BLOCK}；
 * metadata 10（{@code aou.a} 的 {@code skin_stem}）→ {@code MUSHROOM_STEM}（UP/DOWN=false、四面=true）。
 *
 * <p><b>登记（适配）</b>：① 无参地下入口 flag 2，指定类型自然/施肥入口 flag 3（canonical {@code afl} → {@code afe.a}）；
 * ② {@code aqz.t[]}（{@code isAlwaysOpaqueStandardFormCube}，{@code aqz:460}）→ 现代 {@code state.isSolidRender()}
 * （与 {@link MiteNormalCube} 同一映射约定）；③ 空间检查的「非空气即非树叶即失败」用现代 {@code BlockTags.LEAVES}
 * （canonical 仅 {@code aqz.P}=id18 橡树叶；地下世界无树叶，实际无差异）。
 */
public final class MiteGiantMushroom {
	private MiteGiantMushroom() {
	}

	/** canonical {@code afl()}（{@code this.a = 0}，棕色）。 */
	public static boolean tryPlace(WorldGenLevel level, Random random, int x, int y, int z) {
		return tryPlace(level, random::nextInt, x, y, z, 0, 2);
	}

	/** canonical {@code afl.a(abw,Random,int,int,int)}（服务端方块 tick 的 {@link RandomSource} 调用方）。 */
	public static boolean tryPlace(WorldGenLevel level, RandomSource random, int x, int y, int z, int variant) {
		return tryPlace(level, random::nextInt, x, y, z, variant, 3);
	}

	/** canonical {@code afl.a}；{@code variant} = {@code this.a}（0=棕 {@code aqz.bs}，1=红 {@code aqz.bt}）。 */
	private static boolean tryPlace(WorldGenLevel level, IntUnaryOperator nextInt, int x, int y, int z, int variant, int updateFlags) {
		// canonical afl:18-21：var6 = nextInt(2)（消费顺序保留），随后被 this.a(=variant) 覆盖。
		nextInt.applyAsInt(2);
		int height = nextInt.applyAsInt(3) + 4;

		if (y < 1 || y + height + 1 >= 256) {
			return false;
		}

		// canonical afl:26-52：空间检查（下方 3 层半径 0；以上半径 3；仅空气/树叶允许）。
		for (int yy = y; yy <= y + 1 + height; yy++) {
			int radius = yy <= y + 3 ? 0 : 3;

			for (int xx = x - radius; xx <= x + radius; xx++) {
				for (int zz = z - radius; zz <= z + radius; zz++) {
					boolean extremeX = xx == x - radius || xx == x + radius;
					boolean extremeZ = zz == z - radius || zz == z + radius;

					if (extremeX && extremeZ && radius > 0) {
						continue; // canonical：非 (extreme_x && extreme_z) 才检查
					}

					if (yy < 0 || yy >= 256) {
						return false;
					}

					BlockState state = level.getBlockState(new BlockPos(xx, yy, zz));

					if (!state.isAir() && !state.is(BlockTags.LEAVES)) {
						return false;
					}
				}
			}
		}

		// canonical afl:54-57：地面须泥土/草/菌丝。
		BlockState ground = level.getBlockState(new BlockPos(x, y - 1, z));

		if (!ground.is(Blocks.DIRT) && !ground.is(Blocks.GRASS_BLOCK) && !ground.is(Blocks.MYCELIUM)) {
			return false;
		}

		// canonical afl:59-140：帽。
		int capY = y + height;
		int startLayer = capY;
		if (variant == 1) {
			startLayer = y + height - 3;
		}

		for (int layer = startLayer; layer <= capY; layer++) {
			int radius = layer < capY ? 2 : 1;
			if (variant == 0) {
				radius = 3;
			}

			for (int xx = x - radius; xx <= x + radius; xx++) {
				for (int zz = z - radius; zz <= z + radius; zz++) {
					int metadata = 5;

					if (xx == x - radius) {
						metadata--;
					}

					if (xx == x + radius) {
						metadata++;
					}

					if (zz == z - radius) {
						metadata -= 3;
					}

					if (zz == z + radius) {
						metadata += 3;
					}

					// canonical afl:93：`var6 == 0 || var11 < par4 + var7`（红蘑菇仅帽内层参与塑形）。
					if (variant == 0 || layer < capY) {
						if ((xx == x - radius || xx == x + radius) && (zz == z - radius || zz == z + radius)) {
							continue;
						}

						if (xx == x - (radius - 1) && zz == z - radius) {
							metadata = 1;
						}

						if (xx == x - radius && zz == z - (radius - 1)) {
							metadata = 1;
						}

						if (xx == x + (radius - 1) && zz == z - radius) {
							metadata = 3;
						}

						if (xx == x + radius && zz == z - (radius - 1)) {
							metadata = 3;
						}

						if (xx == x - (radius - 1) && zz == z + radius) {
							metadata = 7;
						}

						if (xx == x - radius && zz == z + (radius - 1)) {
							metadata = 7;
						}

						if (xx == x + (radius - 1) && zz == z + radius) {
							metadata = 9;
						}

						if (xx == x + radius && zz == z + (radius - 1)) {
							metadata = 9;
						}

						if (metadata == 5 && layer < capY) {
							metadata = 0;
						}
					}

					// canonical afl:135：(var15 != 0 || par4 >= par4+var7-1)；var7>=4 时后项恒假。
					if (metadata != 0 && !isSolidOpaqueStandardFormCube(level, xx, layer, zz)) {
						level.setBlock(new BlockPos(xx, layer, zz), capState(variant, metadata), updateFlags);
					}
				}
			}
		}

		// canonical afl:142-147：躯干（metadata 10）。
		for (int i = 0; i < height; i++) {
			if (!isSolidOpaqueStandardFormCube(level, x, y + i, z)) {
				level.setBlock(new BlockPos(x, y + i, z), stemState(variant), updateFlags);
			}
		}

		return true;
	}

	/** canonical {@code aqz.t[id]}（{@code isAlwaysOpaqueStandardFormCube}）→ 现代 {@code isSolidRender()}。 */
	private static boolean isSolidOpaqueStandardFormCube(WorldGenLevel level, int x, int y, int z) {
		if (y < 0 || y >= 256) {
			return false;
		}

		return level.getBlockState(new BlockPos(x, y, z)).isSolidRender();
	}

	/** 1.6.4 metadata（0/1/2/3/4/5/6/7/8/9）→ 现代 {@code HugeMushroomBlock} 布尔面。 */
	private static BlockState capState(int variant, int metadata) {
		BlockState state = (variant == 0 ? Blocks.BROWN_MUSHROOM_BLOCK : Blocks.RED_MUSHROOM_BLOCK).defaultBlockState();
		boolean north = metadata == 1 || metadata == 2 || metadata == 3;
		boolean south = metadata == 7 || metadata == 8 || metadata == 9;
		boolean west = metadata == 1 || metadata == 4 || metadata == 7;
		boolean east = metadata == 3 || metadata == 6 || metadata == 9;
		boolean up = metadata >= 1 && metadata <= 9;

		return state
				.setValue(HugeMushroomBlock.UP, up)
				.setValue(HugeMushroomBlock.DOWN, false)
				.setValue(HugeMushroomBlock.NORTH, north)
				.setValue(HugeMushroomBlock.SOUTH, south)
				.setValue(HugeMushroomBlock.WEST, west)
				.setValue(HugeMushroomBlock.EAST, east);
	}

	/** metadata 10（{@code aou.a} 的 {@code skin_stem}）→ 现代 {@code MUSHROOM_STEM}（UP/DOWN=false、四面=true）。 */
	private static BlockState stemState(int variant) {
		BlockState state = Blocks.MUSHROOM_STEM.defaultBlockState();

		return state
				.setValue(HugeMushroomBlock.UP, false)
				.setValue(HugeMushroomBlock.DOWN, false)
				.setValue(HugeMushroomBlock.NORTH, true)
				.setValue(HugeMushroomBlock.SOUTH, true)
				.setValue(HugeMushroomBlock.WEST, true)
				.setValue(HugeMushroomBlock.EAST, true);
	}
}
