package com.mite.mixin;

import com.mite.content.MiteEntities;
import com.mite.content.MiteMoon;
import com.mite.content.MitePortalContract;
import com.mite.content.MiteWorldGenSpawning;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MITE R94/R99/R127 敌对刷怪规则。出处：{@code aci.java}。
 *
 * <ul>
 *   <li>{@code aci.java:17-50 setEligibleChunksForSpawning}：对每个玩家计算邻近敌对怪密度上限
 *       （主世界 {@code 8*(1+(64-y)/32)}，夜晚血月最低上限 ×3/2、满月 ×5/4，其它维度固定 8），
 *       若 32×8×32 范围内的敌对怪数量超过上限，则该玩家附近的本轮不刷敌对怪。</li>
 *   <li>{@code aci.java:259-268}：白天室外亡灵不生成；夜晚室外按概率跳过
 *       （蓝月 54、血月 2、满月 3、新月 6、其它 4），即仅 {@code nextInt(chance)==0} 才保留。</li>
 * </ul>
 *
 * <p>原实现对“组大小”缩放已被替换：那一控制量与 R196 的密度上限/生成概率不是同一变量
 * （见 2026-10-07 忠实度审查 P2）。
 */
@Mixin(NaturalSpawner.class)
public class NaturalSpawnerMixin {
	@Unique
	private static final Map<ServerLevel, long[]> mite$densityTick = new java.util.WeakHashMap<>(); // OPT-22: no Long boxing

	@Unique
	private static final Map<ServerLevel, Map<UUID, Boolean>> mite$densityBlocked = new java.util.WeakHashMap<>();

	/** aci:447-470：每 tick 只跑一次整段生成（现代入口会被调用多次）。 */
	@Unique
	private static final Map<ServerLevel, Long> mite$spawnPassTick = new java.util.WeakHashMap<>();

	@org.spongepowered.asm.mixin.Shadow
	private static java.util.Optional<MobSpawnSettings.SpawnerData> getRandomSpawnMobAt(ServerLevel level,
			StructureManager structures, ChunkGenerator generator, MobCategory category, RandomSource random, BlockPos pos) {
		throw new AssertionError();
	}

	/**
	 * aci:140-284. The host's per-position loop is replaced, including every attempt and chunk exit.
	 *
	 * <p><b>F-0011（aci 轮次部分，2026-10-27）</b>：canonical 每 tick 对同一批合格区块跑两轮敌对生成 —
	 * {@code aci:464 trySpawningHostileMobs(world, true)}（深轮，只收 y&lt;60）与
	 * {@code aci:468 trySpawningHostileMobs(world, false)}（浅轮，只收 y&gt;=60）。两轮各自拥有
	 * {@code aci:463/467} 已抽好的布尔、各自的上限门（{@code aci:110-123}，深轮 ×2）、各自的区块随机起点
	 * （{@code aci:9-15 + aci:132-134}，深轮在采样高度 &gt;=60 时重抽一次）以及各自的**一次**挂顶布尔
	 * （{@code aci:125}）。宿主每 tick 每区块每类别只调用本方法一次，故这里把该次调用实现为「深轮 + 浅轮」
	 * 两趟；每趟内部再做合格区块判定、起点采样与 3 组尝试，任一决策为假即整趟跳过。
	 */
	@Inject(method = "spawnCategoryForPosition(Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/NaturalSpawner$SpawnPredicate;Lnet/minecraft/world/level/NaturalSpawner$AfterSpawnCallback;)V",
			at = @At("HEAD"), cancellable = true)
	private static void mite$hostileInnerLoop(MobCategory category, ServerLevel level, ChunkAccess chunk, BlockPos start,
			NaturalSpawner.SpawnPredicate extraTest, NaturalSpawner.AfterSpawnCallback spawnCallback, CallbackInfo ci) {
		if (category != MobCategory.MONSTER) return;
		// canonical aci:447-470（js:202-205 每 tick 一次）：现代入口按「逐区块逐位置」被调用多次，
		// 这里用世界游戏刻去重，只在每 tick 的第一次进入时对整批合格区块各跑一遍深/浅两轮。
		long now = level.getGameTime();
		Long last = mite$spawnPassTick.get(level);
		ci.cancel();
		if (last != null && last == now) return;
		mite$spawnPassTick.put(level, now);
		boolean[] decisions = com.mite.content.MiteSpawnRate.decisions(level);
		if (!decisions[0] && !decisions[1]) return;
		java.util.Set<Long> chunks = mite$eligibleChunkKeys(level);
		for (long key : chunks) {
			ChunkAccess c = level.getChunkSource().getChunkNow((int) (key >> 32), (int) key);
			if (c == null) continue;
			if (decisions[0]) mite$hostilePass(level, c, true, (mob, chunk2) -> { });
		}
		for (long key : chunks) {
			ChunkAccess c = level.getChunkSource().getChunkNow((int) (key >> 32), (int) key);
			if (c == null) continue;
			if (decisions[1]) mite$hostilePass(level, c, false, (mob, chunk2) -> { });
		}
	}

	/** canonical {@code aci:9-57}：每个合格玩家取 17×17 区块，只遍历内 15×15。 */
	@Unique
	private static java.util.Set<Long> mite$eligibleChunkKeys(ServerLevel level) {
		java.util.Set<Long> out = new java.util.LinkedHashSet<>();
		boolean overworld = level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD);
		for (net.minecraft.world.entity.player.Player player : level.players()) {
			if (player.isSpectator() || !player.isAlive()) continue;
			if (overworld && com.mite.content.MiteSpawnCap.densityDenied(
					com.mite.content.MiteSpawnCap.nearbyHostiles(level, player),
					com.mite.content.MiteSpawnCap.playerDensityLimit(level, player))) {
				continue;
			}
			int cx = player.getBlockX() >> 4;
			int cz = player.getBlockZ() >> 4;
			for (int dx = -7; dx <= 7; dx++) {
				for (int dz = -7; dz <= 7; dz++) {
					out.add((((long) (cx + dx)) << 32) | ((cz + dz) & 0xFFFFFFFFL));
				}
			}
		}
		return out;
	}

	/** 单轮敌对生成（canonical {@code aci:100-296}）。 */
	@Unique
	private static void mite$hostilePass(ServerLevel level, ChunkAccess chunk, boolean deepOnly,
			NaturalSpawner.AfterSpawnCallback spawnCallback) {
		// aci:463/467：两轮各用自己已抽好的布尔（MiteSpawnRate 按 tick 缓存）；y<60 取桶 0，否则桶 1。
		if (!com.mite.content.MiteSpawnRate.allowsHostileAt(level, deepOnly ? 0 : 60)) return;
		// aci:121-123：整轮门 —— countMobs(deep_only, !deep_only) >= creature_limit 时这一轮整趟返回 0。
		if (!com.mite.content.MiteSpawnCap.allowsBucketAt(level, deepOnly ? 0 : 60)) return;
		// aci:130-131：只遍历合格集合里的非边缘区块（边缘格记 true 但从不参与遍历）。
		if (!mite$chunkEligible(level, chunk)) return;
		RandomSource random = level.getRandom();
		// aci:101：trySpawningHostileMobs 的 creature_type 恒为 oh.a（MONSTER）。
		MobCategory category = MobCategory.MONSTER;
		BlockPos sampled = mite$aciStart(level, chunk, random);
		int y = sampled.getY();
		// aci:132-134：深轮采样高度 >=60 时按同一 chunk 坐标重抽一次起点。
		if (deepOnly && y >= 60) {
			sampled = mite$aciStart(level, chunk, random);
			y = sampled.getY();
		}
		// aci:142-143：深轮只接受 y<60，浅轮只接受 y>=60。
		if (deepOnly ? y >= 60 : y < 60) return;
		boolean overworld = level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD);
		if (overworld && y == 63 && random.nextInt(4) > 0 && level.getBlockState(sampled.below()).is(Blocks.ICE)) return;
		if (level.getNearestPlayer(sampled.getX(), y, sampled.getZ(), 48.0, mite$alivePlayer) == null && random.nextInt(2) == 0) return;
		// aci:140-143: ICE draw, 48-block-player draw, then this chunk's live height-bucket cap.
		// Recount once per chunk start, not per group/member: a chunk may overshoot as in R196.
		if (!com.mite.content.MiteSpawnCap.allowsBucketAt(level, y)) return;
		var creatureType = com.mite.content.MiteWorldGenSpawning.Type.MONSTER;
		if (!com.mite.content.MiteWorldGenSpawning.canCreatureTypeSpawnAtLocation(creatureType, level,
				sampled.getX(), y, sampled.getZ(), false, null)) return;
		BlockPos spawn = level.getRespawnData().pos();
		int below60 = 0, atLeast60 = 0;
		long time = level.getOverworldClockTime();
		boolean daytime = MiteMoon.isDaytime(level);
		// aci:125：本轮的挂顶布尔在区块循环之前抽取一次（会牵动世界随机源），整轮共用。
		// 实际挂顶落点由 ro 侧窗口消费本值（MiteWorldGenSpawning.birthHangFromCeiling 只负责抽取与缓存）。
		boolean hangBats = com.mite.content.MiteWorldGenSpawning.birthHangFromCeiling(level, deepOnly);
		// aci:147-152：`oi entity_living_data = null;` 声明在 `for (var18 < 3)` 组循环**内部**——每组重置，
		// 组内逐只 spawn 的返回值再喂给下一只（2026-11-12 总测修正：此前放在组循环外，跨组串联）。
		for (int group = 0; group < 3; group++) {
			net.minecraft.world.entity.SpawnGroupData groupData = null;
			int x = sampled.getX(), z = sampled.getZ();
			EntityType<?> selected = null;
			int attempts = 4;
			for (int attempt = 0; attempt < attempts; attempt++) {
				x += random.nextInt(6) - random.nextInt(6);
				z += random.nextInt(6) - random.nextInt(6);
				double[] resultingY = new double[1];
				if (!com.mite.content.MiteWorldGenSpawning.canCreatureTypeSpawnAtLocation(creatureType, level,
						x, y, z, false, resultingY)) continue;
				float px = x + 0.5F, py = (float) resultingY[0], pz = z + 0.5F;
				if (!mite$hostileDistance(level, px, py, pz)) { continue; }
				float dx = px - spawn.getX(), dy = py - spawn.getY(), dz = pz - spawn.getZ();
				if (dx * dx + dy * dy + dz * dz < 576.0F) { continue; }
				if (selected == null) {
					var pick = getRandomSpawnMobAt(level, level.structureManager(), level.getChunkSource().getGenerator(),
							category, random, new BlockPos(x, y, z));
					if (pick.isEmpty()) { break; }
					selected = pick.get().type();
				}
				if (selected == EntityTypes.GHAST && level.getNearestPlayer(px, py, pz, 48.0, false) != null) { continue; }
				Mob mob = mite$createMob(level, selected);
				if (mob == null) { return; }
				// Birth hanging is supplied by the shared ro bridge once its exact interface is available.
				attempts = overworld && mob.getType() == MiteEntities.PHASE_SPIDER ? 64 : 4;
				mob.snapTo(px, py, pz, random.nextFloat() * 360.0F, 0.0F);
				if (overworld && MiteMoon.isBlueMoon(time, true)
						&& level.getBrightness(LightLayer.SKY, BlockPos.containing(mob.getX(), mob.getEyeY(), mob.getZ())) > 0) continue;
				boolean canSpawn = mite$canSpawnMob(level, mob);
				if (mob.getBbWidth() >= 1.0F) {
					if (!canSpawn) { mob.snapTo(px - 0.5F, py, pz, random.nextFloat() * 360.0F, 0.0F); canSpawn = mite$canSpawnMob(level, mob); }
					if (!canSpawn) { mob.snapTo(px + 0.5F, py, pz, random.nextFloat() * 360.0F, 0.0F); canSpawn = mite$canSpawnMob(level, mob); }
					if (!canSpawn) { mob.snapTo(px, py, pz - 0.5F, random.nextFloat() * 360.0F, 0.0F); canSpawn = mite$canSpawnMob(level, mob); }
					if (!canSpawn) { mob.snapTo(px, py, pz + 0.5F, random.nextFloat() * 360.0F, 0.0F); canSpawn = mite$canSpawnMob(level, mob); }
				}
				if (!canSpawn) { continue; }
				if (daytime) {
					if (mob.getType().builtInRegistryHolder().is(EntityTypeTags.UNDEAD) && com.mite.content.MiteOutdoors.isOutdoors(level, BlockPos.containing(px, py, pz))) { return; }
				} else {
					int bound = MiteMoon.isBlueMoon(time) ? 54 : MiteMoon.isBloodMoon(time) ? 2
							: MiteMoon.isFullMoon(time) ? 3 : MiteMoon.isNewMoon(time) ? 6 : 4;
					// The night draw precedes the outdoor query, including indoor successes.
					if (random.nextInt(bound) != 0 && com.mite.content.MiteOutdoors.isOutdoors(level, BlockPos.containing(px, py, pz))) { return; }
				}
				if (y < 60) below60++; else atLeast60++;
				groupData = mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()),
						net.minecraft.world.entity.EntitySpawnReason.NATURAL, groupData);
				level.addFreshEntityWithPassengers(mob);
				spawnCallback.run(mob, chunk);
				// aci:280 uses the spawned entity's bv(); ancient lords inherit the ordinary lord's limit of 1.
				int cap = mob.getType() == EntityTypes.CREEPER || mob.getType() == MiteEntities.INFERNAL_CREEPER ? 2
						: mob.getType() == EntityTypes.GHAST || mob.getType() == MiteEntities.EARTH_ELEMENTAL
						|| mob.getType() == MiteEntities.REVENANT || mob.getType() == MiteEntities.SKELETON_LORD
						|| mob.getType() == MiteEntities.ANCIENT_SKELETON_LORD ? 1 : 4;
				if ((y < 60 ? below60 : atLeast60) >= cap) return;
			}
		}
	}

	@Unique
	private static final Predicate<net.minecraft.world.entity.Entity> mite$alivePlayer =
			e -> e instanceof Player player && !player.isSpectator() && player.isAlive();

	/** aci:17-69 + aci:130-131：该区块是否属于「未被密度门剔除的玩家的 17×17 内部区块」并集。 */
	@Unique
	private static boolean mite$chunkEligible(ServerLevel level, ChunkAccess chunk) {
		// ChunkPos 是 record（x/z 组件私有）⇒ 经 getMinBlockX/Z 取索引，>>4 与原 chunk 索引逐位相等（含负数）。
		int chunkX = chunk.getPos().getMinBlockX() >> 4;
		int chunkZ = chunk.getPos().getMinBlockZ() >> 4;

		for (Player player : level.players()) {
			if (player.isSpectator() || mite$isDensityBlocked(level, player)) continue;

			int dx = chunkX - (net.minecraft.util.Mth.floor(player.getX()) >> 4);
			int dz = chunkZ - (net.minecraft.util.Mth.floor(player.getZ()) >> 4);

			if (Math.abs(dx) < 8 && Math.abs(dz) < 8) {
				return true;
			}
		}

		return false;
	}

	/**
	 * canonical {@code aci:9-15 a(world, cx, cz)}：x/z 为区块内均匀一格，y 为 {@code [0, chunk.h()+16)} 的整数。
	 * R196 的 {@code chunk.h()}（{@code adr:419-423}）是「最高 {@code aqz.u[] > 0} 方块 y+1」；26.3 以
	 * {@code Heightmap.Types.MOTION_BLOCKING} 高度近似，差异只影响 y 的抽取上界（登记为运行期项）。
	 */
	@Unique
	private static BlockPos mite$aciStart(ServerLevel level, ChunkAccess chunk, RandomSource random) {
		int x = chunk.getPos().getMinBlockX() + random.nextInt(16);
		int z = chunk.getPos().getMinBlockZ() + random.nextInt(16);
		int height = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z);

		return new BlockPos(x, random.nextInt(Math.max(1, height + 16)), z);
	}

	@Unique
	private static boolean mite$hostileDistance(ServerLevel level, float x, float y, float z) {
		BlockPos pos = new BlockPos(net.minecraft.util.Mth.floor(x), (int) Math.ceil(y), net.minecraft.util.Mth.floor(z));
		boolean close = (level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)
				|| level.dimension().equals(MitePortalContract.UNDERWORLD_KEY))
				&& level.getNearestPlayer(x, y, z, 24.0, mite$alivePlayer) != null
				&& level.getMaxLocalRawBrightness(pos) == 0 && level.getMaxLocalRawBrightness(pos.above()) == 0;
		return level.getNearestPlayer(x, y, z, close ? 8.0 : 24.0, false) == null;
	}

	@Inject(method = "getMobForSpawn", at = @At("HEAD"), cancellable = true)
	private static void mite$substituteBeforeConstruction(ServerLevel level, EntityType<?> type, CallbackInfoReturnable<Mob> cir) {
		cir.setReturnValue(mite$createMob(level, type));
	}

	/** aci:71-77: exactly one constructor, after the conditional substitution draw. */
	@Unique
	private static Mob mite$createMob(ServerLevel level, EntityType<?> type) {
		if (type == MiteEntities.VAMPIRE_BAT && level.dimension().equals(MitePortalContract.UNDERWORLD_KEY)
				&& level.getRandom().nextInt(6) == 0) type = MiteEntities.GIANT_VAMPIRE_BAT;
		else if (type == MiteEntities.LONGDEAD && level.getRandom().nextInt(6) == 0) type = MiteEntities.LONGDEAD_GUARDIAN;
		try {
			return type.create(level, net.minecraft.world.entity.EntitySpawnReason.NATURAL) instanceof Mob mob ? mob : null;
		} catch (Exception exception) { com.mite.MiteMod.LOGGER.error("[mite] spawn entity construction failed", exception); return null; }
	}

	/** Shared instance gate; natural aci always requests the light check. */
	@Unique
	private static boolean mite$canSpawnMob(ServerLevel level, Mob mob) {
		return MiteWorldGenSpawning.canR196MobSpawn(level, mob, true);
	}


	@Unique
	private static boolean mite$isDensityBlocked(ServerLevel level, Player player) {
		long now = level.getGameTime();
		Map<UUID, Boolean> players = mite$densityBlocked.computeIfAbsent(level, ignored -> new HashMap<>());
		long[] tick = mite$densityTick.get(level);
		if (tick == null || tick[0] != now) {
			players.clear();
			if (tick == null) mite$densityTick.put(level, new long[] { now }); else tick[0] = now;
			// aci setEligibleChunks snapshots every player's density before any chunk is populated.
			for (Player other : level.players()) {
				players.put(other.getUUID(), com.mite.content.MiteSpawnCap.nearbyHostiles(level, other)
						> com.mite.content.MiteSpawnCap.playerDensityLimit(level, other));
			}
		}
		Boolean cached = players.get(player.getUUID());
		if (cached != null) return cached;
		boolean blocked = com.mite.content.MiteSpawnCap.nearbyHostiles(level, player)
				> com.mite.content.MiteSpawnCap.playerDensityLimit(level, player);
		players.put(player.getUUID(), blocked);
		return blocked;
	}


	/**
	 * R196 js:565-686: one shared selector for natural spawning and sleeping ambush.
	 *
	 * <p>A-22（2026-11-06）：canonical 只在 **{@code oh.a}(MONSTER)** 上调用 {@code getSuitableCreature}
	 * （{@code aci:189}、{@code js:371}）；动物/水生/环境类别走 R196 的另一条（区块人口生成）路径，
	 * 不经该 16 次重抽选择器。此前本注入对**所有**类别无条件生效，使非怪物类别也在同一 pos 上被
	 * R196 选择器重抽 16 次（多消耗 RNG、且以 R196 门控替换宿主语义），故限定为 MONSTER。
	 */
	@Inject(method = "getRandomSpawnMobAt", at = @At("HEAD"), cancellable = true)
	private static void mite$r196SuitableCreature(ServerLevel level, StructureManager structureManager,
			ChunkGenerator generator, MobCategory mobCategory, RandomSource random, BlockPos pos,
			CallbackInfoReturnable<java.util.Optional<MobSpawnSettings.SpawnerData>> cir) {
		// 2026-11-12：环境类（oh.c）在 R196 也经 aci.trySpawningPeacefulMobs:357 调 getSuitableCreature，
		// 吸血蝙蝠 y<=48 / 夜翼 y<=32（主世界，血月除外）的深度门（js:608-611/632-635）必须生效，否则会刷在地表。
		if (mobCategory != MobCategory.MONSTER && mobCategory != MobCategory.AMBIENT) {
			return;
		}
		java.util.Optional<MobSpawnSettings.SpawnerData> suitable =
				MiteWorldGenSpawning.getSuitableCreature(level, structureManager, generator, mobCategory, random, pos);
		// Preserve the original table entry: canSpawnMobAt checks SpawnerData equality,
		// including count(). Replacing it by ConstantInt(4) made every bat fail membership.
		cir.setReturnValue(suitable);
	}

	/** aci:333,362-364: attempt limit, NOT a replacement spawn-table entry. */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(
			method = "spawnCategoryForPosition(Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/NaturalSpawner$SpawnPredicate;Lnet/minecraft/world/level/NaturalSpawner$AfterSpawnCallback;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/MobSpawnSettings$SpawnerData;count()Lnet/minecraft/util/valueproviders/IntProvider;"),
			require = 1, expect = 1, allow = 1)
	private static net.minecraft.util.valueproviders.IntProvider mite$ambientAttemptLimit(
			MobSpawnSettings.SpawnerData data,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<net.minecraft.util.valueproviders.IntProvider> original,
			@com.llamalad7.mixinextras.sugar.Local(argsOnly = true) MobCategory category,
			@com.llamalad7.mixinextras.sugar.Local(argsOnly = true) ServerLevel level) {
		if (category != MobCategory.AMBIENT) return original.call(data);
		int attempts = 4;
		if (data.type() == MiteEntities.VAMPIRE_BAT && level.getRandom().nextInt(4) == 0) {
			attempts = 4 + level.getRandom().nextInt(5);
		}
		return net.minecraft.util.valueproviders.ConstantInt.of(attempts);
	}

	/** ro:317-347 is an INSTANCE gate (entity RNG, no ground whitelist).
	 * Run it once, after substitution/construction; the modern static gate otherwise
	 * demands BATS_SPAWNABLE_ON beneath an airborne bat and consumes world RNG. */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "isValidSpawnPostitionForType",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/SpawnPlacements;checkSpawnRules(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/world/entity/EntitySpawnReason;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)Z"),
			require = 1, expect = 1, allow = 1)
	private static boolean mite$deferBatSpeciesGate(EntityType<?> type,
			net.minecraft.world.level.ServerLevelAccessor level, net.minecraft.world.entity.EntitySpawnReason reason,
			BlockPos pos, RandomSource random,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Boolean> original) {
		if (type == EntityTypes.BAT || type == MiteEntities.VAMPIRE_BAT
				|| type == MiteEntities.GIANT_VAMPIRE_BAT || type == MiteEntities.NIGHTWING) return true;
		return original.call(type, level, reason, pos, random);
	}

	@Inject(method = "isValidPositionForMob", at = @At("HEAD"), cancellable = true)
	private static void mite$batInstanceSpawnGate(ServerLevel level, Mob mob, double nearestPlayerDistanceSqr,
			CallbackInfoReturnable<Boolean> cir) {
		if (mob instanceof net.minecraft.world.entity.ambient.Bat) {
			cir.setReturnValue(!(nearestPlayerDistanceSqr > mob.getType().getCategory().getDespawnDistance()
					* mob.getType().getCategory().getDespawnDistance() && mob.removeWhenFarAway(nearestPlayerDistanceSqr))
					&& MiteWorldGenSpawning.canR196MobSpawn(level, mob, true));
		}
	}
	/**
	 * FS-SPAWN-03：自然刷怪的**地面/材质白名单**（canonical {@code aci.canCreatureTypeSpawnAtLocation:506-557}）。
	 *
	 * <p>现代 {@code NaturalSpawner.isValidSpawnPostitionForType:256} 用 {@code SpawnPlacements.isSpawnPositionOk}
	 * （每个实体类型自带的 {@code SpawnPlacementType}），与 R196 的**按类别材质表**完全不同：
	 * <pre>
	 * aci:485-504 canCreatureTypeSpawnOn(type, block, meta, initial):
	 *   怪物→true；空气→false；水生物→方块材质必须是水；bedrock/mantleOrCore/mycelium/蘑菇块→false；
	 *   动物→必须 grass；其余→snow|waterlily|台阶|楼梯|isTopFlatAndSolid
	 * aci:506-557 canCreatureTypeSpawnAtLocation(type, world, x, y, z, initial, resulting_y):
	 *   y&lt;1→false；isAlwaysSolidStandardFormCube→false；lava→false；
	 *   水生物→本格（且下方）是水；怪物→本格空气；其余走"非 solid 且非 snow/lily ⇒ 看下方"的双分支
	 * </pre>
	 *
	 * <p>端口把该谓词实现一次（{@link com.mite.content.MiteWorldGenSpawning#canCreatureTypeSpawnAtLocation}），
	 * 世界生成期与自然刷怪共用。这里按 {@code EntityType.getCategory()} 映射到 R196 的四个类别；
	 * 现代多出的类别（{@code WATER_AMBIENT}/{@code AXOLOTLS}/{@code UNDERGROUND_WATER_CREATURE}/{@code MISC}）
	 * R196 没有对应语义 ⇒ 保留现代谓词（登记）。
	 *
	 * <p><b>{@code resulting_y} 本处传 null</b>（只做"能否生成"判定，位置由现代刷怪流程决定）；
	 * "下半砖顶面 resulting_y 被压制"属另一条（FS-WORLD-04）。
	 */
	@Redirect(
			method = "isValidSpawnPostitionForType",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/SpawnPlacements;isSpawnPositionOk(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z"
			)
	)
	private static boolean mite$r196SpawnPositionOk(EntityType<?> type,
			net.minecraft.world.level.LevelReader reader, BlockPos pos) {
		com.mite.content.MiteWorldGenSpawning.Type r196Type = mite$r196CreatureType(type.getCategory());

		if (r196Type == null) {
			return net.minecraft.world.entity.SpawnPlacements.isSpawnPositionOk(type, reader, pos);
		}

		return com.mite.content.MiteWorldGenSpawning.canCreatureTypeSpawnAtLocation(r196Type, reader,
				pos.getX(), pos.getY(), pos.getZ(), false, null);
	}

	/** R196 {@code oh} 四类 ↔ 现代 {@code MobCategory}。 */
	@Unique
	private static com.mite.content.MiteWorldGenSpawning.Type mite$r196CreatureType(MobCategory category) {
		return switch (category) {
			case MONSTER -> com.mite.content.MiteWorldGenSpawning.Type.MONSTER;
			case CREATURE -> com.mite.content.MiteWorldGenSpawning.Type.ANIMAL;
			case AMBIENT -> com.mite.content.MiteWorldGenSpawning.Type.AMBIENT;
			case WATER_CREATURE -> com.mite.content.MiteWorldGenSpawning.Type.AQUATIC;
			default -> null;
		};
	}

	/**
	 * FS-WORLD-04：恢复 R196 的 **resulting_y**（`aci:536-555` 的 `resulting_y_pos[0] = y ± 1 + blockBounds.maxY + 0.005`）。
	 *
	 * <p>现代 {@code NaturalSpawner:201} 直接 `mob.snapTo(xx, yStart, zz, …)`，`yStart` 是**整数**方块 Y
	 * ⇒ 站在下半砖（碰撞盒 maxY = 0.5）顶面时，脚底比 R196 高 0.5 格（表现为"半砖顶面生成被压制/悬空"）。
	 * R196 在判定通过时会把 `resulting_y` 回填为 `方块顶面 + 0.005`，实体脚底正好贴住半砖顶。
	 *
	 * <p>做法：先按 R196 谓词在同一整数 Y 上再算一次 `resulting_y`；谓词为真则用该浮点 Y，否则保持原值。
	 * （等价于 `aci:551-555` 的"solid/snow/lily 分支"与 `aci:536-542` 的"看下方"分支。）
	 *
	 * <p><b>作用域（W08 判 DEAD-INJECTION 后的复核结论）</b>：canonical 的 resulting_y 是**每次生成都算**，
	 * 不是只算某一支——敌对例程 `aci:159-166` 算出 `pos_y` 后用于 `aci:220` 与四向 ±0.5 重试
	 * `aci:234/239/244/249`；和平/动物例程 `aci:338-345` 同样算出 `pos_y` 后用于 `aci:383`；
	 * `aci:463/467`（敌对深/浅）与 `aci:472/477`（和平/动物）分别走这两条例程。
	 * 因此本注入**不能删**：它只对 {@code MobCategory.MONSTER} 不可达（同文件 `:89-90` 已对该类别整段
	 * {@code ci.cancel()} 改走 {@code mite$hostilePass}，那条路径在 `:143-146` 用同一谓词回填
	 * {@code py = (float) resultingY[0]}，并在 `:161`、`:166-169` 自行 {@code snapTo}），
	 * 对 CREATURE / AMBIENT / WATER_CREATURE 等类别仍然可达，且是本文件唯一的 R196 落点来源
	 * （宿主 `NaturalSpawner:201` 对所有类别都只把整数 {@code yStart} 交给 `Mob.snapTo`）。
	 * 两条路径共用 {@code canCreatureTypeSpawnAtLocation} 的 resulting_y 计算，规则只有一份。
	 */
	@Redirect(
			method = "spawnCategoryForPosition(Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/NaturalSpawner$SpawnPredicate;Lnet/minecraft/world/level/NaturalSpawner$AfterSpawnCallback;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;snapTo(DDDFF)V")
	)
	private static void mite$r196ResultingY(Mob mob, double x, double y, double z, float yRot, float xRot) {
		if (mob.getType().getCategory() == MobCategory.MONSTER) {
			// 敌对生成已由 :89-90 的 cancel 改走 mite$hostilePass，resulting_y 在那里回填；
			// 这里保持纯宿主落点，避免两条路径同时对同一只怪改写 Y。
			mob.snapTo(x, y, z, yRot, xRot);
			return;
		}

		com.mite.content.MiteWorldGenSpawning.Type type = mite$r196CreatureType(mob.getType().getCategory());

		if (type != null) {
			double[] resultingY = new double[1];

			if (com.mite.content.MiteWorldGenSpawning.canCreatureTypeSpawnAtLocation(type, mob.level(),
					net.minecraft.util.Mth.floor(x), net.minecraft.util.Mth.floor(y), net.minecraft.util.Mth.floor(z), false, resultingY)) {
				mob.snapTo(x, resultingY[0], z, yRot, xRot);
				return;
			}
		}

		mob.snapTo(x, y, z, yRot, xRot);
	}
}
