package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196 藤蔓蔓延（canonical {@code arm.updateTick:216-311}）——#37 全局 RNG 游标消费者之一。
 *
 * <pre>
 * arm.updateTick:
 *   if (super.updateTick(...)) return true;                       // 基类行为（端口登记，见下）
 *   if (fast_forwarding ? chance_in_16[++RNG.random_number_index & 32767]
 *                       : chance_in_4[++RNG.random_number_index & 32767]) {
 *      // 9×9×3 内藤蔓计数：满 5 个 → dense（阻止向上/侧向蔓延）
 *      // roll = rand.nextInt(6); side = r.e[roll]  (-1,-1,2,0,1,3)
 *      // roll==1 且 y&lt;255 且上方为空气 → 向上放置（元数据 = rand.nextInt(16) & 本块元数据，逐侧校验支撑）
 *      // roll∈2..5 且本块无该侧 → 侧向：支撑为不透明立方体则给本块加该侧；否则按 clockwise/counter-clockwise
 *      //                           顺序向邻格/斜格蔓延（1&lt;&lt;(side+2&amp;3)），再退回「向上支撑则放裸藤」
 *      // y&gt;1 → 下方：空气则 [坐标哈希 chance_in_4[x*25498+y*544685+z*8567567 &amp; 32767] || 上方非藤] 才放置；
 *      //          下方为藤则并侧向位
 *   }
 *   return false;
 * </pre>
 *
 * <p>{@code aqz.updateTick/checkIfNotLegal} 在扩散 RNG 前执行；合法性裁剪后的侧位用于后续扩散。
 * {@code fast_forwarding} 由 {@link MiteFastForwarding} 传入，回补期消费 chance_in_16。
 * 支撑从原JAR注册期的solid-opaque常量投影；树叶保持独立支持。
 */
public final class MiteVineSpread {
	private MiteVineSpread() {
	}

	/** canonical {@code r.a}。 */
	public static final int[] SIDE_DX = { 0, -1, 0, 1 };
	/** canonical {@code r.b}。 */
	public static final int[] SIDE_DZ = { 1, 0, -1, 0 };
	/** canonical {@code r.e}（{@code nextInt(6)} → 侧向索引；-1 表示不上/不侧向）。 */
	public static final int[] DIRECTION_FOR_ROLL = { -1, -1, 2, 0, 1, 3 };
	/** canonical {@code arm:222-223}：搜索半径 4、邻近藤蔓上限 5。 */
	public static final int SEARCH_RADIUS = 4;
	public static final int MAX_NEIGHBOR_VINES = 5;
	/**
	 * canonical {@code arm:243}：向上蔓延的绝对高度上限 {@code par3 < 255}（R196 世界高 256）。
	 *
	 * <p>登记：端口主世界 {@code height} = 128（data/mite/dimension_type/mite_overworld.json），所以 y&gt;127
	 * 实际由维度高度挡住；但规则本身必须按 255 写死——改用维度上限 API 会在更高维度里改变语义。
	 */
	public static final int R196_MAX_Y = 255;

	/** canonical {@code arm:221}：回补期 1/16，否则 1/4（消费**全局**游标）。 */
	public static boolean shouldSpread(MiteRngTables rng, boolean fastForwarding) {
		return fastForwarding ? rng.chanceIn16[rng.nextIndex()] : rng.chanceIn4[rng.nextIndex()];
	}

	/** canonical {@code arm:318-341 getNumVines}（低 4 位；0 时按 1）。 */
	public static int numVines(int metadata) {
		int numSides = 0;

		if ((metadata & 1) == 1) {
			numSides++;
		}

		if ((metadata & 2) == 2) {
			numSides++;
		}

		if ((metadata & 4) == 4) {
			numSides++;
		}

		if ((metadata & 8) == 8) {
			numSides++;
		}

		return numSides == 0 ? 1 : numSides;
	}

	/** canonical {@code arm.d(int)}：非空气且（不透明标准立方体 或 树叶）。 */
	private static boolean isVineSupport(net.minecraft.world.level.BlockGetter level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return MiteR196PlantSupport.supportsVine(state);
	}

	/** 现代 {@code VineBlock} 属性 ↔ R196 元数据低 4 位（side0=SOUTH/1=WEST/2=NORTH/3=EAST，对应 {@code r.a}/{@code r.b}）。 */
	public static int metadataOf(BlockState state) {
		int metadata = 0;

		if (state.getValue(VineBlock.SOUTH)) {
			metadata |= 1;
		}

		if (state.getValue(VineBlock.WEST)) {
			metadata |= 2;
		}

		if (state.getValue(VineBlock.NORTH)) {
			metadata |= 4;
		}

		if (state.getValue(VineBlock.EAST)) {
			metadata |= 8;
		}

		return metadata;
	}

	/** UP represents canonical metadata zero; metadataOf deliberately ignores this carrier bit. */
	public static BlockState stateOf(int metadata) {
		return Blocks.VINE.defaultBlockState().setValue(VineBlock.UP, metadata == 0)
				.setValue(VineBlock.SOUTH, (metadata & 1) != 0).setValue(VineBlock.WEST, (metadata & 2) != 0)
				.setValue(VineBlock.NORTH, (metadata & 4) != 0).setValue(VineBlock.EAST, (metadata & 8) != 0);
	}

	/** arm.canVineStay:165-187: retain sides supported here or by the vine above. */
	public static BlockState updatedState(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) {
		int metadata = metadataOf(state);
		int surviving = metadata;
		BlockState above = level.getBlockState(pos.above());
		int aboveMetadata = above.is(Blocks.VINE) ? metadataOf(above) : 0;
		for (int side = 0; side < 4; side++) {
			int bit = 1 << side;
			if ((metadata & bit) != 0
					&& !isVineSupport(level, pos.offset(SIDE_DX[side], 0, SIDE_DZ[side]))
					&& (aboveMetadata & bit) == 0) surviving &= ~bit;
		}
		if (surviving == 0 && !isVineSupport(level, pos.above())) return Blocks.AIR.defaultBlockState();
		return stateOf(surviving);
	}

	/** canonical {@code arm.updateTick:216-311}。 */
	public static void tick(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
		// aqz.updateTick/checkIfNotLegal runs BEFORE the global chance-table cursor.
		// arm.canVineStay may trim sides without removing the block; spread uses that
		// updated metadata (arm:240), not the stale randomTick argument.
		BlockState legalState = updatedState(level, pos, state);
		if (legalState.isAir()) {
			// arm.dropBlockAsEntityItem:349-354 removes an illegal vine with no item.
			level.removeBlock(pos, false);
			return;
		}
		if (!legalState.equals(state)) {
			level.setBlock(pos, legalState, 2);
		}
		state = legalState;
		MiteRngTables rng = MiteRngTables.shared(level);

		if (!shouldSpread(rng, MiteFastForwarding.isFastForwarding(level))) {
			return;
		}

		int x = pos.getX();
		int y = pos.getY();
		int z = pos.getZ();

		// arm:226-238：9×9×3 内藤蔓计数；达到 5 个即 dense。
		boolean dense = false;
		int budget = MAX_NEIGHBOR_VINES;

		outer:
		for (int dx = -SEARCH_RADIUS; dx <= SEARCH_RADIUS; dx++) {
			for (int dz = -SEARCH_RADIUS; dz <= SEARCH_RADIUS; dz++) {
				for (int dy = -1; dy <= 1; dy++) {
					if (level.getBlockState(new BlockPos(x + dx, y + dy, z + dz)).is(Blocks.VINE)) {
						if (--budget <= 0) {
							dense = true;
							break outer;
						}
					}
				}
			}
		}

		int metadata = metadataOf(state);
		int roll = random.nextInt(6);
		int side = DIRECTION_FOR_ROLL[roll];

		// arm:243 硬上限：par3 < 255（绝对高度，不是维度上限）。
		if (roll == 1 && y < R196_MAX_Y && level.isEmptyBlock(new BlockPos(x, y + 1, z))) {
			if (dense) {
				return;
			}

			int newMetadata = random.nextInt(16) & metadata;

			if (newMetadata > 0) {
				for (int i = 0; i <= 3; i++) {
					if (!isVineSupport(level, new BlockPos(x + SIDE_DX[i], y + 1, z + SIDE_DZ[i]))) {
						newMetadata &= ~(1 << i);
					}
				}

				if (newMetadata > 0) {
					level.setBlock(new BlockPos(x, y + 1, z), stateOf(newMetadata), 2);
				}
			}
		} else if (roll >= 2 && roll <= 5 && (metadata & 1 << side) == 0) {
			if (dense) {
				return;
			}

			BlockPos sidePos = new BlockPos(x + SIDE_DX[side], y, z + SIDE_DZ[side]);
			BlockState sideState = level.getBlockState(sidePos);

			if (!sideState.isAir()) {
				if (MiteR196PlantSupport.solidOpaque(sideState)) {
					level.setBlock(pos, stateOf(metadata | 1 << side), 2);
				}
			} else {
				int clockwise = side + 1 & 3;
				int counterClockwise = side + 3 & 3;
				BlockPos cwPos = new BlockPos(x + SIDE_DX[side] + SIDE_DX[clockwise], y,
						z + SIDE_DZ[side] + SIDE_DZ[clockwise]);
				BlockPos ccwPos = new BlockPos(x + SIDE_DX[side] + SIDE_DX[counterClockwise], y,
						z + SIDE_DZ[side] + SIDE_DZ[counterClockwise]);
				BlockPos cwSupport = new BlockPos(x + SIDE_DX[clockwise], y, z + SIDE_DZ[clockwise]);
				BlockPos ccwSupport = new BlockPos(x + SIDE_DX[counterClockwise], y, z + SIDE_DZ[counterClockwise]);

				if ((metadata & 1 << clockwise) != 0 && isVineSupport(level, cwPos)) {
					level.setBlock(sidePos, stateOf(1 << clockwise), 2);
				} else if ((metadata & 1 << counterClockwise) != 0 && isVineSupport(level, ccwPos)) {
					level.setBlock(sidePos, stateOf(1 << counterClockwise), 2);
				} else if ((metadata & 1 << clockwise) != 0 && level.isEmptyBlock(cwPos)
						&& isVineSupport(level, cwSupport)) {
					level.setBlock(cwPos, stateOf(1 << (side + 2 & 3)), 2);
				} else if ((metadata & 1 << counterClockwise) != 0 && level.isEmptyBlock(ccwPos)
						&& isVineSupport(level, ccwSupport)) {
					level.setBlock(ccwPos, stateOf(1 << (side + 2 & 3)), 2);
				} else if (isVineSupport(level, new BlockPos(x + SIDE_DX[side], y + 1, z + SIDE_DZ[side]))) {
					level.setBlock(sidePos, stateOf(0), 2);
				}
			}
		} else if (y > 1) {
			BlockPos below = new BlockPos(x, y - 1, z);
			BlockState belowState = level.getBlockState(below);

			if (belowState.isAir()) {
				// arm:294：**坐标哈希**索引的全局表（不消费游标）。
				if (!rng.chanceIn4[(x * 25498 + y * 544685 + z * 8567567) & 32767]
						|| !level.getBlockState(new BlockPos(x, y + 1, z)).is(Blocks.VINE)) {
					int newMetadata = random.nextInt(16) & metadata;

					if (newMetadata > 0) {
						level.setBlock(below, stateOf(newMetadata), 2);
					}
				}
			} else if (belowState.is(Blocks.VINE)) {
				int newMetadata = random.nextInt(16) & metadata;
				int belowMetadata = metadataOf(belowState);

				if (belowMetadata != (belowMetadata | newMetadata)) {
					level.setBlock(below, stateOf(belowMetadata | newMetadata), 2);
				}
			}
		}
	}
}
