package com.mite.content;

import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;

/**
 * R196 每 tick 生成概率门（{@code aci.performRandomLivingEntitySpawning:447-483} +
 * {@code calcEffectiveHostileMobSpawningRateModifier:413-445}）。
 *
 * <pre>
 * float modifier = calcEffectiveHostileMobSpawningRateModifier(world);   // 非主世界 → 0.25F；主世界按三计数器
 * float below60 = 0.1F  * modifier;
 * float at60    = 0.17F * modifier;
 * spawn_hostile_below_60 = world.E &amp;&amp; Math.random() &lt; below60;
 * spawn_hostile_at_60    = world.E &amp;&amp; Math.random() &lt; at60;
 * spawn_peaceful = world.F &amp;&amp; world.getTimeOfDay() % 400 == 0;
 * spawn_animals  = isBlueMoonAnimalSpawningPeriod(world) &amp;&amp; world.getTimeOfDay() % 400 == 0;
 * </pre>
 *
 * <p>计数器（{@code js:42-44}，世界级、**不持久化**）：每项每 tick 有 1/24000 概率触发；
 * {@code decreased} 期间 ×0.5、{@code increased} 期间 ×2.0、{@code no_hostile} 期间 =0；
 * 当 {@code modifier &lt; 1} 且（血月或雷暴）时强制 =1。抽取用 R196 的 {@code aci.random}（{@code java.util.Random}）。
 *
 * <p>全局 {@code aa.spawning_disabled} 单独由 {@link MiteSpawnControl} 在自然刷怪入口处理；R196
 * {@code world.E/F} 在世界构造时均默认为 true，端口保持这两个独立默认门，不再混用现代难度或 {@code doMobSpawning}。
 * {@code isBlueMoon(true)} 仍由端口 {@code MiteMoon.isBlueMoon(time)} 近似；计数器与抽取为端口静态（R196 为 spawner 实例）。
 */
public final class MiteSpawnRate {
	private MiteSpawnRate() {
	}

	/** 世界级计数器（{@code js:42-44}，不持久化）。 */
	private static final class Counters {
		int decreased;
		int increased;
		int noHostile;
	}

	private static final Map<ServerLevel, Random> RANDOMS = new WeakHashMap<>();
	private static final Map<ServerLevel, Counters> COUNTERS = new WeakHashMap<>();
	private static final Map<ServerLevel, Long> CACHE_TICK = new WeakHashMap<>(); // OPT2-03
	private static final Map<ServerLevel, boolean[]> CACHE = new WeakHashMap<>();

	/** {@code aci.calcEffectiveHostileMobSpawningRateModifier:413-445}。 */
	private static float modifier(ServerLevel level) {
		if (!level.dimension().equals(Level.OVERWORLD)) {
			return 0.25F; // world.t.i != 0（非主世界维度）
		}

		Counters counters = COUNTERS.computeIfAbsent(level, key -> new Counters());
		// canonical aci:7 `private Random random = new Random();` —— **spawner 自有的独立流**（非全局流、非 level 随机源），
		// 故端口按世界各持一条 java.util.Random（同一世界内消费顺序与 R196 一致；跨世界互不牵动）。
		Random RANDOM = RANDOMS.computeIfAbsent(level, key -> new Random());
		float modifier = 1.0F;

		if (counters.decreased > 0) {
			counters.decreased--;
			modifier *= 0.5F;
		} else if (RANDOM.nextInt(24000) == 0) {
			counters.decreased = RANDOM.nextInt(4000) + 1;
		}

		if (counters.increased > 0) {
			counters.increased--;
			modifier *= 2.0F;
		} else if (RANDOM.nextInt(24000) == 0) {
			counters.increased = RANDOM.nextInt(2000);
		}

		if (counters.noHostile > 0) {
			counters.noHostile--;
			modifier = 0.0F;
		} else if (RANDOM.nextInt(24000) == 0) {
			counters.noHostile = RANDOM.nextInt(2000) + RANDOM.nextInt(2000);
		}

		long time = level.getOverworldClockTime();

		if (modifier < 1.0F && (MiteMoon.isBloodMoon(time) || level.isThundering())) {
			modifier = 1.0F;
		}

		return modifier;
	}

	/** 每 tick 一次的 R196 生成决策（按类别）。 */
	public static boolean[] decisions(ServerLevel level) {
		long now = level.getGameTime();
		Long cachedTick = CACHE_TICK.get(level);

		if (cachedTick != null && cachedTick == now) {
			return CACHE.get(level);
		}

		float modifier = modifier(level);
		// R196 abw.E/F are independent world gates (abw:50-51 default true; abw.a(boolean,boolean):3274-3277).
		// Global /spawning disable is separately represented by MiteSpawnControl at NaturalSpawner entry.
		// Do not substitute modern difficulty or doMobSpawning here; neither is the R196 per-world gate.
		boolean worldE = true;
		boolean worldF = true;
		boolean spawnHostileBelow60 = worldE && Math.random() < 0.1F * (double) modifier;
		boolean spawnHostileAt60 = worldE && Math.random() < 0.17F * (double) modifier;
		long dayTime = level.getOverworldClockTime() % 24000L;
		boolean atInterval = dayTime % 400L == 0;
		boolean spawnPeaceful = worldF && atInterval;
		boolean spawnAnimals = atInterval && level.dimension().equals(Level.OVERWORLD)
				&& MiteMoon.isBlueMoon(level.getOverworldClockTime(), true); // aci:409-411 = isBlueMoon(true)

		boolean[] result = { spawnHostileBelow60, spawnHostileAt60, spawnPeaceful, spawnAnimals };
		CACHE_TICK.put(level, now);
		CACHE.put(level, result);
		return result;
	}

	/** aci:463-468: each height bucket consumes its own already-drawn decision. */
	public static boolean allowsHostileAt(ServerLevel level, int y) {
		return decisions(level)[y < 60 ? 0 : 1];
	}

	/** 该类别本轮是否允许生成（对应 R196 各 {@code trySpawning*} 的调用条件）。 */
	public static boolean allows(ServerLevel level, MobCategory category) {
		boolean[] decisions = decisions(level);

		return switch (category) {
			case MONSTER -> decisions[0] || decisions[1];
			case AMBIENT, WATER_CREATURE, UNDERGROUND_WATER_CREATURE, WATER_AMBIENT -> decisions[2];
			case CREATURE -> decisions[3];
			default -> true;
		};
	}
}
