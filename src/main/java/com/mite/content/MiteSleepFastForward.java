package com.mite.content;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * R196 js:336-563: sleep simulation, uninitialized single-mob ambush candidates and path placement.
 * Host path generation and line-of-sight shape policies require separate canonical comparison;
 * their presence here is not a claim of runtime verification.
 */
public final class MiteSleepFastForward {
	private MiteSleepFastForward() {
	}

	/** {@code abw.java:1647-1649}。 */
	public static final int TIME_OF_SUNRISE = 5000;
	/** {@code abw.java:1659-1661}。 */
	public static final int TIME_OF_SLEEPING = 21000;
	/** {@code abw.java:1667-1669 getAdjustedTimeOfDay}。 */
	public static int adjustedTimeOfDay(ServerLevel level) {
		return (int) ((level.getOverworldClockTime() + 6000L) % 24000L);
	}

	/** {@code abw.java:1671-1674 getTimeTillSunrise}。 */
	public static int timeTillSunrise(ServerLevel level) {
		int timeOfDay = adjustedTimeOfDay(level);
		return timeOfDay < TIME_OF_SUNRISE ? TIME_OF_SUNRISE - timeOfDay : TIME_OF_SUNRISE - timeOfDay + 24000;
	}

	/** {@code js.java:187} 的夜间窗：{@code adjusted < sunrise-1000 || adjusted >= sleeping}。 */
	public static boolean inSleepWindow(ServerLevel level) {
		int timeOfDay = adjustedTimeOfDay(level);
		return timeOfDay < TIME_OF_SUNRISE - 1000 || timeOfDay >= TIME_OF_SLEEPING;
	}

	/** 返回 R196 的 {@code ticks_slept == ticks}（= 是否整夜睡满）。 */
	public static boolean runSleepTicks(ServerLevel level, int ticks) {
		int ticksSlept = 0;
		boolean playerWokeUp = false;

		for (; ticksSlept < ticks && !playerWokeUp; ticksSlept++) {
			for (ServerPlayer player : level.players()) {
				if (player.isSpectator() || !player.isAlive()) {
					continue; // isGhost / 死亡
				}

				player.getFoodData().tick(player); // js:504 `player.bq.onUpdate(player)`

				if (!hasFoodEnergy(player)) {
					player.stopSleepInBed(true, true); // wakeUpPlayer(true, null)
					player.sendSystemMessage(Component.translatable("tile.bed.wakeHungry"), false);
					playerWokeUp = true;
				} else if (!player.isSleeping()) { // js:509（R196 isSleeping = conscious==sleeping）
					playerWokeUp = true;
				}
			}

			if (!playerWokeUp && level.getRandom().nextInt(1000) == 0) { // js:515 `this.s.nextInt(1000)`
				playerWokeUp = tryWakeByMob(level);
			}
		}

		if (ticksSlept == ticks && !playerWokeUp && ticksSlept >= 6000) { // js:544-550
			for (ServerPlayer player : level.players()) {
				if (player.isSpectator() || !player.isAlive() || !player.isSleeping()) {
					continue;
				}

				MiteAchievementGrant.grant(player,
						MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 117)); // kp.wellRested
			}
		}

		advanceTotalWorldTime(level, ticksSlept); // js:552

		if (ticksSlept >= 1000) { // js:553-559 of.aK() = 清空全部药水效果
			for (ServerPlayer player : level.players()) {
				if (player.isSpectator() || !player.isAlive() || !player.isSleeping()) {
					continue;
				}

				player.removeAllEffects();
			}
		}

		// js:561 / abw:3313-3324: reset current strengths, not just the daily event cache.
		if (net.minecraft.world.level.Level.OVERWORLD.equals(level.dimension())) {
			long time = level.getOverworldClockTime();
			MiteWeather.Event event = MiteWeather.eventAt(level, time);
			com.mite.mixin.LevelAccessor access = (com.mite.mixin.LevelAccessor) (Object) level;
			float rain = event == null ? 0.0F : 1.0F;
			float thunder = event != null && event.isStormingAt(time) ? 1.0F : 0.0F;
			boolean wasRaining = level.isRaining();
			access.mite$setRainLevel(rain);
			access.mite$setThunderLevel(thunder);
			// Host protocol adapter: immediate strength reset must reach existing clients.
			for (ServerPlayer player : level.players()) {
				if (wasRaining != level.isRaining()) {
					player.connection.send(new net.minecraft.network.protocol.game.ClientboundGameEventPacket(
						level.isRaining() ? net.minecraft.network.protocol.game.ClientboundGameEventPacket.START_RAINING
							: net.minecraft.network.protocol.game.ClientboundGameEventPacket.STOP_RAINING, 0.0F));
				}
				player.connection.send(new net.minecraft.network.protocol.game.ClientboundGameEventPacket(
					net.minecraft.network.protocol.game.ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, rain));
				player.connection.send(new net.minecraft.network.protocol.game.ClientboundGameEventPacket(
					net.minecraft.network.protocol.game.ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, thunder));
			}
		}
		return ticksSlept == ticks;
	}

	/** R196 {@code abw.java:5178-5180 advanceTotalWorldTime} = {@code setTotalWorldTime(I() + ticks)}。 */
	private static void advanceTotalWorldTime(ServerLevel level, long ticks) {
		MiteDimensionLevelData.setTime(level, level.getGameTime() + ticks);
	}

	private static boolean hasFoodEnergy(ServerPlayer player) {
		return !(player.getFoodData() instanceof com.mite.food.MiteFoodData food) || food.mite$stats().hasFoodEnergy();
	}

	/** js:515-541; the candidate is initialized/published only after path testing and the final 1/2 draw. */
	private static boolean tryWakeByMob(ServerLevel level) {
		WakeTarget existing = pathNearbyMobToRandomSleepingPlayer(level);
		ServerPlayer playerToWake = existing == null ? null : existing.player();
		Mob wakeCause = existing == null ? null : existing.mob();
		if (playerToWake == null) {
			ServerPlayer player = randomNonGhostPlayer(level);
			if (player != null && player.getSleepingPos().isPresent()) {
				BlockPos bed = player.getSleepingPos().orElseThrow();
				Mob mob = tryPlaceNewSuitableMob(level, net.minecraft.util.Mth.floor(player.getX()),
						net.minecraft.util.Mth.floor(player.getY()), net.minecraft.util.Mth.floor(player.getZ()), 8, 48);
				if (mob != null) {
					MiteDespawnCounter.refresh(mob, -2400);
					if (tryPathMobToSleepingPlayer(level, mob, bed, 32)) {
						playerToWake = player;
						wakeCause = mob;
					}
					if (playerToWake != null || level.getRandom().nextInt(2) == 0) {
						mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()),
								net.minecraft.world.entity.EntitySpawnReason.NATURAL, null);
						level.addFreshEntity(mob);
					}
				}
			}
		}
		if (playerToWake == null) return false;
		wakeCause.clearFire(); // nn.B:637-638, after initialize/add in js:527-536.
		MiteSleepWakePayload.wake(playerToWake, wakeCause);
		playerToWake.sendSystemMessage(Component.translatable("tile.bed.wakeMobs"), false);
		return true;
	}

	private record WakeTarget(ServerPlayer player, Mob mob) { }

	/** abw:5788-5806, including its fixed 100-candidate boundary. */
	private static ServerPlayer randomNonGhostPlayer(ServerLevel level) {
		ServerPlayer[] candidates = new ServerPlayer[100];
		int count = 0;
		for (ServerPlayer player : level.players()) {
			if (!player.isSpectator() && !(player.getHealth() <= 0.0F)) candidates[count++] = player;
		}
		return count == 0 ? null : candidates[level.getRandom().nextInt(count)];
	}

	/** js:411-447: collect only canonical th instances around the player's actual AABB. */
	private static WakeTarget pathNearbyMobToRandomSleepingPlayer(ServerLevel level) {
		ServerPlayer player = randomNonGhostPlayer(level);
		if (player == null || player.getSleepingPos().isEmpty()) return null;
		BlockPos bed = player.getSleepingPos().orElseThrow();
		List<Mob> mobs = List.of();
		int distance = 0;
		while (distance < 64) {
			distance += 16;
			mobs = level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(distance, distance / 4, distance),
					mob -> mob instanceof Enemy || mob instanceof MiteEarthElemental || mob instanceof MiteHellhound
							|| mob.getType() == EntityTypes.ENDER_DRAGON);
			if (mobs.size() >= 16) break;
		}
		boolean[] tried = new boolean[mobs.size()];
		int attempts = Math.min(mobs.size(), 16);
		for (int attempt = 0; attempt < attempts; attempt++) {
			int index = level.getRandom().nextInt(mobs.size());
			if (tried[index]) continue;
			Mob mob = mobs.get(index);
			if (mob.tickCount > 0
					&& !(mob instanceof net.minecraft.world.entity.monster.Enderman)
					&& tryPathMobToSleepingPlayer(level, mob, bed, distance)) return new WakeTarget(player, mob);
			tried[index] = true;
		}
		return null;
	}

	/** {@code js:449-495 tryPathMobToSleepingPlayer}。 */
	private static boolean tryPathMobToSleepingPlayer(ServerLevel level, Mob mob, BlockPos bed, int maxPathLength) {
		PathNavigation navigation = mob.getNavigation();
		Path path = navigation.createPath(bed, 0, maxPathLength);

		if (path == null) {
			return false;
		}

		BlockPos end = path.getEndNode().asBlockPos(); // js:458-461：末点与床距离² ≤ 2.0

		if (end.distSqr(bed) > 2.0) {
			return false;
		}

		// js:463-494：从路径末 8 点起找第一个能看到床上玩家的点；找不到就退回起点索引那个点，
		// 然后把 mob 直接移到该点（不是 moveTo 走过去）。
		int pathPointIndex = Math.max(path.getNodeCount() - 8, 0);
		Vec3 bedEye = new Vec3(bed.getX() + 0.5F, bed.getY() + 1.5F, bed.getZ() + 0.5F);
		BlockPos chosen = null;

		for (int i = pathPointIndex; i < path.getNodeCount(); i++) {
			BlockPos point = path.getNode(i).asBlockPos();
			Vec3 eyes = new Vec3(point.getX() + 0.5F, point.getY() + mob.getEyeHeight(), point.getZ() + 0.5F);

			if (level.clip(new ClipContext(eyes, bedEye, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob))
					.getType() == HitResult.Type.MISS) {
				chosen = point;
				break;
			}
		}

		if (chosen == null) {
			chosen = path.getNode(pathPointIndex).asBlockPos();
		}

		double targetY = chosen.getY();
		BlockPos below = chosen.below();
		VoxelShape belowShape = level.getBlockState(below).getShape(level, below);

		if (!belowShape.isEmpty()) {
			targetY = chosen.getY() - 1.0 + belowShape.max(net.minecraft.core.Direction.Axis.Y);
		}

		mob.snapTo(chosen.getX() + 0.5F, targetY, chosen.getZ() + 0.5F, mob.getYRot(), mob.getXRot()); // js:485-491
		return true;
	}

	/**
	 * {@code js:336-397 tryPlaceNewSuitableMob}：位置扫描按 canonical（{@link MiteRngTables} 三次取数 / 16 次尝试 /
	 * y 上下各 8 格调整），生物选择交给已按 R196 改写的 {@link NaturalSpawner}。
	 */
	private static Mob tryPlaceNewSuitableMob(ServerLevel level, int x, int y, int z, int minDistance,
			int maxDistance) {
		int minDistanceSq = minDistance * minDistance;
		int maxDistanceSq = maxDistance * maxDistance;
		MiteRngTables rng = MiteRngTables.shared(level);
		int randomNumberIndex = level.getRandom().nextInt(); // js:339 `this.s.nextInt()`

		for (int attempt = 0; attempt < 16; attempt++) {
			randomNumberIndex++;
			int dx = rng.intMax[randomNumberIndex & 32767] % (maxDistance * 2 + 1) - maxDistance;
			int dy = rng.int7Minus3[++randomNumberIndex & 32767];
			randomNumberIndex++;
			int dz = rng.intMax[randomNumberIndex & 32767] % (maxDistance * 2 + 1) - maxDistance;
			int trialX = x + dx;
			int trialY = y + dy;
			int trialZ = z + dz;

			for (int i = 0; i < 8 && isAirOrPassable(level, trialX, trialY - 1, trialZ); i++) {
				trialY--;
			}

			for (int i = 0; i < 8 && !isAirOrPassable(level, trialX, trialY, trialZ); i++) {
				trialY++;
			}

			double distanceSqToNearestPlayer = nearestPlayerDistanceSq(level, trialX, trialY, trialZ);

			if (distanceSqToNearestPlayer < minDistanceSq || distanceSqToNearestPlayer > maxDistanceSq) {
				continue;
			}

			if (!level.hasChunkAt(new BlockPos(trialX, trialY - 1, trialZ))
					|| !level.hasChunkAt(new BlockPos(trialX, trialY, trialZ))
					|| !level.hasChunkAt(new BlockPos(trialX, trialY + 1, trialZ))
					|| isAirOrPassable(level, trialX, trialY - 1, trialZ, true)
					|| !isAirOrPassable(level, trialX, trialY, trialZ)
					|| !isAirOrPassable(level, trialX, trialY + 1, trialZ)) continue;
			BlockPos lightPos = new BlockPos(trialX, trialY, trialZ);
			float brightness = r196Brightness(level, lightPos);
			if (MiteOutdoors.isOutdoors(level, lightPos) ? brightness > 0.4F : brightness > 0.1F) continue;
			double[] resultingY = new double[1];
			if (!MiteWorldGenSpawning.canCreatureTypeSpawnAtLocation(MiteWorldGenSpawning.Type.MONSTER,
					level, trialX, trialY, trialZ, false, resultingY)) continue;
			var selected = MiteWorldGenSpawning.getSuitableCreature(level, level.structureManager(),
					level.getChunkSource().getGenerator(), net.minecraft.world.entity.MobCategory.MONSTER,
					level.getRandom(), lightPos);
			if (selected.isEmpty() || isExcludedSleepAmbush(selected.get().type())) continue;
			var entity = selected.get().type().create(level, net.minecraft.world.entity.EntitySpawnReason.NATURAL);
			if (!(entity instanceof Mob mob)) continue;
			mob.snapTo(trialX + 0.5F, resultingY[0], trialZ + 0.5F, level.getRandom().nextFloat() * 360.0F, 0.0F);
			if (MiteWorldGenSpawning.canR196MobSpawn(level, mob, false)) return mob;
		}

		return null;
	}

	/** js:373-378 excludes Enderman, classic slime and the four gelatinous cubes before construction. */
	private static boolean isExcludedSleepAmbush(net.minecraft.world.entity.EntityType<?> type) {
		return type == EntityTypes.ENDERMAN || type == EntityTypes.SLIME
				|| type == MiteEntities.JELLY || type == MiteEntities.BLOB
				|| type == MiteEntities.OOZE || type == MiteEntities.PUDDING;
	}

	private static boolean isAirOrPassable(ServerLevel level, int x, int y, int z) {
		return isAirOrPassable(level, x, y, z, false);
	}

	/** abw:5537-5552: passability is block solidity, and false excludes liquids. */
	private static boolean isAirOrPassable(ServerLevel level, int x, int y, int z, boolean includeLiquid) {
		if (y < 0 || y > 255) return true;
		BlockPos pos = new BlockPos(x, y, z);
		if (!level.hasChunkAt(pos)) return false;
		var state = level.getBlockState(pos);
		return state.isAir() || ((includeLiquid || !state.liquid()) && !state.isSolid());
	}

	/** abw.q:1635-1637 with provider aei:57-69 / aej:17-23 light tables. */
	private static float r196Brightness(ServerLevel level, BlockPos pos) {
		int light = level.getMaxLocalRawBrightness(pos);
		boolean nether = level.dimension().equals(net.minecraft.world.level.Level.NETHER);
		float ambient = nether ? 0.1F : 0.0F;
		float inverse = 1.0F - light / 15.0F;
		float brightness = (1.0F - inverse) / (inverse * 3.0F + 1.0F) * (1.0F - ambient) + ambient;
		if (!nether && light > 0 && light < 15) brightness -= 0.001F * (15 - light);
		return brightness;
	}

	/** abw:5098-5114; integer deltas choose its FLOAT three-axis overload. */
	private static double nearestPlayerDistanceSq(ServerLevel level, int x, int y, int z) {
		double nearest = Double.MAX_VALUE;
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator()) continue;
			float dx = x - net.minecraft.util.Mth.floor(player.getX());
			float dy = y - net.minecraft.util.Mth.floor(player.getY());
			float dz = z - net.minecraft.util.Mth.floor(player.getZ());
			double distance = dx * dx + dy * dy + dz * dz;
			if (distance < nearest) nearest = distance;
		}
		return nearest > 65536.0 ? Double.MAX_VALUE : nearest;
	}
}
