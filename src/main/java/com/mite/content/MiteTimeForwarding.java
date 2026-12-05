package com.mite.content;

import net.minecraft.util.Mth;

/**
 * R196 区块时间快进（世界回补）纯逻辑（canonical {@code js.shouldTimeProgress:123-143}、
 * {@code shouldTimeForwardingBeSkipped:153-155}、{@code tickBlocksInFastForward:760-899}）。
 *
 * <p>本类只落**可离线守卫**的门与常量；实际回补执行体在 {@link MiteTimeForwardingRuntime}
 * （{@code ServerLevel.tick} 内注入，见 {@code mixin/MiteTimeForwardingTickMixin}）。
 */
public final class MiteTimeForwarding {
	private MiteTimeForwarding() {
	}

	/** R196 {@code js:763}：落后超过此值则截断为 {@code current - 768000}。 */
	public static final long MAX_CATCHUP_TICKS = 768000L;
	/** R196 {@code js:768}：落后 ≥600 tick → 标记 {@code should_be_saved_once_time_forwarding_is_completed}。 */
	public static final int SAVE_ONCE_THRESHOLD_TICKS = 600;
	/** R196 {@code js:772}：落后 ≥2000 tick → 重放昼夜/天气/天光。 */
	public static final int SIMULATE_DAY_CYCLES_THRESHOLD_TICKS = 2000;
	/** R196 {@code js:806}：昼夜重放每段最大 tick 数。 */
	public static final int DAY_CYCLE_SEGMENT_TICKS = 4000;

	/** R196 维度（{@code js.shouldTimeProgress} 分支）。 */
	public enum Dimension {
		OVERWORLD,
		NETHER,
		UNDERWORLD,
		END
	}

	/**
	 * R196 {@code js.tickBlocksInFastForward:791-801}：按「离最近玩家的区块距离²」决定本 tick 最多回补的 tick 数。
	 */
	public static int maxTicksForDistanceSq(int distanceSqFromNearestPlayer) {
		if (distanceSqFromNearestPlayer <= 2) {
			return 8000;
		}

		if (distanceSqFromNearestPlayer <= 5) {
			return 4000;
		}

		if (distanceSqFromNearestPlayer <= 10) {
			return 2000;
		}

		if (distanceSqFromNearestPlayer <= 20) {
			return 1000;
		}

		return distanceSqFromNearestPlayer <= 29 ? 500 : 250;
	}

	/** R196 {@code js:763-765}：把落后过多的 {@code last} 截断到 {@code current - 768000}。 */
	public static long clampLastTotalWorldTime(long lastTotalWorldTime, long currentTotalWorldTime) {
		return currentTotalWorldTime - lastTotalWorldTime > MAX_CATCHUP_TICKS
				? currentTotalWorldTime - MAX_CATCHUP_TICKS
				: lastTotalWorldTime;
	}

	/** R196 {@code js:767}：{@code delta = (int)(last - current)}（负值=落后）。 */
	public static int deltaTotalWorldTime(long lastTotalWorldTime, long currentTotalWorldTime) {
		return (int) (lastTotalWorldTime - currentTotalWorldTime);
	}

	/** R196 {@code js:768-770}。 */
	public static boolean shouldMarkSaveOnce(int deltaTotalWorldTime) {
		return deltaTotalWorldTime <= -SAVE_ONCE_THRESHOLD_TICKS;
	}

	/** R196 {@code js:772}：{@code (this.t.i == 0 && delta <= -2000)}——{@code t.i == 0} 即**主世界**。 */
	public static boolean simulateDayCycles(boolean isOverworld, int deltaTotalWorldTime) {
		return isOverworld && deltaTotalWorldTime <= -SIMULATE_DAY_CYCLES_THRESHOLD_TICKS;
	}

	/** R196 {@code js:802}：{@code total = min(-delta, bucket)}。 */
	public static int totalTicksToFastForward(int deltaTotalWorldTime, int maxTicksThisTick) {
		return Math.min(-deltaTotalWorldTime, maxTicksThisTick);
	}

	/** R196 {@code js:806}：本段要跑的 tick 数（模拟昼夜时每段 ≤4000，否则一次跑完）。 */
	public static int segmentTicks(int remainingTicks, boolean simulateDayCycles) {
		return simulateDayCycles ? Math.min(remainingTicks, DAY_CYCLE_SEGMENT_TICKS) : remainingTicks;
	}

	/** R196 {@code js:778-789}：区块到**最近玩家**的区块距离²（初值 100；无玩家则 100）。 */
	public static int distanceSqFromNearestPlayer(int chunkX, int chunkZ, int[] playerChunkXs, int[] playerChunkZs) {
		int nearest = 100;

		for (int i = 0; i < playerChunkXs.length; i++) {
			int dx = chunkX - playerChunkXs[i];
			int dz = chunkZ - playerChunkZs[i];
			int distanceSq = dx * dx + dz * dz;

			if (distanceSq < nearest) {
				nearest = distanceSq;
			}
		}

		return nearest;
	}

	/**
	 * R196 {@code js:833/863}：世界级 LCG 步进 {@code this.k = this.k * 3 + 1013904223}。
	 *
	 * <p>canonical {@code abw.k} 为 {@code int}（{@code abw:25}，初值 {@code new Random().nextInt()}）→ 必须
	 * 按 **int 回绕**运算；现代 {@code Level.randValue}（同 {@code *3+1013904223}）即同构字段，由回放体读写。
	 */
	public static int advanceLcg(int seed) {
		return seed * 3 + 1013904223;
	}

	/** R196 {@code js:834-836}：顶层随机刻局部 x = {@code (k >> 2) & 15}。 */
	public static int randomTickX(int seed) {
		return seed >> 2 & 15;
	}

	/** R196 {@code js:834-836}：顶层随机刻局部 z = {@code (k >> 2) >> 8 & 15}。 */
	public static int randomTickZ(int seed) {
		return seed >> 2 >> 8 & 15;
	}

	/** R196 {@code js:864-867}：section 随机刻局部 y = {@code (k >> 2) >> 16 & 15}。 */
	public static int sectionRandomTickY(int seed) {
		return seed >> 2 >> 16 & 15;
	}

	/**
	 * R196 {@code aei.a(long,float):89-103}（{@code WorldProvider.getCelestialAngle}，主世界基类覆写）：
	 * 时间 → 天球角（0..1）。仅 {@code simulate_day_cycles} 分支需要（该分支只在主世界 {@code t.i==0} 成立）。
	 */
	public static float celestialAngle(long timeOfDay, float partialTick) {
		int t = (int) (timeOfDay % 24000L);
		float f = (t + partialTick) / 24000.0F - 0.25F;

		if (f < 0.0F) {
			f++;
		}

		if (f > 1.0F) {
			f--;
		}

		float original = f;
		f = 1.0F - (float) ((Math.cos(f * Math.PI) + 1.0) / 2.0);
		return original + (f - original) / 3.0F;
	}

	/**
	 * R196 {@code abw.a(float):2158-2175}（{@code par1 == 1.0F}）：由时间与天气计算天空光减弱量（0..11）。
	 *
	 * <p>{@code ls.b}（{@code ls:10-12}，{@code +16384.0F} 偏移的表）= 现代 {@code Mth.cos}；
	 * {@code i(1.0F)} = 当前降雨强度（{@code abw.n}）；{@code h(1.0F)} = {@code p*n}
	 * （当前雷暴强度 × 当前降雨强度，{@code abw.h:5287-5289}）。
	 *
	 * @param rainStrength    R196 {@code i(1.0F)}（当前降雨强度 n）
	 * @param thunderStrength R196 {@code h(1.0F)}（{@code p*n}）
	 */
	public static int skylightSubtracted(long timeOfDay, float rainStrength, float thunderStrength) {
		float celestial = celestialAngle(timeOfDay, 1.0F);
		float v = 1.0F - (Mth.cos(celestial * (float) Math.PI * 2.0F) * 2.0F + 0.5F);

		if (v < 0.0F) {
			v = 0.0F;
		}

		if (v > 1.0F) {
			v = 1.0F;
		}

		v = 1.0F - v;
		v = v * (1.0F - rainStrength * 5.0F / 16.0F);
		v = v * (1.0F - thunderStrength * 5.0F / 16.0F);
		v = 1.0F - v;
		return (int) (v * 11.0F);
	}

	/** R196 {@code js:862}：每个 section 每 tick 做 3 次随机刻。 */
	public static final int SECTION_RANDOM_TICKS_PER_TICK = 3;

	/**
	 * R196 {@code js:832}：{@code RNG.chance_in_16[++RNG.random_number_index & 32767]} —— **全局游标消费**
	 * （回补期间与其它消费者共享自增序列，故消费顺序全局敏感）。
	 */
	public static boolean randomTickChance(MiteRngTables tables) {
		return tables.chanceIn16[tables.nextIndex()];
	}

	/** R196 {@code js:762}：是否进入回补分支。 */
	public static boolean shouldFastForward(long lastTotalWorldTime, long currentTotalWorldTime,
			boolean timeForwardingSkipped) {
		return lastTotalWorldTime != 0L && lastTotalWorldTime < currentTotalWorldTime && !timeForwardingSkipped;
	}

	/**
	 * R196 {@code js.shouldTimeForwardingBeSkipped:153-155} 的**端口语义锚点**。
	 *
	 * <p><b>2026-10-22 董事长裁决：改为实现原版三条件</b>（撤销 2026-10-13 的「一律回补」）：
	 * <pre>
	 *   ① {@code Main.no_time_forwarding}（客户端 {@code -ntf}）→ 跳过
	 *   ② {@code isTournamentThatPreventsTimeForwarding()} → 跳过（#42 禁移植，恒 false，保留结构）
	 *   ③ {@code world.V() && isOverworld()} → 跳过（独立/专用服务器主世界，防离线推进）
	 * </pre>
	 * 端口适配：{@code world.V()} 用 {@code server.isDedicatedServer()} 判定；{@code -ntf} 用
	 * {@link #noTimeForwarding()} 读取（JVM 参数 / 进程参数 {@code -ntf} 或系统属性
	 * {@code -Dmite.noTimeForwarding=true}）。canonical 语义逐项保留，只换取值方式。
	 *
	 * <p>{@link #shouldTimeProgress}（总世界时间推进门）**仍按 canonical 逐维度保留**，不改为恒 true。
	 */
	public static boolean shouldTimeForwardingBeSkipped(boolean standalone, boolean overworld) {
		if (noTimeForwarding()) {
			return true; // ① canonical: Main.no_time_forwarding（-ntf）
		}
		// ② canonical: is.isTournamentThatPreventsTimeForwarding() —— EX-02 禁移植，恒 false
		return standalone && overworld; // ③ canonical: this.a.V() && this.isOverworld()
	}

	/** canonical {@code Main.no_time_forwarding}：{@code -ntf} 启动参数（或 -Dmite.noTimeForwarding=true）。 */
	public static boolean noTimeForwarding() {
		Boolean cached = NO_TIME_FORWARDING;
		if (cached != null) {
			return cached.booleanValue();
		}
		boolean value = false;
		String prop = System.getProperty("mite.noTimeForwarding");
		if (prop != null) {
			value = prop.isEmpty() || "true".equalsIgnoreCase(prop) || "1".equals(prop);
		}
		if (!value) {
			try {
				for (String arg : java.lang.management.ManagementFactory.getRuntimeMXBean().getInputArguments()) {
					if ("-ntf".equals(arg) || "-Dmite.noTimeForwarding".equals(arg)) {
						value = true;
						break;
					}
				}
			} catch (Throwable ignored) {
				// management API unavailable: fall through to process arguments
			}
		}
		if (!value) {
			try {
				java.util.Optional<String[]> args = ProcessHandle.current().info().arguments();
				if (args.isPresent()) {
					for (String arg : args.get()) {
						if ("-ntf".equals(arg)) {
							value = true;
							break;
						}
					}
				}
			} catch (Throwable ignored) {
				// process info unavailable (sandboxed JVM): treat as absent
			}
		}
		NO_TIME_FORWARDING = Boolean.valueOf(value);
		return value;
	}

	private static volatile Boolean NO_TIME_FORWARDING;

	/**
	 * R196 {@code js.shouldTimeProgress:123-143}。
	 *
	 * @param standalone                     {@code world.V()}（独立服务器拓扑）
	 * @param dimension                      当前维度
	 * @param onlyGhostPlayersConnected      {@code hasOnlyGhostPlayersConnected()}
	 * @param noPlayersOfAnyKindConnected    {@code hasNoPlayersOfAnyKindConnected()}
	 * @param nonGhostInOverworldOrNether    主世界或下界有非幽灵玩家
	 * @param nonGhostInAnyOfThree           主世界/下界/地下世界任一有非幽灵玩家
	 * @param thisDimensionHasNonGhostPlayers 本维有非幽灵玩家（末地门用）
	 * @param netherHasBeenVisited           下界是否被访问过
	 * @param underworldHasBeenVisited       地下世界是否被访问过
	 */
	public static boolean shouldTimeProgress(boolean standalone, Dimension dimension, boolean onlyGhostPlayersConnected,
			boolean noPlayersOfAnyKindConnected, boolean nonGhostInOverworldOrNether, boolean nonGhostInAnyOfThree,
			boolean thisDimensionHasNonGhostPlayers, boolean netherHasBeenVisited, boolean underworldHasBeenVisited) {		if (standalone) {
			if (dimension == Dimension.UNDERWORLD) {
				return underworldHasBeenVisited && nonGhostInAnyOfThree;
			}

			if (dimension == Dimension.NETHER) {
				return netherHasBeenVisited && nonGhostInAnyOfThree;
			}

			return dimension == Dimension.END ? thisDimensionHasNonGhostPlayers : true;
		}

		if (onlyGhostPlayersConnected) {
			return false;
		}

		if (dimension == Dimension.UNDERWORLD) {
			return underworldHasBeenVisited && nonGhostInAnyOfThree;
		}

		if (dimension == Dimension.NETHER) {
			return netherHasBeenVisited && nonGhostInAnyOfThree;
		}

		return dimension == Dimension.END
				? thisDimensionHasNonGhostPlayers
				: noPlayersOfAnyKindConnected || nonGhostInAnyOfThree;
	}
}
