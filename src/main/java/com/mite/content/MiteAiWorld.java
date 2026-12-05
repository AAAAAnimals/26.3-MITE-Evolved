package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * R196 家畜 AI 依赖的世界/实体查询的现代等价：
 * {@code abw.isAirOrPassableBlock:5537-5555}、{@code abw.occupiedByLivingEntity:4441-4444}、
 * {@code abw.isInRain:5308-5315}、{@code of.breathesAir:148-150}/{@code aA:144-146}、{@code nn.H:1368-1370}。
 */
public final class MiteAiWorld {
	private MiteAiWorld() {
	}

	/**
	 * R196 {@code abw.isAirOrPassableBlock(x,y,z,include_liquid):5537-5555}：
	 * 越界(y&lt;0 或 y&gt;255) 视为真；空气真；{@code !include_liquid && isLiquid()} → 假；否则 {@code !isSolid}。
	 *
	 * <p><b>适配（工单 B01 已收口）</b>：R196 {@code aqz.isSolid}（静态每方块标志，**默认 true**）统一映射
	 * {@link MiteBlockSolidity#isSolid}（canonical 22 处覆写 + 继承传播的显式表；柵栏门/雪层按状态判定）。
	 * <b>禁止</b>回退现代 {@code isCollisionShapeFullBlock} 或 {@code BlockState.isSolid()}。
	 */
	public static boolean isAirOrPassableBlock(Level level, int x, int y, int z, boolean includeLiquid) {
		if (y < level.getMinY() || y >= level.getMaxY()) {
			return true;
		}

		BlockPos pos = new BlockPos(x, y, z);
		BlockState state = level.getBlockState(pos);
		if (state.isAir()) {
			return true;
		}
		if (!includeLiquid && !state.getFluidState().isEmpty()) {
			return false;
		}
		return !MiteBlockSolidity.isSolid(state);
	}

	/** R196 {@code occupiedByLivingEntity:4441-4444}（对 {@code og}=Mob 的单位立方体查询非空）。 */
	public static boolean occupiedByLivingEntity(Level level, int x, int y, int z) {
		return MiteLivestockBlocks.mite$countMobs(level, new AABB(x, y, z, x + 1.0, y + 1.0, z + 1.0), 1) > 0; // OPT-19
	}

	/** abw:5308-5314,6523-6524: rain strength, biome, sky and precipitation-height gates. */
	public static boolean isInRain(Level level, int x, int y, int z) {
		if (!(level.getRainLevel(1.0F) > 0.2)) return false;
		BlockPos pos = new BlockPos(x, y, z);
		MiteBiomeCatalog.Entry biome = MiteBiomeCatalog.find(MiteAgricultureClimate.biomeId(level, pos));
		if (biome == null) return false;
		if ((biome.rainfall == 0.0F && !MiteMoon.isBloodMoon(level.getOverworldClockTime(), false))
				|| biome.temperature <= 0.15F) return false;
		return canSeeSky(level, pos) && precipitationHeight(level, x, z) <= y;
	}

	/** adr:1551-1589,1592-1594; MITEConstant:73-74 selects this algorithm.
	 * The empty placeholder returns 0. Real all-air columns return -1, and y=0 is never inspected.
	 */
	public static int precipitationHeight(Level level, int x, int z) {
		if (level.getChunkAt(new BlockPos(x, 0, z)) instanceof net.minecraft.world.level.chunk.EmptyLevelChunk) return 0;
		return precipitationHeightScan(level, x, z);
	}

	/** Same query for a {@link LevelReader} (worldgen regions must not be forced to load chunks).
	 * Canonical {@code abw.d(cx,cz):1042-1048} resolves through the chunk provider, so a column whose
	 * chunk does not exist yet answers exactly like the empty placeholder: 0.
	 */
	public static int precipitationHeight(net.minecraft.world.level.LevelReader level, int x, int z) {
		if (!MiteChunkReadiness.ready(level, x, z)) return 0;
		return precipitationHeightScan(level, x, z);
	}

	private static int precipitationHeightScan(net.minecraft.world.level.LevelReader level, int x, int z) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, 255, z);
		net.minecraft.world.level.chunk.ChunkAccess chunk =
				level instanceof MiteUnderworldPopulationRegion ? null : level.getChunk(x >> 4, z >> 4);
		if (chunk != null) {
			// Identical result: air never blocks precipitation, so all-air sections are skipped wholesale.
			net.minecraft.world.level.chunk.LevelChunkSection[] sections = chunk.getSections();
			for (int y = 255; y > 0; ) {
				int index = chunk.getSectionIndex(y);
				if (index >= 0 && index < sections.length && sections[index].hasOnlyAir()) {
					y = (net.minecraft.core.SectionPos.blockToSectionCoord(y) << 4) - 1;
					continue;
				}
				if (blocksPrecipitation(chunk.getBlockState(pos.setY(y)))) return y + 1;
				y--;
			}
			return -1;
		}
		for (int y = 255; y > 0; y--) {
			pos.setY(y);
			if (blocksPrecipitation(level.getBlockState(pos))) return y + 1;
		}
		return -1;
	}

	/** canonical {@code abw.f(x,z):1418-1429} = {@code adr.b(x&15,z&15):415-417}, the per-column height map
	 * filled by {@code adr.calcHeightMapValue:437-448}: highest y with {@code aqz.u[id] > 0}, +1, else 0.
	 * Outside the R196 block domain or before that chunk's terrain exists it answers 0
	 * ({@code abw.f:1419-1422}); the vertical domain is R196's fixed {@code 0..255}
	 * ({@code abw.isWithinBlockBounds:6274-6276}), not the host dimension height.
	 */
	public static int surfaceHeight(net.minecraft.world.level.LevelReader level, int x, int z) {
		if (!isWithinBlockDomain(level, x, z)) return 0;
		if (!MiteChunkReadiness.ready(level, x, z)) return 0;
		int top = Math.min(255, level.getMaxY());
		int bottom = Math.max(0, level.getMinY());
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, top, z);
		net.minecraft.world.level.chunk.ChunkAccess chunk =
				level instanceof MiteUnderworldPopulationRegion ? null : level.getChunk(x >> 4, z >> 4);
		if (chunk != null) {
			// Same answer as the per-block scan below (getBlockState of a loaded chunk = its section
			// state); all-air sections hold no block with opacity > 0 and are skipped wholesale.
			net.minecraft.world.level.chunk.LevelChunkSection[] sections = chunk.getSections();
			for (int y = top; y >= bottom; ) {
				int index = chunk.getSectionIndex(y);
				if (index >= 0 && index < sections.length && sections[index].hasOnlyAir()) {
					y = (net.minecraft.core.SectionPos.blockToSectionCoord(y) << 4) - 1;
					continue;
				}
				if (MiteBlockProperties.lightOpacity(chunk.getBlockState(pos.setY(y))) > 0) return y + 1;
				y--;
			}
			return 0;
		}
		for (int y = top; y >= bottom; y--) {
			if (MiteBlockProperties.lightOpacity(level.getBlockState(pos.setY(y))) > 0) return y + 1;
		}
		return 0;
	}

	/** canonical {@code abw.isWithinBlockDomain:6270-6272}; radius = {@code 524288 / (nether ? 8 : 1)}
	 * ({@code aei:43}), i.e. {@code [-524288, 524287]} overworld/end and {@code [-65536, 65535]} nether.
	 */
	public static boolean isWithinBlockDomain(net.minecraft.world.level.LevelReader level, int x, int z) {
		int radius = level instanceof Level world && world.dimension().equals(Level.NETHER) ? 65536 : 524288;
		return x >= -radius && x <= radius - 1 && z >= -radius && z <= radius - 1;
	}

	/** aqz:2196-2198 plus every explicit blocksPrecipitation override.
	 * MiteBlockSolidity carries the canonical isSolid overrides; the additional exclusions here are
	 * the isStandardFormCube=false families which are solid but have no precipitation override.
	 * No modern collision/heightmap geometry participates in this registered-block predicate.
	 */
	public static boolean blocksPrecipitation(BlockState state) {
		if (state.isAir()) return false;
		var block = state.getBlock();
		if (state.liquid()
				|| block instanceof net.minecraft.world.level.block.BasePressurePlateBlock
				|| block instanceof net.minecraft.world.level.block.CarpetBlock
				|| block instanceof net.minecraft.world.level.block.LilyPadBlock
				|| block instanceof net.minecraft.world.level.block.EndPortalBlock
				|| block instanceof net.minecraft.world.level.block.SnowLayerBlock) return true;
		if (block instanceof net.minecraft.world.level.block.CakeBlock) {
			return state.getValue(net.minecraft.world.level.block.CakeBlock.BITES) == 0;
		}
		if (block instanceof net.minecraft.world.level.block.TrapDoorBlock) {
			return !state.getValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN);
		}
		if (block instanceof net.minecraft.world.level.block.BrewingStandBlock
				|| block instanceof net.minecraft.world.level.block.CocoaBlock
				|| block instanceof net.minecraft.world.level.block.FlowerPotBlock
				|| block instanceof net.minecraft.world.level.block.DoorBlock
				|| block instanceof net.minecraft.world.level.block.FenceBlock
				|| block instanceof net.minecraft.world.level.block.FenceGateBlock
				|| block instanceof net.minecraft.world.level.block.IronBarsBlock
				|| block instanceof net.minecraft.world.level.block.WallBlock
				|| block instanceof net.minecraft.world.level.block.LadderBlock
				|| block instanceof net.minecraft.world.level.block.SignBlock
				|| block instanceof net.minecraft.world.level.block.AbstractSkullBlock
				|| block instanceof net.minecraft.world.level.block.piston.PistonHeadBlock
				|| block instanceof net.minecraft.world.level.block.SpawnerBlock) return false;
		return MiteBlockSolidity.isSolid(state);
	}

	/** abw.l:1350-1351, adr.d:1313-1315: placeholder chunks are never sky-visible;
	 * for real chunks compare against the height above the highest light-blocking block.
	 * Uses the port's existing opacity mapping, rather than the light-engine SKY >= 15 query.
	 */
	public static boolean canSeeSky(Level level, BlockPos pos) {
		if (level.getChunkAt(pos) instanceof net.minecraft.world.level.chunk.EmptyLevelChunk) return false;
		int height = 0;
		for (int y = 255; y >= 0; y--) {
			if (MiteBlockProperties.lightOpacity(level.getBlockState(new BlockPos(pos.getX(), y, pos.getZ()))) > 0) {
				height = y + 1;
				break;
			}
		}
		return pos.getY() >= height;
	}

	/** R196 {@code of.breathesAir:148-150} = {@code aY() != oj.b}（非水生生物类型）；{@code EntityCubic:451-454} 覆写为 false。 */
	public static boolean breathesAir(Mob mob) {
		return !isAquatic(mob) && !(mob instanceof MiteGelatinousCube);
	}

	/** R196 {@code of.aA():144-146}（水生生物如 {@code se} 覆写为真）。 */
	public static boolean isAquatic(Mob mob) {
		MobCategory category = mob.getType().getCategory();
		return category == MobCategory.WATER_CREATURE || category == MobCategory.WATER_AMBIENT;
	}

	/** R196 {@code abw.getDistanceSqFromDeltas} = {@code dx²+dy²+dz²}。 */
	public static double distSq(int dx, int dy, int dz) {
		return (double) dx * dx + (double) dy * dy + (double) dz * dz;
	}

	/** 同上，double 版（R196 {@code getDistanceSqToNearestPredator} 用坐标差为 double）。 */
	public static double distSq(double dx, double dy, double dz) {
		return dx * dx + dy * dy + dz * dz;
	}

	/**
	 * canonical {@code og.getReach:1602-1609}（{@code bf()} 为真时）：
	 * {@code return 1.5F + this.getHeldItemReachBonus() * 0.6F;} —— **float 运算**（先乘后加），故返回 float。
	 *
	 * <p>消费方：{@code og.isTargetWithinStrikingDistance:1657-1659} 的 **else 支**
	 * （只有 {@code this instanceof rp} = EntityAnimal 才走"宽度×1.75"支；掘地 owner 不是 {@code rp}）。
	 */
	/**
	 * canonical {@code sd.getReach:243-245}：铁傀儡 {@code return super.getReach() + 0.5F;}
	 * ⇒ 生物侧射程对铁傀儡额外 +0.5（它走 else 支的**距离**比较，平方门不适用）。
	 */
	public static float strikeReach(Mob self, float reachBonus) {
		float base = 1.5F + reachBonus * 0.6F;

		if (self instanceof net.minecraft.world.entity.animal.golem.IronGolem) {
			base += 0.5F;
		}

		return base;
	}
	public static float strikeReach(float reachBonus) {
		return 1.5F + reachBonus * 0.6F;
	}

	// ---------------------------------------------------------------------------------------------
	// O-237 第一步：canonical {@code abw} 的两个螺旋扫描原语（**本步不接线，行为零变化**）。
	// 消费方（下一步）：{@code EntityAIAvoidFire}（`EntityAIAvoidFire.java:1-100`）。
	// ---------------------------------------------------------------------------------------------

	/** canonical {@code abw.blockTypeIsNearTo:440-442}：double 起点先 {@code ls.c}（floor）转整数。 */
	public static boolean blockTypeIsNearTo(Level level, net.minecraft.world.level.block.Block block,
			double originX, double originY, double originZ, int horizontalRadius, int verticalRadius) {
		return blockTypeIsNearTo(level, block, net.minecraft.util.Mth.floor(originX),
				net.minecraft.util.Mth.floor(originY), net.minecraft.util.Mth.floor(originZ),
				horizontalRadius, verticalRadius);
	}

	/**
	 * canonical {@code abw.blockTypeIsNearTo:444-516}：以 {@code (origin)} 为心的**方形螺旋**，
	 * 每步扫整列 {@code [y-vr, y+vr]}，命中即真。
	 *
	 * <p>螺旋形状（逐字照抄，**顺序即语义**）：
	 * 中心列 → 右 `run` → 上 `run` → `run++` → 左 `run` → 下 `run` → `run++`，
	 * 直到 `run >= width`；**收尾**是 `for (i = 1; i < run; i++) x++` 的最后一跳右行
	 * （canonical `:505-513`，注意是 **`<`**，正好补满方阵的最后一行）。
	 */
	public static boolean blockTypeIsNearTo(Level level, net.minecraft.world.level.block.Block block,
			int originX, int originY, int originZ, int horizontalRadius, int verticalRadius) {
		int x = originX;
		int y = originY;
		int z = originZ;
		int width = horizontalRadius * 2 + 1;
		int run = 1;
		int minY = y - verticalRadius;
		int maxY = y + verticalRadius;

		for (int colY = minY; colY <= maxY; colY++) {
			if (blockAt(level, x, colY, z) == block) {
				return true;
			}
		}

		while (run < width) {
			for (int i = 1; i <= run; i++) {
				x++;

				for (int colY = minY; colY <= maxY; colY++) {
					if (blockAt(level, x, colY, z) == block) {
						return true;
					}
				}
			}

			for (int i = 1; i <= run; i++) {
				z++;

				for (int colY = minY; colY <= maxY; colY++) {
					if (blockAt(level, x, colY, z) == block) {
						return true;
					}
				}
			}

			run++;

			for (int i = 1; i <= run; i++) {
				x--;

				for (int colY = minY; colY <= maxY; colY++) {
					if (blockAt(level, x, colY, z) == block) {
						return true;
					}
				}
			}

			for (int i = 1; i <= run; i++) {
				z--;

				for (int colY = minY; colY <= maxY; colY++) {
					if (blockAt(level, x, colY, z) == block) {
						return true;
					}
				}
			}

			run++;
		}

		for (int i = 1; i < run; i++) {
			x++;

			for (int colY = minY; colY <= maxY; colY++) {
				if (blockAt(level, x, colY, z) == block) {
					return true;
				}
			}
		}

		return false;
	}

	/**
	 * canonical {@code abw.getNearestBlockCandidates:795-948}（double 入口转 float）。
	 *
	 * <p>按**螺旋到达顺序**（列内由低到高）收集命中，最多 {@code maxCandidates} 个，返回数量；
	 * 距离写 {@code candidateDistanceSq}。canonical 的"Nearest"只是命名，**不做排序**。
	 */
	public static int nearestBlockCandidates(Level level, double originX, double originY, double originZ,
			int horizontalRadius, int verticalRadius, int maxCandidates, net.minecraft.world.level.block.Block[] blockIds,
			int[] candidateX, int[] candidateY, int[] candidateZ, double[] candidateDistanceSq) {
		return nearestBlockCandidates(level, (float) originX, (float) originY, (float) originZ,
				horizontalRadius, verticalRadius, maxCandidates, blockIds,
				candidateX, candidateY, candidateZ, candidateDistanceSq);
	}

	/**
	 * canonical {@code abw.getNearestBlockCandidates:823-948}。
	 *
	 * <p>要点：起点先 {@code ls.c((double) origin)} 取整，然后 **origin 三个分量 `-= 0.5F`（float）**；
	 * 距离用 {@code getDistanceSqFromDeltas(float,float,float)} = **float 乘加**（`:428-430`），
	 * 不是 double —— 这会改变最后几位的数值，必须照抄。
	 */
	public static int nearestBlockCandidates(Level level, float originX, float originY, float originZ,
			int horizontalRadius, int verticalRadius, int maxCandidates, net.minecraft.world.level.block.Block[] blockIds,
			int[] candidateX, int[] candidateY, int[] candidateZ, double[] candidateDistanceSq) {
		int x = net.minecraft.util.Mth.floor((double) originX);
		int y = net.minecraft.util.Mth.floor((double) originY);
		int z = net.minecraft.util.Mth.floor((double) originZ);
		originX -= 0.5F;
		originY -= 0.5F;
		originZ -= 0.5F;
		int width = horizontalRadius * 2 + 1;
		int run = 1;
		int minY = y - verticalRadius;
		int maxY = y + verticalRadius;
		int next = 0;

		for (int colY = minY; colY <= maxY; colY++) {
			if (isBlockIn(level, x, colY, z, blockIds)) {
				candidateX[next] = x;
				candidateY[next] = colY;
				candidateZ[next] = z;
				candidateDistanceSq[next] = distSqFromDeltasFloat(x - originX, colY - originY, z - originZ);

				if (++next == maxCandidates) {
					return maxCandidates;
				}
			}
		}

		while (run < width) {
			for (int i = 1; i <= run; i++) {
				x++;
				next = collectColumn(level, x, z, minY, maxY, blockIds, originX, originY, originZ,
						candidateX, candidateY, candidateZ, candidateDistanceSq, next, maxCandidates);

				if (next == maxCandidates) {
					return maxCandidates;
				}
			}

			for (int i = 1; i <= run; i++) {
				z++;
				next = collectColumn(level, x, z, minY, maxY, blockIds, originX, originY, originZ,
						candidateX, candidateY, candidateZ, candidateDistanceSq, next, maxCandidates);

				if (next == maxCandidates) {
					return maxCandidates;
				}
			}

			run++;

			for (int i = 1; i <= run; i++) {
				x--;
				next = collectColumn(level, x, z, minY, maxY, blockIds, originX, originY, originZ,
						candidateX, candidateY, candidateZ, candidateDistanceSq, next, maxCandidates);

				if (next == maxCandidates) {
					return maxCandidates;
				}
			}

			for (int i = 1; i <= run; i++) {
				z--;
				next = collectColumn(level, x, z, minY, maxY, blockIds, originX, originY, originZ,
						candidateX, candidateY, candidateZ, candidateDistanceSq, next, maxCandidates);

				if (next == maxCandidates) {
					return maxCandidates;
				}
			}

			run++;
		}

		for (int i = 1; i < run; i++) {
			x++;
			next = collectColumn(level, x, z, minY, maxY, blockIds, originX, originY, originZ,
					candidateX, candidateY, candidateZ, candidateDistanceSq, next, maxCandidates);

			if (next == maxCandidates) {
				return maxCandidates;
			}
		}

		return next;
	}

	private static int collectColumn(Level level, int x, int z, int minY, int maxY,
			net.minecraft.world.level.block.Block[] blockIds, float originX, float originY, float originZ,
			int[] candidateX, int[] candidateY, int[] candidateZ, double[] candidateDistanceSq,
			int next, int maxCandidates) {
		for (int colY = minY; colY <= maxY; colY++) {
			if (isBlockIn(level, x, colY, z, blockIds)) {
				candidateX[next] = x;
				candidateY[next] = colY;
				candidateZ[next] = z;
				candidateDistanceSq[next] = distSqFromDeltasFloat(x - originX, colY - originY, z - originZ);

				if (++next == maxCandidates) {
					return next;
				}
			}
		}

		return next;
	}

	/**
	 * canonical {@code abw.getDistanceSqFromDeltas(float,float,float):428-430}：
	 * {@code return dx * dx + dy * dy + dz * dz;} —— **float 乘加**，返回值拓宽为 double。
	 */
	/**
	 * canonical {@code abw.getDistanceSqFromDeltas(float,float,float):428-430}：
	 * {@code return dx * dx + dy * dy + dz * dz;} —— **float 乘加**，返回值拓宽为 double。
	 * 供整数差值调用（{@code int → float} 是 Java 重载里最具体的那一支，与 canonical 同一支）。
	 */
	public static double distSqFromDeltasFloat(int dx, int dy, int dz) {
		float fx = (float) dx;
		float fy = (float) dy;
		float fz = (float) dz;
		return fx * fx + fy * fy + fz * fz;
	}

	// ---------------------------------------------------------------------------------------------
	// O-283 第 1 块：生物侧触及（canonical og:1644-1664 的两支 + og:1629-1642 的打击线）。
	// ---------------------------------------------------------------------------------------------

	/**
	 * canonical {@code og.isTargetWithinStrikingDistance:1644-1660}：
	 * <ul>
	 *   <li>{@code this instanceof rp}（≈ 现代 {@code Animal}）⇒
	 *       {@code distSq(pos, target.x, target.bbox.minY, target.z) <= (O*1.75F)² + target.O + bonus}；
	 *   </li>
	 *   <li>否则 ⇒ {@code f(...) = sqrt(distSq) <= getReach() = 1.5F + bonus * 0.6F}（{@link #strikeReach}）。</li>
	 * </ul>
	 */
	public static boolean isTargetWithinStrikingDistance(Mob self, net.minecraft.world.entity.LivingEntity target) {
		net.minecraft.world.item.ItemStack held = self.getMainHandItem();
		float bonus = held.isEmpty() ? 0.0F : reachBonus(held);

		if (self instanceof net.minecraft.world.entity.animal.Animal) {
			float reach = self.getBbWidth() * 1.75F;
			double limit = (double) (reach * reach) + (double) target.getBbWidth() + (double) bonus;
			double distanceSq = self.distanceToSqr(target.getX(), target.getBoundingBox().minY, target.getZ());
			return distanceSq <= limit;
		}

		double distanceSq = self.distanceToSqr(target.getX(), target.getBoundingBox().minY, target.getZ());
		return Math.sqrt(distanceSq) <= (double) strikeReach(self, bonus);
	}

	/**
	 * canonical {@code og.hasLineOfStrike(nn):1629-1642}：攻击点（{@code getMeleeAttackPoints}，1 点）×
	 * 目标点（{@code getTargetPoints}，3 点 0.50/0.90/0.10），任一条**物理触及**射线无遮挡即为真。
	 */
	public static boolean hasLineOfStrike(Mob self, net.minecraft.world.entity.LivingEntity target) {
		net.minecraft.world.phys.Vec3 attackPoint = meleeAttackPoint(self);

		for (net.minecraft.world.phys.Vec3 point : targetPoints(target)) {
			if (com.mite.content.MiteRaycast.forPhysicalReach(self.level(), attackPoint, point) == null) {
				return true;
			}
		}

		return false;
	}

	/** canonical {@code og.hasLineOfStrikeAndTargetIsWithinStrikingDistance:1662-1664}。 */
	public static boolean hasLineOfStrikeAndTargetIsWithinStrikingDistance(Mob self,
			net.minecraft.world.entity.LivingEntity target) {
		return isTargetWithinStrikingDistance(self, target) && hasLineOfStrike(self, target);
	}
	/** 同上，float 入参版（螺旋内部用）。 */
	public static double distSqFromDeltasFloat(float dx, float dy, float dz) {
		return dx * dx + dy * dy + dz * dz;
	}

	// ---------------------------------------------------------------------------------------------
	// O-239 第 2 项：末影人传送的两个原语（canonical tg:240-282）。**本步不接线，行为零变化**。
	// 消费方（下一步）：Enderman 的 bT()/c(nn) 接线。
	// ---------------------------------------------------------------------------------------------

	/**
	 * canonical {@code tg.getNearestObtainableValuableItem:240-263}：
	 * AABB {@code E.b(16,8,16)} 内的物品实体，满足
	 * {@code !M(dead) && !G()(in water) && (!af()(burning) || !isHarmedByFire())}、
	 * {@code willPickupAsValuable(stack)}、且 {@code (x,y+1,z)} 与 {@code (x,y+2,z)} 均可通行；取**最近**者。
	 *
	 * <p>{@code willPickupAsValuable} 是**实体侧谓词**（R196 基类 false，{@code tg:123-125} 与 {@code tn:204} 覆写），
	 * 故以参数传入（本原语自身不含物种判断）。
	 */
	public static net.minecraft.world.entity.item.ItemEntity nearestObtainableValuableItem(
			Mob self, java.util.function.Predicate<net.minecraft.world.item.ItemStack> valuable) {
		net.minecraft.world.entity.item.ItemEntity nearest = null;
		double nearestSq = 0.0;
		AABB box = self.getBoundingBox().inflate(16.0, 8.0, 16.0);

		for (net.minecraft.world.entity.item.ItemEntity item
				: self.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box)) {
			// canonical tg:245 `!entity_item.M && !entity_item.G()`：G() 是材质水或列级降水，
			// 宿主 isInWater() 是流体态（waterlogged 也算水、且不含雨）⇒ 用 MiteWetTicks.isWet。
			if (item.isRemoved() || MiteWetTicks.isWet(item)) {
				continue;
			}

			if (item.isOnFire() && !self.fireImmune()) {
				continue;
			}

			if (!valuable.test(item.getItem())) {
				continue;
			}

			if (nearest != null && !(self.distanceToSqr(item) < nearestSq)) continue; // OPT-21: prune before block reads
			int x = net.minecraft.util.Mth.floor(item.getX());
			int y = net.minecraft.util.Mth.floor(item.getY());
			int z = net.minecraft.util.Mth.floor(item.getZ());

			if (!isAirOrPassableBlock(self.level(), x, y + 1, z, false)
					|| !isAirOrPassableBlock(self.level(), x, y + 2, z, false)) {
				continue;
			}

			double distanceSq = self.distanceToSqr(item);

			if (nearest == null || distanceSq < nearestSq) {
				nearest = item;
				nearestSq = distanceSq;
			}
		}

		return nearest;
	}

	/**
	 * canonical {@code abw.getBlockCollisionTopY:6188-6195}：取 {@code (x,y,z)} 的**合并碰撞盒上沿**；
	 * 该格无碰撞则退到 {@code y-1} 再取；仍无则返回 {@code y}。
	 */
	public static double blockCollisionTopY(Level level, int x, int y, int z) {
		double top = collisionTop(level, x, y, z);

		if (Double.isNaN(top)) {
			top = collisionTop(level, x, y - 1, z);
		}

		return Double.isNaN(top) ? y : top;
	}

	private static double collisionTop(Level level, int x, int y, int z) {
		BlockPos pos = new BlockPos(x, y, z);
		net.minecraft.world.phys.shapes.VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);

		if (shape.isEmpty()) {
			return Double.NaN;
		}

		return y + shape.max(net.minecraft.core.Direction.Axis.Y);
	}

	/**
	 * canonical {@code tg.tryTeleportToValuableItem:265-282} 的**目标解析**部分（行为中性）：
	 * 前置 {@code !G()(in water) && !af()(burning)}；取 §nearestObtainableValuableItem 的物品，
	 * 返回 {@code (x+0.5, getBlockCollisionTopY(x,y,z), z+0.5)}；无目标返回 {@code null}。
	 *
	 * <p><b>实际传送</b>（canonical {@code this.j(x,y,z)}，含落点合法性检查）属下一步接线，本原语不做。
	 */
	public static net.minecraft.world.phys.Vec3 valuableTeleportTarget(
			Mob self, java.util.function.Predicate<net.minecraft.world.item.ItemStack> valuable) {
		// canonical tg:270 `!this.G() && !this.af()`：G() = 材质水 || 列级降水（不是我题注的「in water」字面），
		// 故用 MiteWetTicks.isWet（= nn:1364-1366 G()），而不是宿主 isInWater()（流体态）。
		if (MiteWetTicks.isWet(self) || self.isOnFire()) {
			return null;
		}

		net.minecraft.world.entity.item.ItemEntity item = nearestObtainableValuableItem(self, valuable);

		if (item == null) {
			return null;
		}

		int x = net.minecraft.util.Mth.floor(item.getX());
		int y = net.minecraft.util.Mth.floor(item.getY());
		int z = net.minecraft.util.Mth.floor(item.getZ());

		return new net.minecraft.world.phys.Vec3(x + 0.5, blockCollisionTopY(self.level(), x, y, z), z + 0.5);
	}

	/**
	 * canonical {@code abw.a(x,y,z)}（{@code getBlockId}）：y 越界或区块缺失时为 0（空气）。
	 * 端口以 {@code Blocks.AIR} 表达，且"越界 ⇒ 空气"与 canonical `:965-967` 的边界语义一致。
	 */
	private static net.minecraft.world.level.block.Block blockAt(Level level, int x, int y, int z) {
		if (y < level.getMinY() || y >= level.getMaxY()) {
			return net.minecraft.world.level.block.Blocks.AIR;
		}

		return level.getBlockState(new BlockPos(x, y, z)).getBlock();
	}

	private static boolean isBlockIn(Level level, int x, int y, int z,
			net.minecraft.world.level.block.Block[] blockIds) {
		net.minecraft.world.level.block.Block block = blockAt(level, x, y, z);

		for (net.minecraft.world.level.block.Block candidate : blockIds) {
			if (candidate == block) {
				return true;
			}
		}

		return false;
	}

	// ---------------------------------------------------------------------------------------------
	// O-262 stage 2a：R196 近战/掘地共用的 4 个"取点/判定"地基（**本阶段不接线，行为零变化**）。
	// 消费方：O-262 stage 2b（掘地 AI 选块）与 O-283（生物近战触及）。
	// ---------------------------------------------------------------------------------------------

	/**
	 * canonical {@code EntityAIWatchAnimal.isRestrictedBlock:137-139}：{@code block instanceof aoh}。
	 *
	 * <p>{@code aoh} = R196 的**栅栏**类（唯一实例：{@code aqz.be = new aoh(85,"planks_oak",akc.d)...c("fence")}
	 * 与 {@code aqz.bG = new aoh(113,"nether_brick",akc.netherrack)...c("netherFence")}），
	 * 现代对应 {@link net.minecraft.world.level.block.FenceBlock}（含 {@code nether_brick_fence}）。
	 * <b>登记</b>：R196 的栅栏**门**不属 {@code aoh}，故本谓词**不含**栅栏门的方块类。
	 */
	public static boolean isRestrictedBlock(net.minecraft.world.level.block.state.BlockState state) {
		return state.getBlock() instanceof net.minecraft.world.level.block.FenceBlock;
	}

	/**
	 * canonical {@code of.isHoldingAnEffectiveTool:2608-2616}：
	 * {@code held != null && held.isTool() ? ((xj)held).isEffectiveAgainstBlock(block, metadata) : false}。
	 *
	 * <p>端口：{@link MiteToolStats#of} 非空（＝R196 {@code xj} 集合，见 O-262 stage 1 报告 §6.6 的等价论证）
	 * 且 {@link MiteToolStats#isEffective}。
	 */
	public static boolean isHoldingAnEffectiveTool(Mob mob, net.minecraft.world.level.block.state.BlockState state) {
		MiteToolStats.Tool tool = MiteToolStats.of(mob.getMainHandItem());
		return tool != null && MiteToolStats.isEffective(tool, state);
	}

	/**
	 * canonical {@code of.getTargetPoints:2591-2597}：**恰好 3 点**，顺序固定
	 * 体高 **0.50 → 0.90 → 0.10**（基类 {@code nn.getTargetPoints:2973} 返回 null；{@code EntityAnimalWatcher} 未覆写）。
	 */
	public static java.util.List<net.minecraft.world.phys.Vec3> targetPoints(net.minecraft.world.entity.Entity entity) {
		return java.util.List.of(
				pointAtHeight(entity, 0.5F),
				pointAtHeight(entity, 0.9F),
				pointAtHeight(entity, 0.1F));
	}

	/**
	 * canonical {@code og.getMeleeAttackPoints:1611-1615}：**恰好 1 点** = {@code of.getPrimaryPointOfAttack:2567-2569}
	 * ⇒ 玩家 = 眼睛位置；非玩家 = 体高 **0.75** 处。
	 */
	public static net.minecraft.world.phys.Vec3 meleeAttackPoint(net.minecraft.world.entity.Entity entity) {
		if (entity instanceof net.minecraft.world.entity.player.Player) {
			return entity.getEyePosition();
		}

		return pointAtHeight(entity, 0.75F);
	}

	/** R196 {@code getFootPosPlusFractionOfHeight(f)}：脚位 + 体高 × f。 */
	private static net.minecraft.world.phys.Vec3 pointAtHeight(net.minecraft.world.entity.Entity entity, float fraction) {
		return new net.minecraft.world.phys.Vec3(entity.getX(), entity.getY() + entity.getBbHeight() * fraction, entity.getZ());
	}

	/**
	 * canonical {@code og.isTargetWithinStrikingDistance:1644-1656}（{@code rp} 分支）里的**生物侧** reach bonus：
	 * {@code var2 += held.getReachBonus()}（{@code yc:1019-1021} 默认 0.0F）。
	 */
	public static float reachBonus(net.minecraft.world.item.ItemStack stack) {
		return MiteToolStats.reachBonus(stack);
	}
}
