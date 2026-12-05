package com.mite.content;

import java.util.Random;

/**
 * R196 主世界基础矿脉/资源的**忠实算法核心**（canonical {@code acu.b} 序列 + {@code afq} 矿脉算法）。
 *
 * <p>纯算法、无游戏类依赖：通过 {@link World} 接口读写方块，便于独立数值对照与后续接入现代区块装饰。
 *
 * <p>canonical 依据：
 * <ul>
 *   <li>{@code acu.a:67-80}：{@code setSeed(chunkX + chunkZ*65536 + world.H()*4294967296L)}
 *       —— 前半为 **int** 乘加（保留溢出）再提升 long；{@code world.H()} = 世界种子（{@code abw.H:5182-5183}）。</li>
	 *   <li>{@code acu.b:341-354}：仅 {@code isOverworld()} 的 12 项序列（dirt, gravel, coal, copper, silver, gold, iron,
 *       mithril, silverfish, redstone, diamond, lapis）。{@code adamantiteGen} **不在**主世界序列。</li>
 *   <li>{@code acu.genMinable:315-338}：每轮先 {@code nextInt(10)==0} 才取 x/y/z；{@code y>=0} 才生成。</li>
 *   <li>{@code afq.generate:74-130} / {@code growVein:34-72} / 高度 {@code :132-326}。</li>
 * </ul>
 *
 * <p>方块以 canonical 数字 id 表达（{@link OreDef#blockId} / {@link World}）；现代方块映射在接入层完成，
 * 本类不引入现代默认值。
 */
public final class MiteOreGenerator {
	private MiteOreGenerator() {
	}

	/** canonical 方块/世界访问抽象（现代接入层实现；返回 canonical 数字 id）。 */
	public interface World {
		/** {@code abw.f(x,y,z):965-967} = 区块存在且 0<=y<256。 */
		boolean chunkExists(int x, int z);

		/** {@code abw.a(x,y,z)} = 读取方块 id；越界/未加载返回 -1。 */
		int getBlockId(int x, int y, int z);

		/** {@code abw.f(x,y,z,id,meta,2)} = 写入（flag 2）。 */
		void setBlock(int x, int y, int z, int blockId);

		/** {@code abw.isUnderworld()}（≠ Nether）。 */
		boolean isUnderworld();

		/** {@code abw.underworld_y_offset}（主世界为 0）。 */
		int underworldYOffset();

		/** {@code abw.H()} = 世界种子。 */
		long levelSeed();

		/** 该列 biome 是否属于 canonical {@code acq.d}/{@code acq.s}（用于泥土表面处理）；未知返回 false。 */
		boolean isDirtSurfaceNonGrassBiome(int x, int y, int z);

		/** canonical {@code abw.isAirOrPassableBlock(x,y,z,true)}。 */
		boolean isAirOrPassable(int x, int y, int z);

		/** canonical {@code abw.l:1350-1351 -> chunk.d} 的**未证**语义（高度图/天空判定，非普通覆盖）；映射前须独立取证。 */
		boolean canonicalChunkDSurfaceCondition(int x, int y, int z);

		/** canonical 泥土脉地表块选择：{@code biome != acq.d && != acq.s ? aqz.z : aqz.J}（返回 canonical 数字 id）。
		 * 传 y（= 脉节点高度，位于地表）以便取**地表列群系**，避免现代 3D 洞穴群系在 y=0 误判。 */
		int dirtSurfaceBlockForBiome(int x, int y, int z);
	}

	/** 一个可通过 {@link #codec} 判定的资源类别（对应 canonical {@code afq} 的 block 分支）。 */
	public enum Kind {
		DIRT, GRAVEL, COAL, COPPER, SILVER, IRON, GOLD, MITHRIL, SILVERFISH, REDSTONE, DIAMOND, LAPIS, ADAMANTITE
	}

	/** 主世界一个可生成资源：canonical 方块 id、目标块 id、脉大小、分支类别。 */
	public record OreDef(int blockId, int targetBlockId, int veinSize, Kind kind) {
	}

	// canonical 主世界序列（acu.b:341-354）；blockId/targetBlockId 由接入层提供**真实**现代 id（无占位）。

	/**
	 * 执行 canonical {@code acu.a()} 的**矿脉段**（{@code b()}）：
	 * 用 chunk 坐标与 {@code world.H()} 播种，按 12 项序列与 {@code genMinable} 规则生成。
	 *
	 * @param defs 12 项（顺序即 acu.b:341-354），每项含 depth 标志；depth 用 {@code boolean} 传入
	 */
	public static void decorateOverworld(World world, OreDef[] defs, boolean[] depth, int chunkX, int chunkZ) {
		decorate(world, defs, new int[]{200, 200, 50, 40, 10, 20, 60, 10, 5, 10, 5, 5}, depth, chunkX, chunkZ);
	}

	/**
	 * 通用序列执行（canonical {@code acu.a()} 矿脉段）：{@code world.H()} × 4294967296L + int(chunkX + chunkZ*65536)
	 * 播种，按 {@code freq}/{@code defs}/{@code depth} 逐项 {@code genMinable}。主世界与地下世界共用同一核心。
	 */
	public static void decorate(World world, OreDef[] defs, int[] freq, boolean[] depth, int chunkX, int chunkZ) {
		decorateWithRandom(world, defs, freq, depth, chunkX, chunkZ, null);
	}

	/**
	 * A01-003：canonical {@code acu.a:72-77} 语义 —— {@code this.b = par2Random; this.b.setSeed(...)}
	 * 是对**传入 Random 实例**的原地 re-seed（aet:506 传 {@code this.k}），装饰消费完后
	 * aet:527-528 继续用同一实例生成 animal/aquatic。{@code reuse != null} 时原地 re-seed 并消费它
	 * （终态回传给调用方）；{@code null} 时自建（旧行为，地下世界等无 population 交接的路径）。
	 */
	public static Random decorateWithRandom(World world, OreDef[] defs, int[] freq, boolean[] depth, int chunkX, int chunkZ,
			Random reuse) {
		if (defs.length != depth.length || defs.length != freq.length) {
			throw new IllegalArgumentException("defs/freq/depth length mismatch");
		}

		int hashed = chunkX + chunkZ * 65536; // int 乘加（保留溢出）
		long seed = (long) hashed + world.levelSeed() * 4294967296L; // 再提升 long
		// acu:73-74：setSeed 到传入实例（原地），不 new —— 终态由 seed 公式 + 本装饰消费序列唯一决定。
		Random random = reuse != null ? reuse : new Random(seed);
		random.setSeed(seed);

		for (int s = 0; s < defs.length; s++) {
			genMinable(world, random, freq[s], defs[s], depth[s], chunkX, chunkZ);
		}
		return random;
	}

	/** canonical {@code acu.genMinable:315-338}（含 underworld 倍率；主世界 offset=0 不触发）。 */
	private static void genMinable(World world, Random random, int frequency, OreDef ore, boolean depth,
			int chunkX, int chunkZ) {
		if (world.underworldYOffset() != 0 && ore.kind() != Kind.GRAVEL) {
			frequency *= 8;

			if (ore.kind() == Kind.ADAMANTITE) { // canonical acu.genMinable:322-327
				frequency *= 2;
			}
		}

		while (frequency-- > 0) {
			if (random.nextInt(10) == 0) {
				int x = chunkX + random.nextInt(16);
				int y = getRandomVeinHeight(world, random, ore.kind());
				int z = chunkZ + random.nextInt(16);

				if (y >= 0) {
					generate(world, random, ore, x, y, z, depth);
				}
			}
		}
	}

	/** {@code abw.f(x,y,z):965-967} 守卫：**同时**要求 {@code 0<=y<256} 且区块已加载（现代存在负 Y，必须显式拒绝）。 */
	private static boolean canonicalBlockGuard(World world, int x, int y, int z) {
		return y >= 0 && y < 256 && world.chunkExists(x, z);
	}

	/** Single vein at one position (canonical {@code afq.generate} without the genMinable frequency loop). */
	public static void placeVein(World world, Random rand, OreDef ore, int x, int y, int z) {
		generate(world, rand, ore, x, y, z, false);
	}

	/** canonical {@code afq.generate:74-130}。 */
	private static void generate(World world, Random rand, OreDef ore, int x, int y, int z, boolean depth) {
		if (!(canonicalBlockGuard(world, x, y, z) && world.getBlockId(x, y, z) == ore.targetBlockId())) {
			return;
		}

	 int veinSize = ore.veinSize();
		float scale = 1.0F;

		while (rand.nextInt(2) == 0) {
			scale = (float) (scale * (rand.nextFloat() * 0.6 + 0.7F));
		}

		scale = Math.min(scale, 4.0F);

		if (depth) {
			int range = getMaxVeinHeight(world, ore.kind()) - getMinVeinHeight(world, ore.kind());

			if (range > 16) {
				float relativeHeight = ((float) y - getMinVeinHeight(world, ore.kind())) / range;
				scale *= 1.0F - relativeHeight + 0.5F;
			}
		}

		if (veinSize * scale <= 3.0F && rand.nextInt(2) == 0) {
			if (rand.nextInt(2) != 0) {
				return;
			}

			scale *= 2.0F;
		}

		veinSize = (int) (veinSize * scale);

		if (veinSize < 1) {
			return;
		}

		if (veinSize == 1) {
			if (rand.nextInt(3) != 0) {
				return;
			}

			veinSize = 3;
		} else if (veinSize == 2) {
			if (rand.nextInt(3) == 0) {
				return;
			}

			veinSize = 3;
		} else if (veinSize > 32) {
			veinSize = 32;
		}

		boolean mustBeSupported = world.isUnderworld() && ore.kind() == Kind.GRAVEL;
		boolean isDirt = ore.kind() == Kind.DIRT;
		growVein(world, rand, ore, veinSize, x, y, z, mustBeSupported, isDirt);
	}

	/** canonical {@code afq.growVein:34-72}；返回实际生成数量。 */
	private static int growVein(World world, Random rand, OreDef ore, int blocksToGrow, int x, int y, int z,
			boolean mustBeSupported, boolean isDirt) {
		if (!(blocksToGrow >= 1 && canonicalBlockGuard(world, x, y, z) && world.getBlockId(x, y, z) == ore.targetBlockId())) {
			return 0;
		}

		if (mustBeSupported && !(y >= 1 && !world.isAirOrPassable(x, y - 1, z))) {
			return 0;
		}

		int placed;

		if (isDirt && world.canonicalChunkDSurfaceCondition(x, y + 1, z)) {
			// canonical world.l(x,y+1,z) 为真时按 biome 选表面块；接入层经 aboveIsDirtSurfaceCover/worldBelow 抽象表达。
			world.setBlock(x, y, z, world.dirtSurfaceBlockForBiome(x, y, z));
			placed = 1;
		} else {
			world.setBlock(x, y, z, ore.blockId());
			placed = 1;
		}

		int grown = placed;

		for (int attempts = 0; attempts < 16; attempts++) {
			int dx = 0;
			int dy = 0;
			int dz = 0;
			int axis = rand.nextInt(3);

			if (axis == 0) {
				dx = rand.nextInt(2) == 0 ? -1 : 1;
			} else if (axis == 1) {
				dy = rand.nextInt(2) == 0 ? -1 : 1;
			} else {
				dz = rand.nextInt(2) == 0 ? -1 : 1;
			}

			grown += growVein(world, rand, ore, blocksToGrow - grown, x + dx, y + dy, z + dz, mustBeSupported, isDirt);

			if (grown == blocksToGrow) {
				break;
			}
		}

		return grown;
	}

	// ---- canonical afq height methods (afq:132-326) ----

	private static int getMaxVeinHeight(World world, Kind k) {
		if (world.isUnderworld()) {
			return 255;
		}

		return switch (k) {
			case DIRT, GRAVEL, COPPER -> 128;
			case COAL, SILVER -> 96;
			case GOLD -> 48;
			case IRON -> 64;
			case MITHRIL, DIAMOND -> 32;
			case SILVERFISH, REDSTONE, ADAMANTITE -> 24;
			case LAPIS -> 40;
		};
	}

	private static int getMinVeinHeight(World world, Kind k) {
		if (world.isUnderworld()) {
			return 0;
		}

		return switch (k) {
			case DIRT -> 32;
			case GRAVEL -> 24;
			case COAL -> 16;
			case LAPIS -> 8;
			default -> 0;
		};
	}

	/** canonical {@code afq.getRandomVeinHeight:248-261} 地下世界分支 + 主世界分支；逐步保留 Random 消费与浮点顺序。 */
	public static int getRandomVeinHeight(World world, Random rand, Kind k) {
		if (world.isUnderworld()) {
			// canonical afq:250-260：短路顺序与 nextFloat 消费必须保留
			int offset = world.underworldYOffset();
			if (offset != 0) {
				if (k == Kind.ADAMANTITE) { // aqz.oreAdamantium：直接 nextInt(16+offset)，不消费 nextFloat
					return rand.nextInt(16 + offset);
				}
				if (isApr(k) && rand.nextFloat() < 0.75F) { // apr：先 nextFloat，<0.75 → 起点 0..offset+15，否则 0..255
					return rand.nextInt(16 + offset);
				}
			}
			return rand.nextInt(256);
		}

		float relativeHeight;

		switch (k) {
			case DIRT, GRAVEL, COAL -> {
				do {
					relativeHeight = rand.nextFloat();
				} while (!(relativeHeight > rand.nextFloat()));
			}
			case COPPER -> {
				if (rand.nextInt(2) == 0) {
					relativeHeight = rand.nextFloat() * 0.6F + 0.4F;
				} else {
					do {
						relativeHeight = rand.nextFloat();
					} while (!(relativeHeight < rand.nextFloat()));
				}
			}
			case LAPIS -> relativeHeight = (rand.nextFloat() + rand.nextFloat()) / 2.0F;
			default -> {
				// SILVER/IRON/GOLD/MITHRIL/SILVERFISH/REDSTONE/DIAMOND：do{rh=nextFloat()}while(!(rh<nextFloat()))
				do {
					relativeHeight = rand.nextFloat();
				} while (!(relativeHeight < rand.nextFloat()));
			}
		}

		int minHeight = getMinVeinHeight(world, k);
		int heightRange = getMaxVeinHeight(world, k) - minHeight + 1;
		return minHeight + (int) (relativeHeight * heightRange);
	}

	/**
	 * canonical {@code apr} 的子类分类（决定地下世界 75% 低层抽样分支）：
	 * `aqz.oreCopper/oreSilver/L(BlockGoldOre)/M/oreMithril/aB/S` 为 {@code apr}；煤（共用枚举）亦属 apr。
	 * 艾德曼（走第一分支）、砂砾/红石/蠹虫石不属 apr。
	 */
	public static boolean isApr(Kind k) {
		return switch (k) {
			case COPPER, SILVER, GOLD, IRON, MITHRIL, DIAMOND, LAPIS, COAL -> true;
			default -> false;
		};
	}
}
