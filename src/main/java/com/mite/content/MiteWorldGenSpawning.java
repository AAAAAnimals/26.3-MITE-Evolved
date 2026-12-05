package com.mite.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Optional;

/**
 * R196 世界生成期刷怪（{@code aci.canCreatureTypeSpawnOn:485-504} + {@code aci.canCreatureTypeSpawnAtLocation:506-557}
 * + {@code aci.performWorldGenSpawning:559-658}）的端口实现。
 *
 * <p>消费点：
 * <ul>
 *   <li>{@code FS-WORLD-01}：{@code MiteOverworldChunkGenerator.spawnOriginalMobs} 末尾各调一次
 *       {@code animal} / {@code aquatic}（= canonical {@code aet:527-528}）；</li>
 *   <li>{@code FS-SPAWN-03}：自然刷怪的地面白名单（同一份谓词）。</li>
 * </ul>
 *
 * <p><b>API 适配（登记，逐项对应 canonical）</b>：
 * <ul>
 *   <li>{@code oh} 类别 → {@link Type}：{@code a}({@code th} hostile)=MONSTER、{@code animal}({@code rp})=ANIMAL、
 *       {@code c}({@code rn} ambient)=AMBIENT、{@code aquatic}({@code se})=AQUATIC；</li>
 *   <li>{@code akc.a/h/i} → air / water / lava（{@code state.isAir()} / {@code state.is(WATER)} / {@code state.is(LAVA)}）；</li>
 *   <li>{@code aqz.z/bD/E/mantleOrCore/aX/bE} → {@code GRASS_BLOCK / MYCELIUM / BEDROCK / MANTLE_OR_CORE / SNOW / LILY_PAD}；</li>
 *   <li>{@code instanceof aou}（蘑菇方块）→ {@code BROWN/RED_MUSHROOM_BLOCK + MUSHROOM_STEM}；{@code instanceof aqp}（楼梯）→ {@code StairBlock}；</li>
 *   <li>{@code isAlwaysSolidStandardFormCube} → {@code MiteR196BlockFaces.isAlwaysSolidStandardFormCube}
 *       （canonical {@code aci:516} 是方块级注册表常量；**不能**用渲染期的 {@code state.isSolidRender()}）；</li>
 *   <li>{@code isTopFlatAndSolid} → {@code MiteR196BlockFaces.isTopFlatAndSolid}
 *       （canonical {@code aci:536-538}；**不能**用 {@code isFaceSturdy(...,UP)}，那对楼梯/半砖/雪层返回 false）；</li>
 *   <li>{@code aci:533/535 isBlockSolid} → {@code MiteR196BlockProps.isSolidOrFalse(state)}
 *       （canonical 是注册期 per-metadata 表：{@code aqz:2234-2240} → {@code aqz:2180-2184}，
 *       由 {@code data/mite/reference/r196_block_solid.tsv} 承载；26.3 的 {@code legacySolid}
 *       由碰撞形状推导，二者对水/树叶/雪层不一致 ⇒ 不可用近似值顶替）；</li>
 *   <li>{@code abw.i:2440} / {@code abw.getTopSolidOrLiquidBlockMITE:2461} / {@code og.getCanSpawnHere:901}
 *       三处的 {@code isSolid(world,x,y,z)} 也是同一张表（{@code aqz:2234-2240} 为 final，无位置相关覆写）⇒
 *       同样走 {@code MiteR196BlockProps}；</li>
 *   <li>{@code block.cQ[...]}（包围盒 maxY，由 {@code setBlockBoundsBasedOnStateAndNeighbors} 算）→
 *       {@code getCollisionShape().max(Y)}（空形状取 0.0）；</li>
 *   <li>{@code world.i(x,z)} → 扫描最高非树叶实体地面后返回 Y+1；
 *       {@code getTopSolidOrLiquidBlockMITE(x,z,true)} → 扫描最高非树叶实体/液体并返回 Y。</li>
 *   <li>{@code biome.a(type)} / {@code biome.f()} → {@code EnvironmentAttributes.NATURAL_MOB_SPAWNS} 的
 *       {@code getMobsToSpawn(category)} / {@code CREATURE_WORLD_GEN_SPAWN_PROBABILITY}（现代生物群系经环境属性表达）；</li>
 *   <li>{@code mi.a(world.s, creatures)} → {@code WeightedList.getRandom(random)}；{@code entry.c + nextInt(1+d-c)}
 *       → {@code SpawnerData.count().sample(random)}；</li>
 *   <li>{@code var22.a(entity_living_data)} → {@code Mob.finalizeSpawn(...)}；{@code world.d(var22)} →
 *       {@code addFreshEntityWithPassengers}。</li>
 * </ul>
 *
 * <p><b>未游戏验证</b>。
 */
public final class MiteWorldGenSpawning {

	/** canonical {@code oh}。 */
	public enum Type {
		AMBIENT,
		ANIMAL,
		MONSTER,
		AQUATIC
	}

	private MiteWorldGenSpawning() {
	}

	/** canonical {@code aci.canCreatureTypeSpawnOn:485-504}。 */
	public static boolean canCreatureTypeSpawnOn(Type type, net.minecraft.world.level.LevelReader level, BlockPos pos, BlockState state) {
		if (type == Type.AMBIENT) {
			return true; // oh.c = rn / ambient bats; monsters are oh.a = th
		}

		if (state == null) {
			return false;
		}

		if (type == Type.AQUATIC) {
			return isWater(state); // creature_spawn_material == akc.h
		}

		if (state.is(Blocks.BEDROCK) || isMantleOrCore(state)) {
			return false;
		}

		if (state.is(Blocks.MYCELIUM) || isMushroomBlock(state)) {
			return false;
		}

		return type == Type.ANIMAL
				? state.is(Blocks.GRASS_BLOCK)
				: state.is(Blocks.SNOW) || state.is(Blocks.LILY_PAD)
					|| state.getBlock() instanceof SlabBlock
					|| state.getBlock() instanceof StairBlock
					// aci:536-538 末项是 isTopFlatAndSolid(metadata)：顶面平整且实心。
					// isFaceSturdy(UP) 对楼梯/半砖/雪层返回 false，会把 canonical 允许的落点整片否掉。
					|| MiteR196BlockFaces.isTopFlatAndSolid(state);
	}

	/**
	 * canonical {@code aci.canCreatureTypeSpawnAtLocation:506-557}。
	 *
	 * @param resultingY 长度 ≥1 的宿主数组；非 null 时写回 canonical {@code resulting_y_pos[0]}
	 */
	public static boolean canCreatureTypeSpawnAtLocation(Type type, net.minecraft.world.level.LevelReader level, int x, int y, int z,
			boolean initialSpawn, double[] resultingY) {
		if (resultingY != null) {
			resultingY[0] = y;
		}

		if (y < 1) {
			return false;
		}

		BlockPos pos = new BlockPos(x, y, z);
		BlockState state = level.getBlockState(pos);

		// aci:516 aqz.isAlwaysSolidStandardFormCube(block) 是**方块级常量**（注册期表值），
		// 不是渲染期的 isSolidRender()（后者随光照/相邻状态变化，且对水/树叶等给出与 R196 不同的答案）。
		if (MiteR196BlockFaces.isAlwaysSolidStandardFormCube(state)) {
			return false;
		}

		if (isLava(state)) {
			return false; // block_material == akc.i
		}

		if (type == Type.AQUATIC) {
			// creature_type.c() == akc.h（水）：本格必须是水，且（给了 resultingY 时）下方也要是水
			return isWater(state) && (resultingY == null || isWater(level.getBlockState(pos.below())));
		}

		if (type == Type.AMBIENT) {
			return state.isAir(); // creature_type == oh.c ⇒ block_material == akc.a
		}

		// aci:533/535 的 isBlockSolid 是注册期 per-metadata 表（aqz:2234-2240 → aqz:2180-2184 的 is_solid[metadata]，
		// aqz:2180-2182 缺省 true），不是 26.3 由碰撞形状推导的 legacySolid（BlockBehaviour.isSolid），
		// 两者对水/树叶/雪层等不一致；MiteR196BlockProps 直读 data/mite/reference/r196_block_solid.tsv，
		// UNKNOWN 只计数不回落，故用 isSolidOrFalse（UNKNOWN 视为 false = 保守拒绝，与 aci 早退语义同向）。
		boolean stateCounts = MiteR196BlockProps.isSolidOrFalse(state) || state.is(Blocks.SNOW) || state.is(Blocks.LILY_PAD);

		if (!stateCounts) {
			BlockPos belowPos = pos.below();
			BlockState below = level.getBlockState(belowPos);
			// aci:535 的 isBlockSolid(below) 同上：注册期表值，不是 legacySolid。
			boolean belowCounts = MiteR196BlockProps.isSolidOrFalse(below) || below.is(Blocks.SNOW) || below.is(Blocks.LILY_PAD);

			if (!belowCounts) {
				return false;
			}

			if (resultingY == null) {
				return true;
			}

			resultingY[0] = (y - 1) + topOf(level, belowPos, below) + 0.005;
			return canCreatureTypeSpawnOn(type, level, belowPos, below);
		}

		if (resultingY == null) {
			return true;
		}

		resultingY[0] = y + topOf(level, pos, state) + 0.005;

		if (state.is(Blocks.SNOW)) {
			return canCreatureTypeSpawnOn(type, level, pos.below(), level.getBlockState(pos.below()));
		}

		return canCreatureTypeSpawnOn(type, level, pos, state);
	}

	/** adr.animals_spawned / aee:275,487: persisted per destination chunk. */
	private static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<Integer> ANIMALS_SPAWNED =
			net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.<Integer>builder()
					.persistent(com.mojang.serialization.Codec.INT)
					.buildAndRegister(net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "animals_spawned"));

	/**
	 * R196 og.getCanSpawnHere:878-909, including the th water-policy overrides.
	 * Species difficulty/light/ground checks run BEFORE this method; it consumes no RNG.
	 * tl:15-16 (magma cube) bypasses the inherited leaf/shallow-water branch entirely.
	 */
	public static boolean passesR196MobSpace(Mob mob, net.minecraft.world.level.ServerLevelAccessor level) {
		var box = mob.getBoundingBox();
		// A-276: og.getCanSpawnHere:878-885 denies when abw.a(this, E):2018-2047 is not empty.
		// That query adds block collision boxes (getCollidingBlockBounds), player tentative boxes
		// and then EVERY entity whose bounding box intersects `E` (adr.a:1429-1448 filters only
		// `entity != self && entity.E.b(box)`, with ghost/tournament player exclusions). R196 has
		// no blocksBuilding filter, so the previous predicate silently allowed spawns through
		// dropped items, arrows, experience orbs and non-building mobs.
		// A-276 (re-checked): og:878 world.b(E) = abw.a(box,null):2755-2769 rejects only live entities with
		// field m (preventEntitySpawning = modern blocksBuilding). abw.a(this,E):2018-2047 then adds only E()
		// boxes (sq boat) and this.g(other) (nn default null); tentative boxes are player-only. Modern
		// noEntityCollision = canBeCollidedWith (boat/shulker/happy ghast) covers the boat leg.
		if (!level.getLevel().getEntities(mob, box, entity -> !entity.isRemoved() && entity.blocksBuilding).isEmpty()) return false;
		if (!level.noBlockCollision(mob, box) || !level.noEntityCollision(mob, box)) return false;
		EntityType<?> type = mob.getType();
		BlockPos feet = BlockPos.containing(mob.getX(), box.minY, mob.getZ());
		boolean rawCollisionAndNoLiquid = type == net.minecraft.world.entity.EntityTypes.MAGMA_CUBE
				|| type == net.minecraft.world.entity.EntityTypes.ZOMBIFIED_PIGLIN; // tl:15-16 and tn:51-52
		boolean leaves = type == MiteEntities.WOOD_SPIDER || type == MiteEntities.BLACK_WIDOW
				|| mob instanceof net.minecraft.world.entity.animal.feline.Ocelot;
		if (!rawCollisionAndNoLiquid && !leaves && level.getBlockState(feet.below()).is(net.minecraft.tags.BlockTags.LEAVES)) return false;
		// og.canSpawnOnLeaves:874-875 uses exact wood/black-widow classes and instanceof rx (ocelot).
		boolean shallowWater = (mob instanceof net.minecraft.world.entity.monster.Enemy
				|| mob instanceof net.minecraft.world.entity.monster.cubemob.Slime || mob instanceof MiteEarthElemental)
				&& type != net.minecraft.world.entity.EntityTypes.BLAZE
				&& type != net.minecraft.world.entity.EntityTypes.GHAST
				&& type != net.minecraft.world.entity.EntityTypes.ENDERMAN
				&& type != net.minecraft.world.entity.EntityTypes.ENDER_DRAGON
				&& type != MiteEntities.INVISIBLE_STALKER
				&& type != MiteEntities.DEMON_SPIDER
				&& type != MiteEntities.FIRE_ELEMENTAL
				&& type != MiteEntities.HELLHOUND && !rawCollisionAndNoLiquid;
		if (shallowWater) {
			BlockState above = level.getBlockState(feet.above());
			if (isWater(above)) return false;
			// og:901 `block_above.isSolid(this.q, x, y+1, z)` 是 aqz:2234-2240 的位置无关 final 重载
			// （isAlwaysSolid ? true : isNeverSolid ? false : is_solid[metadata]），仍是注册期表值。
			if (isWater(level.getBlockState(feet)) && MiteR196BlockProps.isSolidOrFalse(above)) return false;
			if (above.is(Blocks.LILY_PAD)) return false;
		}
		// abw.isAnyLava/d use asx:582-611: floor(min)..ceil(max)-1, not floor(max).
		for (int x = net.minecraft.util.Mth.floor(box.minX); x <= (int) Math.ceil(box.maxX) - 1; x++) {
			for (int y = net.minecraft.util.Mth.floor(box.minY); y <= (int) Math.ceil(box.maxY) - 1; y++) {
				for (int z = net.minecraft.util.Mth.floor(box.minZ); z <= (int) Math.ceil(box.maxZ) - 1; z++) {
					BlockState state = level.getBlockState(new BlockPos(x, y, z));
					if (shallowWater ? isLava(state) : state.liquid()) return false;
				}
			}
		}
		return true;
	}

	public static void register() { }

	/**
	 * canonical {@code aci.performWorldGenSpawning:559-658}。
	 *
	 * {@code chunk.animals_spawned} is persisted on each candidate's actual destination chunk;
	 * the canonical origin+8 window can span several chunks. {@code probe} is shared by both
	 * categories and samples the population origin+16 biome.
	 */
	public static void performWorldGenSpawning(WorldGenRegion level, Type type, int minX, int minZ,
			int rangeX, int rangeZ, RandomSource random, BlockPos probe) {
		MobSpawnSettings settings = level.environmentAttributes()
				.getValue(net.minecraft.world.attribute.EnvironmentAttributes.NATURAL_MOB_SPAWNS, probe);
		WeightedList<MobSpawnSettings.SpawnerData> creatures = settings.getMobsToSpawn(categoryOf(type));

		if (creatures.isEmpty()) {
			return;
		}

		float probability = level.environmentAttributes()
				.getValue(net.minecraft.world.attribute.EnvironmentAttributes.CREATURE_WORLD_GEN_SPAWN_PROBABILITY, probe);

		while (random.nextFloat() < probability) {
			Optional<MobSpawnSettings.SpawnerData> picked = creatures.getRandom(level.getLevel().getRandom());

			if (picked.isEmpty()) {
				continue;
			}

			MobSpawnSettings.SpawnerData entry = picked.get();
			EntityType<?> entryType = entry.type();

			// canonical aci:564 —— 进入生成体的条件是
			// `entry.b == rs.class ? !(random.nextFloat() < 0.8F) : entry.b != sf.class || !(random.nextFloat() < 0.5F)`；
			// 取其否定作为跳过条件：马 nextFloat()<0.8 ⇒ 跳过（仅 20% 继续），狼 nextFloat()<0.5 ⇒ 跳过（50%），
			// 其它条目不消费随机数（短路求值顺序与原式一致）。
			boolean horse = entryType == net.minecraft.world.entity.EntityTypes.HORSE;
			boolean wolf = entryType == net.minecraft.world.entity.EntityTypes.WOLF;

			if (horse ? random.nextFloat() < 0.8F : wolf && random.nextFloat() < 0.5F) {
				continue;
			}

			SpawnGroupData spawnGroupData = null;
			int groupSize = entry.count().sample(random); // canonical c + nextInt(1 + d - c)
			int x = minX + random.nextInt(rangeX);
			int z = minZ + random.nextInt(rangeZ);
			int initialX = x;
			int initialZ = z;
			boolean isAnimal = entryType != MiteEntities.HELLHOUND
					&& Animal.class.isAssignableFrom(entryType.getBaseClass());

			for (int i = 0; i < groupSize; i++) {
				boolean spawnSuccessful = false;

				for (int attempt = 0; !spawnSuccessful && attempt < 4; attempt++) {
					// abw.i:2428-2448 returns one ABOVE the highest solid non-leaf block.
					int y = spawnGroundY(level, x, z);
					BlockPos pos = new BlockPos(x, y, z);

					if (type == Type.AQUATIC && isWater(level.getBlockState(pos))) {
						int highestWaterY = topSolidOrLiquidY(level, x, z);

						if (highestWaterY - y > 3) {
							y = random.nextInt(highestWaterY - y - 3) + y + 2;
							pos = new BlockPos(x, y, z);
						}
					}

					double[] resultingY = new double[1];

					if (canCreatureTypeSpawnAtLocation(type, level, x, y, z, true, resultingY)) {
						if (isAnimal) {
							net.fabricmc.fabric.api.attachment.v1.AttachmentTarget chunk =
									(net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) level.getChunk(x >> 4, z >> 4);
							synchronized (chunk) {
								int count = chunk.getAttachedOrElse(ANIMALS_SPAWNED, 0);
								if (count >= 4) continue;
								chunk.setAttached(ANIMALS_SPAWNED, count + 1);
							}
						}

						float posX = x + 0.5F;
						float posZ = z + 0.5F;
						float posY = (float) resultingY[0];

						Entity entity = entryType.create(level.getLevel(), EntitySpawnReason.CHUNK_GENERATION);

						if (entity == null) {
							continue;
						}

						int blocksHigh = (int) entryType.getHeight() + 1;
						boolean placementPrevented = false;

						for (int dy = 1; dy < blocksHigh; dy++) {
							// aci:619-627 → abw:3223-3228 → aqz:1051-1057：
							// isAlwaysSolid ? true : (isNeverSolid ? false : isSolid(meta) && isStandardFormCube(meta))。
							if (MiteR196BlockFaces.isSolidStandardFormCube(level.getBlockState(new BlockPos(x, y + dy, z)))) {
								placementPrevented = true;
								break;
							}
						}

						if (placementPrevented) {
							// canonical aci:629-633: 受阻仅打印（dev 模式）并跳过放置（633 else 分支），
							// 不 continue —— 645-652 的 x/z 随机游走与边界重抽仍须执行（消耗随机数）。
							// A01-002 修复：原移植在 true 时直接 continue，跳过了下方游走。
						} else {
							entity.snapTo(posX, posY, posZ, random.nextFloat() * 360.0F, 0.0F);

							if (entity instanceof Mob mob) {
								// aci:635-636: initialize and retain group data BEFORE publishing the entity.
								// The accessor must remain the generation region. Unwrapping it to ServerLevel
								// shares the ticking world's RNG and may synchronously request unfinished chunks.
								spawnGroupData = mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()),
										EntitySpawnReason.CHUNK_GENERATION, spawnGroupData);
							}

							level.addFreshEntityWithPassengers(entity);

							if (type == Type.AQUATIC) {
								// canonical aci:639-641 —— 水生动物出生即 refreshDespawnCounter(-9600)
								MiteDespawnCounter.set((Mob) entity, -9600);
							}

							spawnSuccessful = true;
						}
					}

					x += random.nextInt(5) - random.nextInt(5);

					for (z += random.nextInt(5) - random.nextInt(5);
							x < minX || x >= minX + rangeX || z < minZ || z >= minZ + rangeZ;
							z = initialZ + random.nextInt(5) - random.nextInt(5)) {
						x = initialX + random.nextInt(5) - random.nextInt(5);
					}
				}
			}
		}
	}

	/** R196 abw.i:2428-2448; heightmap is only a safe scan starting point. */
	private static int spawnGroundY(WorldGenRegion level, int x, int z) {
		for (int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1; y > 0; y--) {
			BlockState state = level.getBlockState(new BlockPos(x, y, z));
			// abw:2440 `this.isBlockSolid(block, x, y, z)` = aqz:2230-2240（注册期表值，含 always/never 短路）。
			if (MiteR196BlockProps.isSolidOrFalse(state) && !state.is(net.minecraft.tags.BlockTags.LEAVES)) return y + 1;
		}
		return -1;
	}

	/** R196 abw.getTopSolidOrLiquidBlockMITE:2451-2468, ignore_leaves=true. */
	private static int topSolidOrLiquidY(WorldGenRegion level, int x, int z) {
		for (int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1; y > 0; y--) {
			BlockState state = level.getBlockState(new BlockPos(x, y, z));
			// abw:2461 `block.isSolid(this, x, y, z)` 同上（aqz:2234-2240），`block.cU.d()` = 材质为液体。
			if (!state.is(net.minecraft.tags.BlockTags.LEAVES)
					&& (MiteR196BlockProps.isSolidOrFalse(state) || !state.getFluidState().isEmpty())) return y;
		}
		return -1;
	}

	private static net.minecraft.world.entity.MobCategory categoryOf(Type type) {
		return switch (type) {
			case AMBIENT -> net.minecraft.world.entity.MobCategory.AMBIENT;
			case ANIMAL -> net.minecraft.world.entity.MobCategory.CREATURE;
			case MONSTER -> net.minecraft.world.entity.MobCategory.MONSTER;
			case AQUATIC -> net.minecraft.world.entity.MobCategory.WATER_CREATURE;
		};
	}

	/** canonical {@code block.cQ}：包围盒 maxY。 */
	private static double topOf(net.minecraft.world.level.LevelReader level, BlockPos pos, BlockState state) {
		VoxelShape shape = state.getCollisionShape(level, pos);

		return shape.isEmpty() ? 0.0 : shape.max(Direction.Axis.Y);
	}

	private static boolean isWater(BlockState state) {
		return state.is(Blocks.WATER);
	}

	private static boolean isLava(BlockState state) {
		return state.is(Blocks.LAVA);
	}

	/** canonical {@code aqz.mantleOrCore}（id 95）。 */
	private static boolean isMantleOrCore(BlockState state) {
		return MiteBlocks.MANTLE != null && state.is(MiteBlocks.MANTLE);
	}

	/** canonical {@code block instanceof aou}（蘑菇方块 99/100）。 */
	private static boolean isMushroomBlock(BlockState state) {
		return state.is(Blocks.BROWN_MUSHROOM_BLOCK) || state.is(Blocks.RED_MUSHROOM_BLOCK)
				|| state.is(Blocks.MUSHROOM_STEM);
	}
	/** Instance-side getCanSpawnHere: never invoke modern static SpawnPlacements RNG a second time. */
	public static boolean canR196MobSpawn(ServerLevel level, Mob mob, boolean performLightCheck) {
		EntityType<?> type = mob.getType();
		BlockPos pos = BlockPos.containing(mob.getX(), mob.getBoundingBox().minY, mob.getZ());
		boolean peaceful = level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL;
		if (type == EntityTypes.GHAST) return mob.getRandom().nextInt(20) == 0 && MiteWorldGenSpawning.passesR196MobSpace(mob, level) && !peaceful;
		if (type == EntityTypes.ZOMBIFIED_PIGLIN || type == EntityTypes.MAGMA_CUBE)
			return !peaceful && MiteWorldGenSpawning.passesR196MobSpace(mob, level);
		if (mob instanceof net.minecraft.world.entity.ambient.Bat) {
			if (performLightCheck && type == MiteEntities.NIGHTWING && com.mite.content.MiteShadowSunlight.isInSunlight(level, pos)) return false;
			if (level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD) && pos.getY() >= 63) return false;
			int light = level.getMaxLocalRawBrightness(pos), bound = 4;
			java.util.Calendar calendar = java.util.Calendar.getInstance();
			int month = calendar.get(java.util.Calendar.MONTH) + 1, day = calendar.get(java.util.Calendar.DAY_OF_MONTH);
			if ((month != 10 || day < 20) && (month != 11 || day > 3)) { if (mob.getRandom().nextBoolean()) return false; }
			else bound = 7;
			for (int y = pos.getY() - 1; y >= 0; y--) {
				BlockPos below = new BlockPos(pos.getX(), y, pos.getZ());
				BlockState state = level.getBlockState(below);
				// canonical ro 的 getCanSpawnHere：if (q.isBlockStandardFormOpaqueCube(x, --y, z)) break;
				// abw:3214-3216 → aqz:2246-2256：always-opaque → true，never-opaque → false，
				// 其余走 aqz:1014-1017 的诊断桩（setErrorMessage 后 return false）⇒ 行为等价于 always-opaque 常量。
				if (MiteR196BlockFaces.isAlwaysOpaqueStandardFormCube(state)) break;
				light = Math.max(light, level.getMaxLocalRawBrightness(below));
			}
			return light <= mob.getRandom().nextInt(bound) && MiteWorldGenSpawning.passesR196MobSpace(mob, level);
		}
		if (com.mite.content.MiteSpawnLight.handlesR196SpeciesRules(mob)) {
			return com.mite.content.MiteSpawnLight.passesR196SpeciesRules(mob, level, performLightCheck)
					&& MiteWorldGenSpawning.passesR196MobSpace(mob, level);
		}
		if (type == EntityTypes.SLIME && mob instanceof net.minecraft.world.entity.monster.cubemob.Slime slime) {
			if (level.getChunkSource().getGenerator() instanceof net.minecraft.world.level.levelgen.FlatLevelSource && mob.getRandom().nextInt(4) != 1) return false;
			if (slime.getSize() != 1 && peaceful) return false;
			if (MiteAgricultureClimate.biomeId(level, pos) == MiteBiomeSampler.SWAMPLAND && mob.getY() > 50.0 && mob.getY() < 70.0
					&& mob.getRandom().nextFloat() < 0.5F
					&& mob.getRandom().nextFloat() < new float[]{1.0F, 0.75F, 0.5F, 0.25F, 0.0F, 0.25F, 0.5F, 0.75F}[MiteMoon.phase(level.getOverworldClockTime())]
					&& level.getMaxLocalRawBrightness(pos) <= mob.getRandom().nextInt(8)) return MiteWorldGenSpawning.passesR196MobSpace(mob, level);
			int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
			if (mob.getRandom().nextInt(10) == 0 && new java.util.Random(level.getSeed() + cx * cx * 4987142 + cx * 5947611
					+ cz * cz * 4392871L + cz * 389711 ^ 987234911L).nextInt(10) == 0 && mob.getY() < 40.0)
				return MiteWorldGenSpawning.passesR196MobSpace(mob, level);
			return false;
		}
		if (peaceful) return false;
		boolean noLight = type == EntityTypes.BLAZE;
		if (performLightCheck && !noLight && !com.mite.content.MiteSpawnLight.isValidLightLevel(level, pos, mob.getRandom())) return false;
		if (!MiteWorldGenSpawning.passesR196MobSpace(mob, level)) return false;
		return !(type == EntityTypes.SILVERFISH || type == MiteEntities.COPPERSPINE || type == MiteEntities.HOARY_SILVERFISH || type == MiteEntities.NETHERSPAWN)
				|| level.getNearestPlayer(mob.getX(), mob.getY(), mob.getZ(), 5.0, entity -> entity instanceof net.minecraft.world.entity.player.Player player && !player.isSpectator() && player.isAlive()) == null;
	}

	/** R196 spawner lifetime counter, narrowed to hostile carriers; passive animals are excluded. */
	public static boolean countsForR196SpawnerLifetime(Mob mob) {
		return mob instanceof net.minecraft.world.entity.monster.Monster
				|| mob instanceof MiteEarthElemental || mob instanceof MiteFireElemental
				|| mob instanceof MiteHellhound || mob instanceof MiteNightwing;
	}
	/**
	 * R196 abn.g:91 calls the virtual EntityMob.getCanSpawnHere(true). Keep
	 * per-spawner entity selection/weights intact and apply only the selected
	 * entity's R196 eligibility rules here.
	 */
	public static boolean canR196SpawnerMobSpawn(ServerLevel level, Mob mob) {
		EntityType<?> type = mob.getType();
		BlockPos pos = BlockPos.containing(mob.getX(), mob.getBoundingBox().minY, mob.getZ());
		boolean peaceful = level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL;
		if (MiteSpawnLight.handlesR196SpeciesRules(mob)) {
			return MiteSpawnLight.passesR196SpeciesRules(mob, level, true, true)
					&& passesR196MobSpace(mob, level);
		}
		if (type == EntityTypes.GHAST) {
			// R196 tj:195-197: nextInt(20), base space gate, then difficulty > 0.
			return mob.getRandom().nextInt(20) == 0 && !peaceful && passesR196MobSpace(mob, level);
		}
		if (type == EntityTypes.BLAZE) {
			// R196 tm:227-229 → i_() → tm:189-191: spawner-source sunlight gate.
			return !peaceful && MiteSunlightIgnition.isValidLightLevel(mob) && passesR196MobSpace(mob, level);
		}
		if (type == EntityTypes.ZOMBIFIED_PIGLIN || type == EntityTypes.MAGMA_CUBE) {
			// R196 tn:51-53 and tl:15-17: difficulty > 0 and base-space subset.
			return !peaceful && passesR196MobSpace(mob, level);
		}
		if (type == EntityTypes.SLIME && mob instanceof net.minecraft.world.entity.monster.cubemob.Slime) {
			// R196 EntityCubic:402-430 has its own MITE per-instance checks.
			return canR196MobSpawn(level, mob, false);
		}
		if (type == EntityTypes.SILVERFISH || type == MiteEntities.COPPERSPINE
				|| type == MiteEntities.HOARY_SILVERFISH || type == MiteEntities.NETHERSPAWN) {
			// R196 tq:180-187: base gate and no player within five blocks.
			return !peaceful && passesR196MobSpace(mob, level)
				&& level.getNearestPlayer(mob.getX(), mob.getY(), mob.getZ(), 5.0,
						entity -> entity instanceof net.minecraft.world.entity.player.Player player
								&& !player.isSpectator() && player.isAlive()) == null;
		}
		if (mob instanceof net.minecraft.world.entity.ambient.Bat) {
			// R196 ro:317-348; MITE Nightwing adds its sunlight override (EntityNightwing:20-22).
			return canR196MobSpawn(level, mob, true);
		}
		if (type == EntityTypes.SQUID) {
			// R196 sc:257-263: 45 < y < 63, a 2-block expanded all-water box, then base.
			if (mob.getY() <= 45.0 || mob.getY() >= 63.0) return false;
			var box = mob.getBoundingBox().inflate(2.0, 2.0, 2.0);
			for (int x = net.minecraft.util.Mth.floor(box.minX); x < (int) Math.ceil(box.maxX); x++) {
				for (int y = net.minecraft.util.Mth.floor(box.minY); y < (int) Math.ceil(box.maxY); y++) {
					for (int z = net.minecraft.util.Mth.floor(box.minZ); z < (int) Math.ceil(box.maxZ); z++) {
						if (!level.getBlockState(new BlockPos(x, y, z)).is(Blocks.WATER)) return false;
					}
				}
			}
			// se:14-16 bypasses og's block, ground and liquid tests entirely.
			return level.getEntities(mob, mob.getBoundingBox(), entity -> !entity.isRemoved() && entity.blocksBuilding).isEmpty();
		}
		if (mob instanceof net.minecraft.world.entity.animal.feline.Ocelot) {
			// R196 rx:223-240: 1/3 draw, loaded/collision/liquid checks, y>=63, log or leaves below.
			var box = mob.getBoundingBox();
			if (mob.getRandom().nextInt(3) != 0 || pos.getY() < 63
					|| !level.noBlockCollision(mob, box) || !level.noEntityCollision(mob, box)
					|| level.getLevel().containsAnyLiquid(box)) return false;
			BlockState below = level.getBlockState(pos.below());
			return (below.is(BlockTags.LOGS) || below.is(BlockTags.LEAVES))
					&& passesR196MobSpace(mob, level);
		}
		if (mob instanceof Animal) {
			// R196 rp:217-225: Hellhound sunlight rule; other animals need grass and light > 8.
			if (mob instanceof MiteHellhound) {
				return MiteSunlightIgnition.isValidLightLevel(mob) && passesR196MobSpace(mob, level);
			}
			return level.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK)
					&& level.getMaxLocalRawBrightness(pos) > 8
					&& passesR196MobSpace(mob, level);
		}
		if (mob instanceof net.minecraft.world.entity.monster.Monster) {
			// R196 tm:227-229: difficulty > peaceful, spawner-aware isValidLightLevel(), then on/og space.
			return !peaceful && MiteSunlightIgnition.isValidLightLevel(mob) && passesR196MobSpace(mob, level);
		}
		return passesR196MobSpace(mob, level);
	}
	/** agn:8-11: entry order matters to the one bounded weighted draw. */
	private static final WeightedList<MobSpawnSettings.SpawnerData> mite$fortressMobs = WeightedList.<MobSpawnSettings.SpawnerData>builder()
			.add(new MobSpawnSettings.SpawnerData(EntityTypes.BLAZE, net.minecraft.util.valueproviders.UniformInt.of(2, 3)), 100)
			.add(new MobSpawnSettings.SpawnerData(EntityTypes.ZOMBIFIED_PIGLIN, net.minecraft.util.valueproviders.ConstantInt.of(4)), 50)
			.add(new MobSpawnSettings.SpawnerData(EntityTypes.SKELETON, net.minecraft.util.valueproviders.ConstantInt.of(4)), 100)
			.add(new MobSpawnSettings.SpawnerData(EntityTypes.MAGMA_CUBE, net.minecraft.util.valueproviders.ConstantInt.of(4)), 30)
			.build();

	/**
	 * canonical {@code reference/MITE-R196-verified-src/ada.java:4-12}（地狱群系）：
	 * {@code J} 清空后依序 {@code tj(Ghast,50,1,2)}、{@code tn(PigZombie,100,1,4)}、
	 * {@code tl(LavaSlime,10,4,4)}、{@code EntityEarthElemental(40,1,1)}；{@code K/L/M}(生物/水生/环境)全清。
	 *
	 * <p>端口下界是单一 {@code minecraft:nether_wastes}（{@code MultiNoiseBiomeSourceParameterListMixin}
	 * 过滤后只剩它，等价 R196 的 {@code BiomeGenHell}），但它的现代 {@code MobSpawnSettings} 仍是原版条表
	 * （恶魂/僵尸猪人/岩浆怪之外还有末影人、猪灵、疣猪兽…）。因此在地狱维度**绕过群系表**直接用本表，
	 * 与 {@code mite$fortressMobs}（要塞覆盖）同一手法，避免改动已删群系的 holder。
	 */
	private static final WeightedList<MobSpawnSettings.SpawnerData> mite$hellMobs = WeightedList.<MobSpawnSettings.SpawnerData>builder()
			.add(new MobSpawnSettings.SpawnerData(EntityTypes.GHAST, net.minecraft.util.valueproviders.UniformInt.of(1, 2)), 50)
			.add(new MobSpawnSettings.SpawnerData(EntityTypes.ZOMBIFIED_PIGLIN, net.minecraft.util.valueproviders.UniformInt.of(1, 4)), 100)
			.add(new MobSpawnSettings.SpawnerData(EntityTypes.MAGMA_CUBE, net.minecraft.util.valueproviders.ConstantInt.of(4)), 10)
			.add(new MobSpawnSettings.SpawnerData(MiteEntities.EARTH_ELEMENTAL, net.minecraft.util.valueproviders.ConstantInt.of(1)), 40)
			.build();

	/**
	 * R196 {@code js.getSuitableCreature:565-686}：把现代 {@code getRandomSpawnMobAt} 的**单次**加权选择
	 * 替换为 R196 的 **16 次带门重试**（敌对怪）。表见方法内逐条注释；未列门生物直通过（僵尸/骷髅/蜘蛛/苦力怕/史莱姆等）。
	 *
	 * <p><b>登记（适配/未接）</b>：① {@code check_depth = isOverworld()}；② {@code isFreezing}/{@code isDesertBiome}
	 * 以现代生物群系近似（{@code coldEnoughToSnow} / 高温无降水）；③ {@code blockTypeIsAbove(stone)} 近似为「上方首个非空气 = 石头」；
	 * ④ 全部门已实现（含 {@code EntityWoodSpider} 森林门：`aqz.O`=log/{@code aqz.P}=leaves）。
	 */
	public static java.util.Optional<MobSpawnSettings.SpawnerData> getSuitableCreature(net.minecraft.server.level.ServerLevel level,
			net.minecraft.world.level.StructureManager structureManager, net.minecraft.world.level.chunk.ChunkGenerator generator,
			net.minecraft.world.entity.MobCategory mobCategory, RandomSource random, BlockPos pos) {
		boolean overworld = level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD);
		int y = pos.getY();
		boolean bloodMoon = MiteMoon.isBloodMoon(level.getOverworldClockTime(), true);

		// R196 aet:557-560（js:577 每轮取表的入口）：`type == oh.a && temple.a(x,y,z)` ⇒ 返回空表。
		// 空表在 js:578-580 立即 `return null`，**不消耗任何随机数** ⇒ 与在循环前置等价；
		// 且只有沼泽小屋（ahp）会命中，沙漠/丛林金字塔不抑制刷怪。
		if (mobCategory == MobCategory.MONSTER && mite$insideWitchHut(level, pos)) {
			return java.util.Optional.empty();
		}

		for (int attempt = 0; attempt < 16; attempt++) {
			WeightedList<MobSpawnSettings.SpawnerData> list;
			boolean nether = level.dimension().equals(net.minecraft.world.level.Level.NETHER);

			// ada:5-7：地狱群系的 K(生物)/L(水生)/M(环境) 全清 ⇒ 这些类别在下界不生成。
			if (nether && mobCategory != MobCategory.MONSTER) {
				return java.util.Optional.empty();
			}

			if (mobCategory == MobCategory.MONSTER && nether
					&& com.mite.content.MiteNetherFortressBinding.isFortressSpawn(level,
							pos.getX(), pos.getY(), pos.getZ(), () -> level.getBlockState(pos.below()).is(Blocks.NETHER_BRICKS))) {
				list = mite$fortressMobs;
			} else if (mobCategory == MobCategory.MONSTER && nether) {
				// ada:8-11：地狱群系的怪物表（不走现代 nether_wastes 群系表，避免原版末影人/猪灵/疣猪兽混入）。
				list = mite$hellMobs;
			} else {
				list = generator.getMobsAt(level, structureManager, mobCategory, pos);
			}
			if (list.isEmpty()) { return java.util.Optional.empty(); }
			java.util.Optional<MobSpawnSettings.SpawnerData> pick = list.getRandom(random);

			if (pick.isEmpty()) {
				break;
			}

			MobSpawnSettings.SpawnerData data = pick.get();

			// R196 js:665-673：Ghast（tj）——对 48 格（2304）内**每个** Ghast 各抽一次 nextFloat()，
			// 任一 <0.8 则 entity_class=null 并**立即结束整个选择**（`aci:190-192 break`，非重试）。
			if (data.type() == EntityTypes.GHAST) {
				boolean suppressed = false;

				for (net.minecraft.world.entity.monster.Ghast other : level.getEntitiesOfClass(
						net.minecraft.world.entity.monster.Ghast.class,
						new net.minecraft.world.phys.AABB(pos).inflate(48.0))) {
					if (other.distanceToSqr(pos.getX(), pos.getY(), pos.getZ()) < 2304.0
							&& random.nextFloat() < 0.8F) {
						suppressed = true;
					}
				}

				if (suppressed) {
					return java.util.Optional.empty();
				}

				return pick;
			}

			EntityType<?> resolved = mite$r196Resolve(level, pos, data.type(), overworld, y, bloodMoon, random);

			if (resolved != null) {
				return resolved == data.type()
						? pick
						: java.util.Optional.of(new MobSpawnSettings.SpawnerData(resolved, data.count()));
			}
		}

		return java.util.Optional.empty();
	}

	/**
	 * canonical {@code ahh.a(x,y,z)}（{@code aet:559} 的 {@code this.x.a(par2,par3,par4)}）：
	 * 该点是否处于沼泽小屋配件内 ⇒ MONSTER 候选表为空。服务未绑定（非 MITE 预设/未准备）时为 false。
	 */
	private static boolean mite$insideWitchHut(ServerLevel level, BlockPos pos) {
		MiteStructurePreparationService service = MiteWorldBinding.structureService(level);
		MiteStructureGenerator temple = service == null ? null : service.templeGenerator();
		return temple instanceof MiteTempleGenerator generator
				&& generator.suppressesMonsterSpawnsAt(pos.getX(), pos.getY(), pos.getZ());
	}

	/**
	 * R196 {@code js.getSuitableCreature:565-686} 的各 {@code entity_class} 门：返回**该次选中的类型**（含
	 * 苦力怕→地狱苦力怕替换）或 {@code null}（本候选被拒，重试）。{@code js:584-682} 逐条。
	 */
	private static EntityType<?> mite$r196Resolve(ServerLevel level, BlockPos pos, EntityType<?> type,
			boolean overworld, int y, boolean bloodMoon, RandomSource random) {
		// R196 js:566 check_depth = isOverworld()：仅**深度门**受 check_depth 短路；无深度门者
		// （tf 苦力怕 / ts 史莱姆 / Jelly / tt 蜘蛛 / WoodSpider / BlackWidow / tj Ghast）在下界/地下世界仍执行其条件。
		if (type == MiteEntities.GHOUL) return (!overworld || y <= 56 || bloodMoon) ? type : null;   // js:596-599
		if (type == MiteEntities.WIGHT) return (!overworld || y <= 48 || (bloodMoon && mite$isFreezing(level, pos))) ? type : null; // js:604-606
		if (type == MiteEntities.VAMPIRE_BAT) return (!overworld || y <= 48 || bloodMoon) ? type : null; // js:608-611
		if (type == MiteEntities.REVENANT) return (!overworld || y <= 44 || bloodMoon) ? type : null; // js:612-615
		if (type == MiteEntities.INVISIBLE_STALKER) return (!overworld || y <= 40) ? type : null;     // js:616-619
		if (type == MiteEntities.EARTH_ELEMENTAL) return (!overworld || y <= 40) ? type : null;       // js:620-623
		if (type == MiteEntities.BLOB) return ((!overworld || y <= 40) && mite$stoneAbove(level, pos)) ? type : null; // js:624-627
		if (type == MiteEntities.OOZE) return ((!overworld || y <= 32) && mite$stoneBelow(level, pos) && mite$stoneAbove(level, pos)) ? type : null; // js:628-631
		if (type == MiteEntities.NIGHTWING) return (!overworld || y <= 32 || bloodMoon) ? type : null; // js:632-635
		if (type == MiteEntities.HELLHOUND) return (!overworld || y <= 32) ? type : null;             // js:645-648
		if (type == MiteEntities.SHADOW) return (!overworld || y <= 32 || (bloodMoon && mite$isDesert(level, pos))) ? type : null; // js:649-652
		if (type == MiteEntities.PUDDING) return ((!overworld || y <= 24) && mite$stoneBelow(level, pos) && mite$stoneAbove(level, pos)) ? type : null; // js:640-643
		if (type == MiteEntities.DEMON_SPIDER || type == MiteEntities.PHASE_SPIDER) return (!overworld || y <= 32) ? type : null; // js:644/680-682
		if (type == MiteEntities.BLACK_WIDOW) return random.nextFloat() >= 0.5F ? type : null;       // js:664-678
		if (type == EntityTypes.CREEPER) {                                                           // js:584-591
			// tf：`!hasSkylight() || isDaytime() || nextInt(4)==0 || !isOutdoors` 时（深/昼/1/4/非露天）
			// 于 `nextInt(40)>=y && nextFloat()<0.5` 处替换为 EntityInfernalCreeper，否则保留苦力怕；
			// 否则（地表夜间 3/4）不返回 → 重试。
			boolean daytime = MiteMoon.isDaytime(level);
			if (!level.dimensionType().hasSkyLight() || daytime || random.nextInt(4) == 0
					|| !com.mite.content.MiteOutdoors.isOutdoors(level, pos)) {
				if (random.nextInt(40) >= y && random.nextFloat() < 0.5F) {
					return MiteEntities.INFERNAL_CREEPER;
				}
				return type;
			}
			return null;
		}
		if (type == EntityTypes.SLIME) return !mite$stoneAbove(level, pos) ? type : null;   // ts（Slime）js:592-595
		if (type == MiteEntities.JELLY) return mite$stoneAbove(level, pos) ? type : null;  // EntityJelly js:600-603
		if (type == EntityTypes.SPIDER) {                                                   // tt（Spider）js:653-656
			// `!hasSkylight || nextInt(4)!=0 || !isOutdoors`（overworld 恒 hasSkylight）→ 通过，否则重试。
			return (!level.dimensionType().hasSkyLight() || random.nextInt(4) != 0
					|| !com.mite.content.MiteOutdoors.isOutdoors(level, pos)) ? type : null;
		}
		if (type == MiteEntities.SKELETON_LORD) return (!overworld || y <= 32 || bloodMoon) ? type : null; // EntityBoneLord js:636-639
		// tj（Ghast）js:665-673 在调用方处理（需「立即结束整个选择」语义，而非重试）。
		if (type == MiteEntities.WOOD_SPIDER) return mite$woodSpiderResolve(level, pos, type); // js:657-662
		return type; // 未列门（僵尸/骷髅/…）直通过
	}

	/** R196 {@code js:657-662 EntityWoodSpider} 门：森林（原木+树叶）环境。{@code aqz.O}=log、{@code aqz.P}=leaves。 */
	private static EntityType<?> mite$woodSpiderResolve(ServerLevel level, BlockPos pos, EntityType<?> type) {
		BlockState above = mite$firstNonAirAbove(level, pos);
		boolean aboveWood = above != null && (above.is(BlockTags.LOGS) || above.is(BlockTags.LEAVES));
		boolean exposed = com.mite.content.MiteOutdoors.columnSeesSky(level, pos); // R196 abw.l(x,y,z)（y >= h(x,z)）
		boolean nearLog = mite$blockNear(level, pos, BlockTags.LOGS, 5, 2);
		boolean nearLeaves = mite$blockNear(level, pos.offset(0, 5, 0), BlockTags.LEAVES, 5, 5);
		return (exposed || aboveWood) && nearLog && nearLeaves ? type : null;
	}

	/** R196 {@code blockTypeIsNearTo}: 盒内是否存在该标签方块（RNG 无关）。 */
	private static boolean mite$blockNear(ServerLevel level, BlockPos center, TagKey<Block> tag, int horizontalRadius, int verticalRadius) {
		for (int dx = -horizontalRadius; dx <= horizontalRadius; dx++) {
			for (int dy = -verticalRadius; dy <= verticalRadius; dy++) {
				for (int dz = -horizontalRadius; dz <= horizontalRadius; dz++) {
					if (level.getBlockState(center.offset(dx, dy, dz)).is(tag)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	/** 该点上方首个非空气方块（R196 {@code blockTypeIsAbove} 的取块部分）。 */
	private static BlockState mite$firstNonAirAbove(ServerLevel level, BlockPos pos) {
		for (int dy = 1; pos.getY() + dy < level.getMaxY(); dy++) {
			BlockPos p = pos.above(dy);
			if (p.getY() >= level.getMaxY()) {
				break;
			}
			BlockState state = level.getBlockState(p);
			if (!state.isAir()) {
				return state;
			}
		}
		return null;
	}

	/** R196 {@code blockTypeIsAbove(aqz.y=stone, x,y,z)} 近似：该点上方首个非空气方块为石头。 */
	private static boolean mite$stoneAbove(ServerLevel level, BlockPos pos) {
		BlockState state = mite$firstNonAirAbove(level, pos);
		return state != null && state.is(Blocks.STONE);
	}
	private static boolean mite$stoneBelow(ServerLevel level, BlockPos pos) {
		return level.getBlockState(pos.below()).is(Blocks.STONE);
	}

	/** R196 {@code biome.isFreezing()} 近似：现代 {@code Biome.coldEnoughToSnow(pos, seaLevel)}。 */
	private static boolean mite$isFreezing(ServerLevel level, BlockPos pos) {
		return level.getBiome(pos).value().getBaseTemperature() <= 0.15F; // acq.F, without modern altitude modifiers.
	}

	/** R196 {@code biome.isDesertBiome()} 近似：高温且无降水。 */
	private static boolean mite$isDesert(ServerLevel level, BlockPos pos) {
		var biome = level.getBiome(pos);
		return biome.is(com.mite.content.MiteBiomeSource.keyFor(com.mite.content.MiteBiomeSampler.DESERT))
				|| biome.is(com.mite.content.MiteBiomeSource.keyFor(com.mite.content.MiteBiomeSampler.DESERT_HILLS))
				|| biome.is(com.mite.content.MiteBiomeSource.keyFor(com.mite.content.MiteBiomeSampler.DESERT_RIVER))
				|| biome.is(net.minecraft.world.level.biome.Biomes.DESERT);
	}

	/**
	 * canonical {@code aci:125} / {@code aci:311}：**每次生成轮次调用恰一次**
	 * {@code boolean try_to_hang_bats_from_ceiling = world.s.nextBoolean();}
	 * （敌对深/浅两轮各一次、和平/动物轮各一次），此后该轮的整个区块循环共用这一个布尔。
	 *
	 * <p>端口把它做成按 {@code (world, tick, deepOnly)} 惰性抽取一次的缓存：第一次查询时从
	 * {@code level.getRandom()} 抽一次（= {@code world.s}），同 tick 同轮次的后续查询只读回同一值，
	 * 不会再多消耗随机源。抽取动作本身必须发生（R196 的抽取在区块循环之前，会牵动后续随机序列），
	 * 故 {@code NaturalSpawnerMixin} 在每轮开始时就查询一次；蝙蝠挂顶的实际落点由 ro 侧窗口消费本值
	 * （canonical {@code aci:208-212} 的 {@code tryHangBatFromCeiling}）。
	 */
	public static boolean birthHangFromCeiling(ServerLevel level, boolean deepOnly) {
		PassDraw draw = PASS_DRAW.computeIfAbsent(level, key -> new PassDraw());
		long now = level.getGameTime();

		if (draw.tick != now) {
			draw.tick = now;
			draw.drawn[0] = false;
			draw.drawn[1] = false;
		}

		int index = deepOnly ? 0 : 1;

		if (!draw.drawn[index]) {
			draw.value[index] = level.getRandom().nextBoolean();
			draw.drawn[index] = true;
		}

		return draw.value[index];
	}

	/** {@code aci:125/:311} 的轮次布尔缓存（每 tick 深/浅各一格）。 */
	private static final class PassDraw {
		long tick = Long.MIN_VALUE;
		final boolean[] drawn = new boolean[2];
		final boolean[] value = new boolean[2];
	}

	private static final java.util.Map<ServerLevel, PassDraw> PASS_DRAW = new java.util.WeakHashMap<>();
}
