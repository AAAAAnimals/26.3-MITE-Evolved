package com.mite.content;

import java.util.List;

import com.mite.MiteMod;
import com.mite.mixin.ChunkMapAccessor;
import com.mite.mixin.LevelAccessor;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * R196 区块时间快进（世界回补）**回补执行体**——canonical {@code js.tickBlocksInFastForward():901-931}
 * （遍历已加载区块、服务器负载门、{@code fast_forwarding} 置位/复位）与
 * {@code js.tickBlocksInFastForward(adr):760-899}（逐区块书签/回放本体）。
 *
 * <p>接线步骤 ②④⑤（用户 2026-10-13 点名实现；跳过门裁决**恒 false = 一律回补**）。注入点见
 * {@link com.mite.mixin.MiteTimeForwardingTickMixin}（{@code ServerLevel.tick} 于
 * {@code getChunkSource().tick(...)} 之前，对齐 R196「区块提供器 tick(208) → 快进(209) → 常规方块随机刻(228)」相对次序）。
 *
 * <h2>登记（适配/近似——须逐条核对，未游戏验证）</h2>
 * <ul>
 *   <li><b>已加载区块集合</b>：R196 {@code this.G}（区块提供器已加载集合）→ 端口 {@code ChunkMap.visibleChunkMap}
 *       中 {@code ChunkHolder.getTickingChunk() != null} 者（现代无 public 全量集合）。</li>
 *   <li><b>世界级 LCG {@code this.k}</b>：以现代 {@code Level.randValue} 承载（同一 {@code k*3+1013904223} 结构、
 *       同为 int 回绕、同由常规随机刻消费）→ 回放/常规刻共享同一序列。</li>
 *   <li><b>总世界时间</b>：{@code abw.I():5190-5192} 与 {@code getOverworldClockTime()} 在四个 canonical 维度
 *       均读取同一个 {@link MiteDimensionLevelData}；回放游标与 finally 还原调用同一真实 setter，
 *       不碰宿主 ServerClockManager、不广播回放段时间。</li>
 *   <li><b>服务器负载 {@code getLoadOnServer()}</b>：R196 {@code ms_taken_for_last_100_ticks/5000}
 *       → 端口 {@code getAverageTickTimeNanos()/5.0E7F}；R196 {@code w<100 → -1} 以 {@code getTickCount()<100} 表达。</li>
 *   <li><b>天光重算 {@code chunk.updateSkylight(false)}</b>：端口 {@code ThreadedLevelLightEngine.lightChunk(chunk,false)}
 *       （异步；R196 为同步重算）——见 {@link #lightChunk}。</li>
 *   <li><b>昼夜/天气回放</b>：R196 临时 {@code setTotalWorldTime(last)} + 保存/还原 {@code m,n,o,p,j}
 *       → 端口临时 {@code ServerLevelData.setGameTime(last)} + 直接读写 {@code Level} 的
 *       {@code oRainLevel/rainLevel/oThunderLevel/thunderLevel/skyDarken}（accessor）；
 *       同步刷新 W07R196Light 的湿/干天光缓存，还原置于 finally。</li>
 *   <li><b>{@code isPrecipitating(false)}</b>：模拟段内 R196 会因时间回拨而经
 *       {@code updateWeatherFlags} 重算为「该段时刻有无天气事件」→ 端口段内以 {@code eventAt(level,cursor)!=null} 表达；
 *       非模拟段以 {@code level.isRaining()} 近似（登记）。</li>
 *   <li><b>{@code isBloodMoon24HourPeriod()}</b>：端口 {@code MiteMoon.isBloodMoon(time)}（登记：端口日序口径 +6000 偏移差异见 MiteMoon）。</li>
 *   <li><b>{@code this.a(1.0F)} 天光</b>：端口 {@code MiteTimeForwarding.skylightSubtracted}（含 {@code aei.a} 天球角）。</li>
 *   <li><b>顶层列雪/冰</b>：R196 {@code h(x,z)} 高度图 → {@code MiteLakeWorldAdapter.getHeight}（既有 S1-062 口径）；写入 flags=2。</li>
 *   <li><b>降水群系门 {@code acq.canSpawnLightningBolt}</b>：端口 {@code biome.hasPrecipitation() && (warmEnoughToRain || 血月)}。</li>
 *   <li><b>雪压植物 {@code placeSnowfallAt}</b>：{@code js:934-937} 只对**作物（{@code anr}）与瓜茎（{@code aqq}）**
 *       走 {@code setSnowedUpon()} 掉落 → 端口 {@code MiteCropSnowfall.harvestCrop/harvestStem}（其余方块只放雪层）。</li>
 *   <li><b>{@code js:925-927}（{@code getEarliestMITEReleaseRunIn() < 105 → server.p()}）</b>：**已接**（O-145/10-01）。
 *       {@code p()} = 停机；端口无 release 元数据 ⇒ {@link #earliestMiteReleaseRunIn()} 恒 196，分支恒定假（不停机）。
 *       旧档不得因此被停服，见 {@link #maybeHaltForAncientWorld}。</li>
 * </ul>
 */
public final class MiteTimeForwardingRuntime {
	private MiteTimeForwardingRuntime() {
	}

	/** canonical {@code js:901-931}：每 tick 对该维度全部已加载区块执行回补（含负载门与 {@code fast_forwarding} 置位）。 */
	public static void tickBlocksInFastForward(ServerLevel level) {
		if (MiteTimeForwarding.shouldTimeForwardingBeSkipped(isStandalone(level), isOverworld(level))) {
			return; // canonical js:153-155 跳过门（-ntf / 锦标赛 / 独立服主世界）
		}

		// #42 锦标赛禁移植 → is.isTournamentThatPreventsTimeForwarding() 恒 false，canonical 外层门无分支。
		float serverLoad = getLoadOnServer(level);
		MiteFastForwarding.setFastForwarding(level, true);

		long catchUpStart = System.nanoTime();

		try {
			if (serverLoad < 0.5F) {
				for (LevelChunk chunk : loadedChunks(level)) {
					if (shouldAbortCatchUp(level, catchUpStart)) {
						return;
					}

					tickChunk(level, chunk, catchUpStart);
				}
			} else {
				int tickOfDay = (int) (level.getGameTime() % 24000L);
				int modulus = (int) ((serverLoad - 0.29F) * 10.0F);

				for (LevelChunk chunk : loadedChunks(level)) {
					if (shouldAbortCatchUp(level, catchUpStart)) {
						return;
					}

					if (++tickOfDay % modulus == 0) {
						tickChunk(level, chunk, catchUpStart);
					}
				}
			}
		} finally {
			// canonical js:924-927（原文）：
			//   if (this.x.getEarliestMITEReleaseRunIn() < 105) {
			//      this.a.p();          // this.a = MinecraftServer；p() = 停机
			//   }
			//   this.fast_forwarding = false;
			maybeHaltForAncientWorld(level.getServer());
			MiteFastForwarding.setFastForwarding(level, false);
		}
	}

	/** 单个 tick 内允许用于回补的墙钟上限；R196 正常回补是每区块 0~1 tick，远低于此。 */
	private static final long CATCH_UP_BUDGET_NANOS = 1_000_000_000L;
	private static long lastAbortLogNanos;

	/**
	 * 上机缺陷 #3（2026-10-22）**兜底**：回补循环绝不能把关服/停服拖死。
	 *
	 * <p>R196 的 {@code js:760-899} 本身没有时间预算（只按「离玩家距离」限 250~8000 tick/区块），
	 * 但端口跑在现代方块随机刻上，单 tick 成本远高于 1.6.4；一旦书签落后（例如长时间暂停/跨维度/异常档），
	 * 一个 tick 内可能出现 8000 × N 区块的回放，服务端线程几分钟不返回 —— 此时客户端
	 * {@code halt(true)} 的 {@code join} 会一直等，日志就停在退出前最后一行（缺陷 #3 的现场）。
	 *
	 * <p>这里只在**异常情形**下中止本 tick 的剩余回补：① 线程被中断/服务端已不在运行（关服中）；
	 * ② 单 tick 回补超过 1 s。中止后该区块书签按已回放进度前移（语义不丢，剩余部分下一 tick 继续），
	 * 并打一条 WARN 说明丢弃量。正常游玩下永不该触发。
	 */
	private static boolean shouldAbortCatchUp(ServerLevel level, long catchUpStart) {
		MinecraftServer server = level.getServer();
		boolean stopping = Thread.currentThread().isInterrupted() || server == null || !server.isRunning();

		if (stopping) {
			MiteMod.LOGGER.warn("[MITE] fast-forward aborted (server stopping / thread interrupted) in {}",
					level.dimension().identifier());
			return true;
		}

		long elapsed = System.nanoTime() - catchUpStart;

		if (elapsed > CATCH_UP_BUDGET_NANOS) {
			// 每秒最多一条，避免刷屏。
			if (System.nanoTime() - lastAbortLogNanos > 1_000_000_000L) {
				lastAbortLogNanos = System.nanoTime();
				MiteMod.LOGGER.warn("[MITE] fast-forward budget exceeded ({} ms) in {} - deferring remaining catch-up",
						elapsed / 1_000_000L, level.dimension().identifier());
			}

			return true;
		}

		return false;
	}

	/**
	 * canonical {@code js:924-927} + {@code als.getEarliestMITEReleaseRunIn}（{@code WorldInfoShared} 的 release 元数据）：
	 * 「该世界**最早**运行过的 MITE release &lt; 105 ⇒ 停机」（老世界回补语义不兼容，R196 直接停服而不是回补）。
	 *
	 * <p><b>端口取值与旧档兜底</b>：端口**没有** R196 的 release 元数据（{@code WorldInfoShared.earliest_mite_release_run_in}），
	 * 且本移植只支持 ≥105 的语义（目标版本 196）⇒ {@link #earliestMiteReleaseRunIn()} **恒返回 196**，该分支为**恒定假**、
	 * 不会停机。旧档（含外来档）因此**不会被停机**，与现状一致；将来若引入 release 字段，只需替换该方法并保持 `&lt; 105` 判据。
	 */
	static void maybeHaltForAncientWorld(net.minecraft.server.MinecraftServer server) {
		if (earliestMiteReleaseRunIn() < 105 && server != null) {
			server.halt(false);
		}
	}

	/** 见 {@link #maybeHaltForAncientWorld}：端口无 release 元数据，恒为本移植目标版本。 */
	public static int earliestMiteReleaseRunIn() {
		return 196;
	}

	/** canonical {@code js:760-899}：单区块书签推进 + 回放本体。 */
	private static void tickChunk(ServerLevel level, LevelChunk chunk, long catchUpStart) {
		long current = level.getGameTime();
		long last = MiteChunkTimeForwarding.last(chunk);

		if (last == 0L || last >= current || MiteTimeForwarding.shouldTimeForwardingBeSkipped(isStandalone(level), isOverworld(level))) {
			// canonical js:896-897（跳过门/未落后 → 直接归位）
			MiteChunkTimeForwarding.setLast(chunk, current);
			markSaveOnceIfDue(level, chunk); // canonical adr:1499（归位后 current - last == 0 < 100）
			return;
		}

		if (current - last > MiteTimeForwarding.MAX_CATCHUP_TICKS) {
			last = current - MiteTimeForwarding.MAX_CATCHUP_TICKS; // js:763-765
			MiteChunkTimeForwarding.setLast(chunk, last);
		}

		int delta = MiteTimeForwarding.deltaTotalWorldTime(last, current);

		if (MiteTimeForwarding.shouldMarkSaveOnce(delta)) {
			// canonical js:768-770：仅置标志；存盘判定在 adr:1499（见 markSaveOnceIfDue，本 tick 末求值）
			MiteChunkTimeForwarding.setShouldBeSavedOnce(chunk, true);
		}

		boolean simulateDayCycles = MiteTimeForwarding.simulateDayCycles(isOverworld(level), delta);
		int blockX = chunk.getPos().getMinBlockX();
		int blockZ = chunk.getPos().getMinBlockZ();
		int distanceSq = distanceSqFromNearestPlayer(level, chunk);
		int maxTicks = MiteTimeForwarding.maxTicksForDistanceSq(distanceSq); // js:791-801
		int remaining = MiteTimeForwarding.totalTicksToFastForward(delta, maxTicks); // js:802-803
		long cursor = last;

		LevelAccessor accessor = accessor(level);
		int savedSkyDarken = accessor.mite$getSkyDarken(); // js:773
		float savedORain = accessor.mite$getORainLevel(); // js:774
		float savedRain = accessor.mite$getRainLevel(); // js:775
		float savedOThunder = accessor.mite$getOThunderLevel(); // js:776
		float savedThunder = accessor.mite$getThunderLevel(); // js:777

		MiteLakeWorldAdapter world = new MiteLakeWorldAdapter(level);
		LevelChunkSection[] sections = chunk.getSections();
		MiteRngTables rng = MiteRngTables.shared(level);

		try {
		while (remaining > 0) {
			if (shouldAbortCatchUp(level, catchUpStart)) {
				break; // 缺陷 #3 兜底：关服/超预算时按已回放进度前移，剩余部分下一 tick 继续
			}
			int ticksToRun = MiteTimeForwarding.segmentTicks(remaining, simulateDayCycles); // js:806
			boolean precipitating;
			boolean bloodMoon;

			if (simulateDayCycles) {
				// js:807-826：回拨总世界时间并按「该段时刻」的天气重放降雨/雷暴与天光
				setGameTime(level, cursor);
				MiteWeather.Event weatherEvent = MiteWeather.eventAt(level, cursor);

				if (weatherEvent == null) {
					accessor.mite$setORainLevel(0.0F);
					accessor.mite$setRainLevel(0.0F);
					accessor.mite$setOThunderLevel(0.0F);
					accessor.mite$setThunderLevel(0.0F);
				} else {
					accessor.mite$setORainLevel(1.0F);
					accessor.mite$setRainLevel(1.0F);

					if (weatherEvent.isStormingAt(cursor)) {
						accessor.mite$setOThunderLevel(1.0F);
						accessor.mite$setThunderLevel(1.0F);
					}
				}

				float rain = accessor.mite$getRainLevel();
				float thunder = accessor.mite$getThunderLevel() * rain;
				accessor.mite$setSkyDarken(MiteTimeForwarding.skylightSubtracted(cursor, rain, thunder)); // js:824
				level.environmentAttributes().invalidateTickCache();
				W07R196Light.updateSkyDarken(level);
				W07R196Light.setSkyDarken(level, accessor.mite$getSkyDarken());
				lightChunk(level, chunk); // js:825

				precipitating = weatherEvent != null;
				bloodMoon = MiteMoon.isBloodMoon(cursor);
			} else {
				precipitating = level.getWeatherData().isRaining();
				bloodMoon = MiteMoon.isBloodMoon(level.getGameTime());
			}

			for (int i = 0; i < ticksToRun; i++) {
				// js:831-855：顶层列（全局 RNG 游标门 → 世界 LCG → 冰/雪/雷）
				if (MiteTimeForwarding.randomTickChance(rng)) {
					int k = advanceWorldLcg(level, accessor);
					int x = MiteTimeForwarding.randomTickX(k);
					int z = MiteTimeForwarding.randomTickZ(k);
					int blockWorldX = blockX + x;
					int blockWorldZ = blockZ + z;
					int y = world.getHeight(blockWorldX, blockWorldZ);

					if (MiteSurfaceSnow.canFreezeAtShore(level, world, blockWorldX, y - 1, blockWorldZ)) {
						// js:838 this.c(x, y-1, z, aqz.aY.cF) ⇒ abw.c(int,int,int,int)=f(...,0,3)，flags 3
						level.setBlock(new BlockPos(blockWorldX, y - 1, blockWorldZ),
								Blocks.ICE.defaultBlockState(), 3);
					}

					if (precipitating) {
						if (MiteSurfaceSnow.canSnow(level, world, blockWorldX, y, blockWorldZ)) {
							placeSnowfallAt(level, blockWorldX, y, blockWorldZ);
						}

						if (canSpawnLightningBolt(level, blockWorldX, blockWorldZ, bloodMoon)) {
							BlockPos below = new BlockPos(blockWorldX, y - 1, blockWorldZ);

							if (!level.getBlockState(below).isAir()) {
								MiteRainCauldron.randomTickForPrecipitation(level, below);
							}
						}
					}

					// F-0207：canonical js:831-855 的顶层列**不含**雪方块融化（只结冰/落雪/雷电/锅支），
					// 雪方块的融化只经 js:857-875 的 section 随机刻（aqm.updateTick）到达 ⇒ 原先的「顶层列回补」已删。
				}

				// js:857-875：每个含随机刻方块的 section 做 3 次随机刻（同一世界 LCG）
				for (int sectionIndex = 0; sectionIndex < sections.length; sectionIndex++) {
					LevelChunkSection section = sections[sectionIndex];

					if (section == null || !section.isRandomlyTickingBlocks()) {
						continue;
					}

					int sectionY = level.getSectionYFromSectionIndex(sectionIndex);

					for (int t = 0; t < MiteTimeForwarding.SECTION_RANDOM_TICKS_PER_TICK; t++) {
						int k = advanceWorldLcg(level, accessor);
						int lx = MiteTimeForwarding.randomTickX(k);
						int lz = MiteTimeForwarding.randomTickZ(k);
						int ly = MiteTimeForwarding.sectionRandomTickY(k);
						BlockState state = section.getBlockState(lx, ly, lz);

						if (state.isRandomlyTicking()) {
							BlockPos pos = new BlockPos(blockX + lx,
									SectionPos.sectionToBlockCoord(sectionY) + ly, blockZ + lz);

							// canonical js:857-875 对 aqz.s() 方块调 updateTick；雪方块的 updateTick 实现是
							// aqm.updateTick（融化），而现代 snow_block 已无随机刻 ⇒ 在此显式分派（F-0207）。
							if (state.is(Blocks.SNOW_BLOCK)) {
								applySnowBlockMelt(level, pos.getX(), pos.getY(), pos.getZ());
							} else {
								state.randomTick(level, pos, level.getRandom());
							}
						}
					}
				}
			}

			cursor += ticksToRun; // js:878
			remaining -= ticksToRun; // js:879
		}

		if (cursor > current) {
			MiteMod.LOGGER.warn("Fast forwarding error: chunk time ({}) greater than world time ({})", cursor, current);
		}

		MiteChunkTimeForwarding.setLast(chunk, cursor);
		markSaveOnceIfDue(level, chunk); // canonical adr:1499

		} finally {
		if (simulateDayCycles) {
			// js:888-895: restore through the same authoritative setter even on exceptional exit.
			setGameTime(level, current);
			accessor.mite$setSkyDarken(savedSkyDarken);
			accessor.mite$setORainLevel(savedORain);
			accessor.mite$setRainLevel(savedRain);
			accessor.mite$setOThunderLevel(savedOThunder);
			accessor.mite$setThunderLevel(savedThunder);
			level.environmentAttributes().invalidateTickCache();
			W07R196Light.updateSkyDarken(level);
			W07R196Light.setSkyDarken(level, savedSkyDarken);
		}
		}
	}

	/**
	 * canonical {@code adr:1499}（{@code adr.a(boolean)} 存盘门）：{@code should_be_saved_once_time_forwarding_is_completed}
	 * 为真且 {@code 世界总时间 - last_total_world_time < 100} → 该区块需保存一次。
	 *
	 * <p>现代对应 = 该区块的 {@code markUnsaved()}（{@code ChunkMap.saveChunkIfNeeded} 以 {@code isUnsaved()} 为门）。
	 * 标志复位（canonical {@code jr:172}：写盘后清零）见 {@link com.mite.mixin.MiteChunkSaveOnceMixin}。
	 */
	private static void markSaveOnceIfDue(ServerLevel level, LevelChunk chunk) {
		if (MiteChunkTimeForwarding.shouldBeSavedOnce(chunk)
				&& level.getGameTime() - MiteChunkTimeForwarding.last(chunk) < 100L) {
			chunk.markUnsaved();
		}
	}

	/** canonical {@code js:905-921}：区块提供器已加载区块集合。 */
	private static List<LevelChunk> loadedChunks(ServerLevel level) {
		ServerChunkCache chunkSource = level.getChunkSource();
		ChunkMap chunkMap = chunkSource.chunkMap;
		Long2ObjectLinkedOpenHashMap<ChunkHolder> holders = ((ChunkMapAccessor) (Object) chunkMap).mite$visibleChunkMap();
		List<LevelChunk> chunks = new java.util.ArrayList<>(holders.size());

		for (ChunkHolder holder : holders.values()) {
			LevelChunk chunk = holder.getTickingChunk();

			if (chunk != null) {
				chunks.add(chunk);
			}
		}

		return chunks;
	}

	/** canonical {@code js:780-789}：区块到最近玩家的区块距离²（初值 100）。 */
	private static int distanceSqFromNearestPlayer(ServerLevel level, LevelChunk chunk) {
		int nearest = 100;
		int chunkX = chunk.getPos().x();
		int chunkZ = chunk.getPos().z();

		for (ServerPlayer player : level.players()) {
			int dx = chunkX - player.chunkPosition().x();
			int dz = chunkZ - player.chunkPosition().z();
			int distanceSq = dx * dx + dz * dz;

			if (distanceSq < nearest) {
				nearest = distanceSq;
			}
		}

		return nearest;
	}

	/** canonical {@code MinecraftServer.getLoadOnServer:496-498}（端口以现代 tick 时间近似）。 */
	private static float getLoadOnServer(ServerLevel level) {
		MinecraftServer server = level.getServer();

		if (server.getTickCount() < 100) {
			return -1.0F;
		}

		return (float) (server.getAverageTickTimeNanos() / 5.0E7);
	}

	/** canonical {@code js:933-940}：在雪位放置雪层（作物/瓜茎先走 {@code setSnowedUpon()} 掉落）。 */
	public static void placeSnowfallAt(ServerLevel level, int x, int y, int z) {
		BlockPos pos = new BlockPos(x, y, z);
		BlockState state = level.getBlockState(pos);
		net.minecraft.world.level.block.Block block = state.getBlock();

		// js:934-937：仅 anr（作物）与 aqq（瓜茎）在被雪覆盖时掉落；其余方块不掉（只放雪层）。
		if (block instanceof CropBlock && (state.is(Blocks.WHEAT) || state.is(Blocks.CARROTS)
				|| state.is(Blocks.POTATOES) || state.is(com.mite.content.MiteBlocks.ONIONS))) {
			com.mite.content.MiteCropSnowfall.harvestCrop(level, pos, state);
		} else if (block instanceof StemBlock) {
			com.mite.content.MiteCropSnowfall.harvestStem(level, pos, state);
		}

		// js:939 `c(x,y,z, aqz.aX.cF)` → 雪层（现代 Blocks.SNOW = snow layer）。
		level.setBlock(pos, Blocks.SNOW.defaultBlockState(), 3);
	}

	/**
	 * canonical {@code aqm.updateTick:12-27}（**雪方块**）的**融化**。
	 *
	 * <p>条件与 {@code arf} 相同（逐字）：{@code (!world.isFreezing(x,z) || world.b(ach.b, x, y+1, z) > 11) &&
	 * arf.canMelt(world,x,y,z)}；融化语义 = {@code aqm.melt:13-15}
	 * {@code world.f(x,y,z, aqz.aX.cF, 6, 3)} ⇒ **雪方块 → 7 层雪**（metadata 6 ⇔ 现代 LAYERS 7，flags 3）。
	 *
	 * <p><b>登记（近似）</b>：canonical 挂在**方块自身 random tick**；现代 `snow_block` 无随机刻，端口挂在
	 * 既有的**顶层列雪/冰随机刻路径**（{@code js:831-855} 同源选位）⇒ 频率与位置分布为近似，且**埋在方块下的雪方块不参与**。
	 * （**雪层**不在此处理：见 {@code R196SnowLayerMeltMixin}，它替换现代 {@code SnowLayerBlock.randomTick} 的规则。）
	 */
	public static void applySnowBlockMelt(ServerLevel level, int x, int y, int z) {
		BlockPos pos = new BlockPos(x, y, z);
		BlockState state = level.getBlockState(pos);

		if (!state.is(Blocks.SNOW_BLOCK)) {
			return;
		}

		BlockPos above = pos.above();
		BlockState aboveState = level.getBlockState(above);

		// arf.canMelt:71-74：上方为**雪/冰族材质** ⇒ 不融。R196 材质只有 `akc.x`(snow)/`akc.y`(crafted_snow)/`akc.w`(ice)
		// ⇒ 端口对应方块 = 雪层 / 雪方块 / 冰（R196 无 packed·frosted·blue ice ⇒ 端口移除清单已删，**不得引用**）。
		if (aboveState.is(Blocks.SNOW) || aboveState.is(Blocks.SNOW_BLOCK) || aboveState.is(Blocks.ICE)) {
			return;
		}

		boolean freezing = level.getBiome(pos).value().getBaseTemperature() <= 0.15F; // acq.isFreezing:247-248

		if (freezing && level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, above) <= 11) {
			return; // 冻结群系且上方方块光 <= 11 ⇒ 不融
		}

		// aqm:14 `world.f(x,y,z, aqz.aX.cF, 6, 3)` ⇒ 雪方块融成 7 层雪。
		level.setBlock(pos, Blocks.SNOW.defaultBlockState()
				.setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, 7), 3);
	}

	/** canonical {@code acq.canSpawnLightningBolt:173-175}（{@code S ? false : T || 血月}）。 */
	private static boolean canSpawnLightningBolt(ServerLevel level, int x, int z, boolean bloodMoon) {
		BlockPos pos = new BlockPos(x, 0, z);
		var biome = level.getBiome(pos).value();

		if (!biome.hasPrecipitation()) {
			return false;
		}

		return biome.warmEnoughToRain(pos, level.getSeaLevel()) || bloodMoon;
	}

	/** canonical {@code adr.updateSkylight:1630-1632} → 现代光照引擎强制重算该区块。 */
	private static void lightChunk(ServerLevel level, LevelChunk chunk) {
		ThreadedLevelLightEngine lightEngine = level.getChunkSource().getLightEngine();
		lightEngine.lightChunk(chunk, false);
	}

	private static boolean isOverworld(ServerLevel level) {
		return level.dimension() == Level.OVERWORLD;
	}

	/** canonical {@code world.V()}：独立/专用服务器拓扑（R196 V()=true 的等价判定）。 */
	private static boolean isStandalone(ServerLevel level) {
		return level.getServer() != null && level.getServer().isDedicatedServer();
	}

	/** canonical {@code js.isOverworld/isTheNether/isUnderworld/isTheEnd} → 端口 {@link MiteTimeForwarding.Dimension}。 */
	public static MiteTimeForwarding.Dimension dimensionOf(ServerLevel level) {
		if (level.dimension() == Level.OVERWORLD) {
			return MiteTimeForwarding.Dimension.OVERWORLD;
		}

		if (level.dimension() == Level.NETHER) {
			return MiteTimeForwarding.Dimension.NETHER;
		}

		if (level.dimension() == Level.END) {
			return MiteTimeForwarding.Dimension.END;
		}

		return MiteTimeForwarding.Dimension.UNDERWORLD; // MitePortalContract.UNDERWORLD_KEY 及其它自带维度
	}

	/**
	 * canonical {@code js.shouldTimeProgress():123-143} 的**生产取值**（FS-TIME-04 接线）。
	 *
	 * <p>逐参数映射：
	 * <ul>
	 *   <li>{@code this.a.V()} → {@link #isStandalone}（{@code server.isDedicatedServer()}）；</li>
	 *   <li>{@code hasOnlyGhostPlayersConnected()} → 有玩家且**全部**是旁观者（R196 ghost）；</li>
	 *   <li>{@code hasNoPlayersOfAnyKindConnected()} → 在线玩家数 == 0；</li>
	 *   <li>三个 "non_ghost_players_in_..." → 遍历在线非旁观玩家所在维度；</li>
	 *   <li>{@code getNetherHasBeenVisited()/getUnderworldHasBeenVisited()} → {@link MiteWorldVisitData}；
	 *       本方法在发现有非幽灵玩家身处该维度时就地置位（等价于 {@code jv.b(dimension):986-993} 的进入时置位，
	 *       因为该标志只在同一个门里被消费）。</li>
	 * </ul>
	 */
	public static boolean shouldTimeProgress(ServerLevel level) {
		net.minecraft.server.MinecraftServer server = level.getServer();

		if (server == null) {
			return true;
		}

		MiteWorldVisitData visits = MiteWorldVisitData.of(server);
		boolean netherVisited = visits.netherVisited();
		boolean underworldVisited = visits.underworldVisited();

		int total = 0;
		int nonGhost = 0;
		boolean nonGhostInOverworldOrNether = false;
		boolean nonGhostInAnyOfThree = false;
		boolean thisDimensionHasNonGhostPlayers = false;
		MiteTimeForwarding.Dimension thisDimension = dimensionOf(level);
		boolean latchNether = false;
		boolean latchUnderworld = false;

		for (net.minecraft.server.level.ServerPlayer player : server.getPlayerList().getPlayers()) {
			total++;

			if (player.isSpectator()) {
				continue; // canonical isGhost()
			}

			nonGhost++;
			MiteTimeForwarding.Dimension dimension = dimensionOf(player.level());

			if (dimension == MiteTimeForwarding.Dimension.OVERWORLD || dimension == MiteTimeForwarding.Dimension.NETHER) {
				nonGhostInOverworldOrNether = true;
			}

			if (dimension == MiteTimeForwarding.Dimension.OVERWORLD
					|| dimension == MiteTimeForwarding.Dimension.NETHER
					|| dimension == MiteTimeForwarding.Dimension.UNDERWORLD) {
				nonGhostInAnyOfThree = true;
			}

			if (dimension == thisDimension) {
				thisDimensionHasNonGhostPlayers = true;
			}

			if (dimension == MiteTimeForwarding.Dimension.NETHER) {
				latchNether = true;
			} else if (dimension == MiteTimeForwarding.Dimension.UNDERWORLD) {
				latchUnderworld = true;
			}
		}

		if (latchNether) {
			visits.setNetherVisited();
			netherVisited = true;
		}

		if (latchUnderworld) {
			visits.setUnderworldVisited();
			underworldVisited = true;
		}

		return MiteTimeForwarding.shouldTimeProgress(isStandalone(level), thisDimension,
				total > 0 && nonGhost == 0, total == 0,
				nonGhostInOverworldOrNether, nonGhostInAnyOfThree, thisDimensionHasNonGhostPlayers,
				netherVisited, underworldVisited);
	}

	/** abw.setTotalWorldTime:5174-5176: replay and ordinary ticks share the real dimension data. */
	private static void setGameTime(ServerLevel level, long totalWorldTime) {
		MiteDimensionLevelData.setTime(level, totalWorldTime);
	}

	private static LevelAccessor accessor(ServerLevel level) {
		return (LevelAccessor) (Object) level;
	}

	private static int advanceWorldLcg(ServerLevel level, LevelAccessor accessor) {
		int next = MiteTimeForwarding.advanceLcg(accessor.mite$getRandValue());
		accessor.mite$setRandValue(next);
		return next;
	}
}
