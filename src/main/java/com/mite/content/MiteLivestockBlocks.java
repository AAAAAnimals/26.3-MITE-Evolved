package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196 {@code EntityLivestock} 的食物/饮水/拥挤世界查询（{@code isFoodSource:297-300}、
 * {@code isNearFood:156-174}、{@code isNearWaterSource:176-194}、{@code isWaterSource:306-311}、
 * {@code isCrowded:196-207}）。集中于此，供 wellness 更新与家畜 AI 目标（{@code EntityAISeekFoodIfHungry}/
 * {@code EntityAISeekWaterIfThirsty} 等）共用同一判定，避免多处漂移。
 */
public final class MiteLivestockBlocks {
	private MiteLivestockBlocks() {
	}

	/**
	 * R196 {@code isFoodSource}（动态分派）：基类 {@code EntityLivestock:297-300} = {@code aqz.z}(草方块) | {@code aqz.ac}(高草)；
	 * {@code rr}(牛) 覆写（{@code rr:123-126}）= {@code aqz.ac}(高草) | {@code aqz.ai}(蒲公英，id37)，不含草方块；{@code rw}(蘑菇牛) 继承。
	 * 现代两牛类为兄弟（{@code Cow}/{@code MushroomCow} 均 extends {@code AbstractCow}），分别判类型。
	 */
	public static boolean isFoodSource(Animal self, BlockState state) {
		if (self instanceof Cow || self instanceof MushroomCow) {
			return state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN)
					|| state.is(MiteBlocks.flower("dandelion")); // R196 rr:123-126 = aqz.ac | aqz.ai（蒲公英）
		}

		return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN);
	}

	/** R196 {@code getFoodBlockIDs():302-304} = {@code {aqz.z.cF, aqz.ac.cF}}（草方块、高草）——供 {code getNearestBlockCandidates} 搜索。 */
	public static Block[] foodBlocks(Animal self) {
		if (self instanceof Cow || self instanceof MushroomCow) {
			return new Block[] { Blocks.SHORT_GRASS, Blocks.FERN, MiteBlocks.flower("dandelion") };
		}
		return new Block[] { Blocks.GRASS_BLOCK, Blocks.SHORT_GRASS, Blocks.FERN };
	}

	/** R196 {@code getWaterBlockIDs():313-315} = {@code {aqz.G, aqz.F, aqz.aX, aqz.aZ, aqz.bL}}（水、雪、雪块、炼药锅）。 */
	public static Block[] waterBlocks() {
		return new Block[] { Blocks.WATER, Blocks.SNOW, Blocks.SNOW_BLOCK, Blocks.WATER_CAULDRON };
	}

	/** R196 {@code isNearFood():144-150} → 以实体方块坐标为中心。 */
	public static boolean isNearFood(Animal self, float chanceOfDestroyingFood) {
		return isNearFoodAt(self, self.blockPosition(), chanceOfDestroyingFood);
	}

	/** R196 {@code isNearFood(x,y,z,chance):156-174}：扫描 {@code dx,dz∈[-1,1]、dy∈[-1,floor(P)]}。 */
	public static boolean isNearFoodAt(Animal self, BlockPos origin, float chanceOfDestroyingFood) {
		int height = Mth.floor(self.getBbHeight());

		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= height; dy++) {
				for (int dz = -1; dz <= 1; dz++) {
					BlockPos pos = origin.offset(dx, dy, dz);
					if (isFoodSource(self, self.level().getBlockState(pos))) {
						if (chanceOfDestroyingFood > 0.0F
								&& self.getRandom().nextFloat() < chanceOfDestroyingFood) {
							self.level().destroyBlock(pos, false);
						}
						return true;
					}
				}
			}
		}

		return false;
	}

	/** R196 {@code isNearWaterSource():176-178} → 以实体方块坐标为中心。 */
	public static boolean isNearWater(Animal self) {
		return isNearWaterAt(self, self.blockPosition());
	}

	/** R196 {@code isNearWaterSource(x,y,z):180-194}。 */
	public static boolean isNearWaterAt(Animal self, BlockPos origin) {
		int height = Mth.floor(self.getBbHeight());

		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= height; dy++) {
				for (int dz = -1; dz <= 1; dz++) {
					BlockPos pos = origin.offset(dx, dy, dz);
					if (isWaterSource(self, pos) && !isFlatSolidBottom(self, pos.above())) {
						return true;
					}
				}
			}
		}

		return false;
	}

	/** R196 {@code isWaterSource:306-311}：水/雪/雪块恒真；炼药锅需装水（metadata>0，现代 {@code WATER_CAULDRON}）且 {@code y+1 < 眼高}。 */
	public static boolean isWaterSource(Animal self, BlockPos pos) {
		BlockState state = self.level().getBlockState(pos);

		if (state.is(Blocks.WATER) || state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK)) {
			return true;
		}

		return state.is(Blocks.WATER_CAULDRON) && pos.getY() + 1 < self.getEyeY();
	}

	/** R196 abw.isBlockFaceFlatAndSolid(x,y,z,BOTTOM). */
	public static boolean isFlatSolidBottom(Animal self, BlockPos pos) {
		return MiteR196BlockFaces.isBottomFlatAndSolid(self.level().getBlockState(pos));
	}

	/**
	 * R196 {@code isCrowded:196-198}：{@code !isOutdoors() || 附近 og(≈Mob) 包围盒(2.0,0.5,2.0) 内数量 > 2}。
	 */
	public static boolean isCrowded(Animal self) {
		if (!MiteOutdoors.isOutdoors(self.level(), self.blockPosition())) { // F4-09: abw.isOutdoors flood check
			return true;
		}

		return mite$countMobs(self.level(), self.getBoundingBox().inflate(2.0, 0.5, 2.0), 3) > 2;
	}

	/** R196 {@code isCrowded(x,y,z):200-207} 位置版：室外且该点 (2.0,0.5,2.0) 盒内 Mob 数 > 2。 */
	public static boolean isCrowded(Animal self, int x, int y, int z) {
		if (!isOutdoors(self.level(), x, y, z)) {
			return true;
		}

		net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(
				x - 2.0, (double) y - 0.5, z - 2.0, x + 2.0, (double) y + 0.5, z + 2.0);
		return mite$countMobs(self.level(), box, 3) > 2;
	}

	/** OPT-18: same query as getEntitiesOfClass(Mob, box), but stops after {@code limit} hits. */
	static int mite$countMobs(net.minecraft.world.level.Level level, net.minecraft.world.phys.AABB box, int limit) {
		java.util.List<net.minecraft.world.entity.Mob> out = new java.util.ArrayList<>(limit);
		level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.Mob.class),
				box, net.minecraft.world.entity.EntitySelector.NO_SPECTATORS, out, limit);
		return out.size();
	}

	/** R196 {@code abw.isOutdoors(x,y,z)} 近似：该点正上方无遮挡（可露天）。 */
	private static boolean isOutdoors(Level level, int x, int y, int z) {
		return MiteOutdoors.isOutdoors(level, new BlockPos(x, y, z)); // F4-09
	}

	/**
	 * R196 {@code abw.getNearestBlockCandidates:823-948}：以 {@code (origin_x,y,z)} 为中心、
	 * 宽 {@code horizontal_radius*2+1} 的**方形螺旋**逐列扫描，每列扫 {@code [y-vertical_radius, y+vertical_radius]}
	 * 的全部高度，收集中命中 {@code block_ids} 的坐标（按螺旋到达顺序，列内由低到高），最多 {@code max_candidates} 个。
	 * 返回候选数量；距离写入 {@code candidate_distance_sq}。顺序与 R196 逐字一致（影响后续取首个可寻路候选）。
	 */
	public static int nearestBlockCandidates(Level level, float originX, float originY, float originZ,
			int horizontalRadius, int verticalRadius, int maxCandidates, Block[] blockIds,
			int[] candidateX, int[] candidateY, int[] candidateZ, double[] candidateDistanceSq) {
		int x = Mth.floor((double) originX);
		int y = Mth.floor((double) originY);
		int z = Mth.floor((double) originZ);
		originX -= 0.5F;
		originY -= 0.5F;
		originZ -= 0.5F;
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		int width = horizontalRadius * 2 + 1;
		int run = 1;
		int minY = y - verticalRadius;
		int maxY = y + verticalRadius;
		int next = 0;

		for (int colY = minY; colY <= maxY; colY++) {
			if (matches(level, cursor, x, colY, z, blockIds)) {
				candidateX[next] = x;
				candidateY[next] = colY;
				candidateZ[next] = z;
				candidateDistanceSq[next] = distSq(x - originX, colY - originY, z - originZ);
				if (++next == maxCandidates) {
					return maxCandidates;
				}
			}
		}

		while (run < width) {
			for (int i = 1; i <= run; i++) {
				x++;
				next = scanColumn(level, cursor, x, z, minY, maxY, blockIds, originX, originY, originZ,
						candidateX, candidateY, candidateZ, candidateDistanceSq, next, maxCandidates);
				if (next == maxCandidates) return maxCandidates;
			}
			for (int i = 1; i <= run; i++) {
				z++;
				next = scanColumn(level, cursor, x, z, minY, maxY, blockIds, originX, originY, originZ,
						candidateX, candidateY, candidateZ, candidateDistanceSq, next, maxCandidates);
				if (next == maxCandidates) return maxCandidates;
			}

			run++;

			for (int i = 1; i <= run; i++) {
				x--;
				next = scanColumn(level, cursor, x, z, minY, maxY, blockIds, originX, originY, originZ,
						candidateX, candidateY, candidateZ, candidateDistanceSq, next, maxCandidates);
				if (next == maxCandidates) return maxCandidates;
			}
			for (int i = 1; i <= run; i++) {
				z--;
				next = scanColumn(level, cursor, x, z, minY, maxY, blockIds, originX, originY, originZ,
						candidateX, candidateY, candidateZ, candidateDistanceSq, next, maxCandidates);
				if (next == maxCandidates) return maxCandidates;
			}

			run++;
		}

		for (int i = 1; i < run; i++) {
			x++;
			next = scanColumn(level, cursor, x, z, minY, maxY, blockIds, originX, originY, originZ,
					candidateX, candidateY, candidateZ, candidateDistanceSq, next, maxCandidates);
			if (next == maxCandidates) return maxCandidates;
		}

		return next;
	}

	private static int scanColumn(Level level, BlockPos.MutableBlockPos cursor, int x, int z, int minY, int maxY, Block[] blockIds,
			float originX, float originY, float originZ, int[] candidateX, int[] candidateY, int[] candidateZ,
			double[] candidateDistanceSq, int next, int maxCandidates) {
		for (int colY = minY; colY <= maxY; colY++) {
			if (matches(level, cursor, x, colY, z, blockIds)) {
				candidateX[next] = x;
				candidateY[next] = colY;
				candidateZ[next] = z;
				candidateDistanceSq[next] = distSq(x - originX, colY - originY, z - originZ);
				if (++next == maxCandidates) {
					return next;
				}
			}
		}
		return next;
	}

	private static boolean matches(Level level, BlockPos.MutableBlockPos cursor, int x, int y, int z, Block[] blockIds) {
		if (y < level.getMinY() || y >= level.getMaxY()) {
			return false;
		}

		BlockState state = level.getBlockState(cursor.set(x, y, z));
		for (Block block : blockIds) {
			if (state.is(block)) {
				return true;
			}
		}
		return false;
	}

	private static double distSq(float dx, float dy, float dz) {
		return (double) dx * dx + (double) dy * dy + (double) dz * dz;
	}
}
