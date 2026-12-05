package com.mite.content;

import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** acu.a:86-102 -> afu(7,sand), afb(4), afu(7,sand)。紧随矿脉，沿用同一Random。 */
public final class MiteSedimentGenerator {
	private MiteSedimentGenerator() { }

	public static void decorate(WorldGenLevel level, Random random, int originX, int originZ) {
		// acu.H=3/I=1/G=1；第三组原代码仍调用g（沙），不是h（砂砾）。
		// O-056 修法 A：跨区块可见性缓存（每次 decorate 调用内有效；canonical 读未加载=0、写未加载丢弃）。
		java.util.Map<Long, Boolean> readyCache = new java.util.HashMap<>();
		for (int i = 0; i < 3; i++) attempt(level, random, originX, originZ, false, readyCache);
		attempt(level, random, originX, originZ, true, readyCache);
		attempt(level, random, originX, originZ, false, readyCache);
	}

	private static void attempt(WorldGenLevel level, Random random, int originX, int originZ, boolean clay,
			java.util.Map<Long, Boolean> readyCache) {
		int x = originX + random.nextInt(16) + 8;
		int z = originZ + random.nextInt(16) + 8;
		int y = topSolidNonLeavesPlusOne(level, x, z, readyCache);
		// O-056 修法 A：canonical afu.a:14 `world.g(x,y,z) != akc.h`——未加载区块材质为空气 ⇒ 不 fire
		if (y < 0 || !ready(level, x, z, readyCache) || !level.getBlockState(new BlockPos(x, y, z)).is(Blocks.WATER)) return;
		int radius = random.nextInt((clay ? 4 : 7) - 2) + 2;
		int depth = clay ? 1 : 2;
		for (int xx = x - radius; xx <= x + radius; xx++) {
			for (int zz = z - radius; zz <= z + radius; zz++) {
				int dx = xx - x, dz = zz - z;
				if (dx * dx + dz * dz > radius * radius) continue;
				// canonical afu 的写入同样受「目标区块未加载即丢弃」约束（abw.f(...,2)）
				if (!ready(level, xx, zz, readyCache)) continue;
				for (int yy = y - depth; yy <= y + depth; yy++) {
					BlockPos pos = new BlockPos(xx, yy, zz);
					BlockState state = level.getBlockState(pos);
					if (state.is(Blocks.DIRT) || state.is(clay ? Blocks.CLAY : Blocks.GRASS_BLOCK)) {
						level.setBlock(pos, (clay ? Blocks.CLAY : Blocks.SAND).defaultBlockState(), 2);
						// afu:27-40 checks support legality only, not light/neighbours.
						if (!clay) {
							BlockPos above = pos.above();
							BlockState aboveState = level.getBlockState(above);
							if (!aboveState.isAir() && !isLegalOnSand(level, above, aboveState)) {
								level.setBlock(above, Blocks.AIR.defaultBlockState(), 2);
							}
						}
					}
				}
			}
		}
	}

	/** O-056 修法 A：按 (cx,cz) 缓存的 canonical「区块已加载（地形已写）」判据。 */
	private static boolean ready(WorldGenLevel level, int x, int z, java.util.Map<Long, Boolean> cache) {
		long key = (((long) (x >> 4)) << 32) ^ (z >> 4);
		Boolean hit = cache.get(key);
		if (hit != null) return hit;
		boolean value = MiteChunkReadiness.ready(level, x, z);
		cache.put(key, value);
		return value;
	}

	/** abw.i:2428-2448：最高实心、非树叶方块的 Y+1；afu/afb 再检查该格为水。 */
	private static int topSolidNonLeavesPlusOne(WorldGenLevel level, int x, int z,
			java.util.Map<Long, Boolean> readyCache) {
		// O-056 修法 A：canonical abw.i 在未加载区块扫到的全是 0 ⇒ 返回 -1
		if (!ready(level, x, z, readyCache)) {
			return -1;
		}

		MiteLakeWorldAdapter adapter = new MiteLakeWorldAdapter(level);
		// abw.i scans while y > 0; aqz.isSolid is not modern collision solidity.
		for (int y = level.getMaxY(); y > Math.max(0, level.getMinY() - 1); y--) {
			BlockState state = level.getBlockState(new BlockPos(x, y, z));
			if (!state.isAir() && !state.is(net.minecraft.tags.BlockTags.LEAVES)
					&& !adapter.isAirOrPassable(x, y, z, true)) return y + 1;
		}
		return -1;
	}

	private static boolean isLegalOnSand(WorldGenLevel level, BlockPos pos, BlockState state) {
		// ant:20-21, ang:117-118, aqe:83-84 and arf:49-52.
		if (state.is(Blocks.DEAD_BUSH) || state.is(Blocks.CACTUS)
				|| state.is(Blocks.SUGAR_CANE) || state.is(Blocks.SNOW)) return true;
		// BlockPlant:49-50, apj:124-130 and aro:41-42.
		if (state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN)
				|| MiteBlocks.isR196Flower(state)
				|| state.is(Blocks.BROWN_MUSHROOM) || state.is(Blocks.RED_MUSHROOM)
				|| state.is(Blocks.LILY_PAD)) return false;
		// Other mapped natural blocks inherit aqz's unconditional legality.
		// Unknown blocks retain the adapter's explicitly incomplete modern fallback.
		return new MiteLakeWorldAdapter(level).isLegalOn(pos.getX(), pos.getY(), pos.getZ(), 12);
	}
}
