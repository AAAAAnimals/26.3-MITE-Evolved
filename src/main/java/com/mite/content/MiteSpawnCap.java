package com.mite.content;

import java.util.Map;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;

/**
 * R196 敌对刷怪上限与分桶（{@code aci.java:17-69 / 100-147}）——O-168 §D3。
 *
 * <pre>
 * aci:110-113   int creature_limit = creature_type.b() * this.a.size() / 256;   // this.a = 合格区块并集（见 aci:17-69）
 *               if (deep_only) { creature_limit *= 2; }
 * aci:121       if (world.countMobs(deep_only, !deep_only) &gt;= creature_limit) { return 0; }        // 整轮门
 * aci:142       ... (deep_only ? y &lt; 60 &amp;&amp; world.countMobs(true, false) &lt; creature_limit
 *                          : y &gt;= 60 &amp;&amp; world.countMobs(false, true) &lt; creature_limit) ...      // 逐区块门
 * aci:29-46     density_limit（见 {@link #densityLimit}）＋ aci:47-48 超限玩家的区块不参与本次生成
 * aci:56-66     每玩家 17×17 区块：**非边缘**（|dx|!=8 &amp;&amp; |dz|!=8）记 false，边缘仅当尚无记录时记 true；
 *               aci:130-131 只处理 false ⇒ 生成集合 = 非边缘并集
 * abw:4592-4609 countMobs(boolean below_60, boolean at_60_or_higher)：遍历世界实体，{@code th}（敌对基类 = 现代 Enemy）
 *               按 {@code y &lt; 60} / {@code y &gt;= 60} 分桶计数
 * oh.java:2-5   a(th)=50（敌对）、animal(rp)=10、c(rn)=5、aquatic(se)=5
 * </pre>
 *
 * <p>SpawnState 初始化与两个类别级 RETURN consumer 均使用本类 canonical 合格区块并集和高度桶。
 * {@code R196SpawnBucketCapMixin} 已取消现代区块数和总数乘3的独立近似门；两 RETURN 表达式相同。
 * 每次尝试的其它调度门由 {@code NaturalSpawnerMixin} 负责，本类只提供计数/密度/上限。
 */
public final class MiteSpawnCap {
	private MiteSpawnCap() {
	}

	/** 敌对生物类别上限（{@code oh.java:2}）{@code a(th)=50}。 */
	public static final int HOSTILE_CHUNK_CAP = 50;

	/** R196 除数（{@code aci:110}）。 */
	public static final int CHUNK_DIVISOR = 256;

	private static final Map<ServerLevel, long[]> ELIGIBLE_CACHE = new java.util.WeakHashMap<>(); // OPT2-03: no ServerLevel leak

	/** canonical {@code aci:110-113}：{@code limit = cap * eligibleChunks / 256}，{@code deep_only} 时再 ×2。 */
	public static int creatureLimit(int perChunkCap, int eligibleChunks, boolean deepOnly) {
		int limit = perChunkCap * eligibleChunks / CHUNK_DIVISOR;

		return deepOnly ? limit * 2 : limit;
	}

	/** canonical {@code aci:29-44} 的密度上限（不含 {@code aci:46} 的要塞加成）。 */
	public static int densityLimit(int footBlockY, boolean overworld, boolean daytime, boolean bloodMoon,
			boolean fullMoon, float strongholdProximity) {
		int limit;

		if (overworld) {
			limit = (int) (8.0F * (1.0F + (64 - footBlockY) / 32.0F));
			int minimum = 8;

			if (!daytime) {
				if (bloodMoon) {
					minimum = minimum * 3 / 2;
				} else if (fullMoon) {
					minimum = minimum * 5 / 4;
				}
			}

			if (limit < minimum) {
				limit = minimum;
			}
		} else {
			limit = 8;
		}

		// aci:46: density_limit = (int)(density_limit + density_limit * world.getStrongholdProximity(x, z))
		return (int) (limit + limit * strongholdProximity);
	}

	/** canonical {@code aci:47-48}：{@code count &gt; density_limit} ⇒ 该玩家的区块本轮不参与。 */
	public static boolean densityDenied(int nearbyHostiles, int densityLimit) {
		return nearbyHostiles > densityLimit;
	}

	/**
	 * canonical {@code abw:4592-4609}：统计世界内敌对实体（{@code th} 由 {@link MiteWolfThreat#isMiteNative} 显式映射）按高度分桶。
	 * 初始化双桶时仅遍历一次，逐区块上限检查仍按当前实体实时计数。
	 */
	public static void initializeHostileBuckets(ServerLevel level, MiteSpawnBuckets buckets) {
		int low = 0, high = 0;
		for (var entity : level.getAllEntities()) {
			if (entity instanceof net.minecraft.world.entity.LivingEntity living && MiteWolfThreat.isMiteNative(living)) {
				if (entity.getBlockY() < 60) low++;
				else high++;
			}
		}
		buckets.mite$setMonsterBuckets(low, high);
	}

	public static int countHostiles(ServerLevel level, boolean below60, boolean at60OrHigher) {
		return countHostiles(level, below60, at60OrHigher, Integer.MAX_VALUE);
	}

	// A limit is valid for the Boolean gate only. Never reuse counts across spawn attempts.
	private static int countHostiles(ServerLevel level, boolean below60, boolean at60OrHigher, int limit) {
		int count = 0;
		for (var entity : level.getAllEntities()) {
			if (!(entity instanceof net.minecraft.world.entity.LivingEntity living && MiteWolfThreat.isMiteNative(living))) continue;
			if ((entity.getBlockY() < 60 ? below60 : at60OrHigher) && ++count >= limit) break;
		}
		return count;
	}

	/**
	 * canonical {@code aci:17-69} 的生成集合大小：逐玩家（未移除/存活/非幽灵——沿用
	 * {@code NaturalSpawnerMixin.mite$withinMonsterLimit} 的同一判据）取 17×17 区块；**非边缘**格计入，
	 * 边缘格也计入（canonical {@code HashMap} 值 false/true，size 含两者，只有 false 参与遍历）⇒ 单玩家 289。
	 */
	public static int eligibleChunkCount(ServerLevel level) {
		long now = level.getGameTime();
		long[] cached = ELIGIBLE_CACHE.get(level);

		if (cached != null && cached[0] == now) {
			return (int) cached[1];
		}

		it.unimi.dsi.fastutil.longs.LongOpenHashSet eligible = new it.unimi.dsi.fastutil.longs.LongOpenHashSet(); // OPT2-04: only size() is used

		for (net.minecraft.world.entity.player.Player player : level.players()) {
			if (player.isSpectator() || player.isRemoved() || !player.isAlive()) {
				continue;   // aci:25: ghost / nn.M (removed) / health<=0; M does not mean creative.
			}

			if (densityDenied(nearbyHostiles(level, player), playerDensityLimit(level, player))) {
				continue;   // aci:47-48
			}

			int chunkX = player.getBlockX() >> 4;
			int chunkZ = player.getBlockZ() >> 4;

			for (int dx = -8; dx <= 8; dx++) {
				for (int dz = -8; dz <= 8; dz++) {
					// canonical aci:56-66 用 HashMap 记 17×17 全部区块（边缘格值 true、内部格值 false），
					// 而 aci:110 的上限用的是 map 的 size（=289/玩家并集）；true 只影响 aci:130-131 的遍历。
					eligible.add((((long) (chunkX + dx)) << 32) ^ ((chunkZ + dz) & 0xFFFFFFFFL));
				}
			}
		}

		ELIGIBLE_CACHE.put(level, new long[] { now, eligible.size() });
		return eligible.size();
	}

	/** canonical {@code aci:47}：{@code world.a(th.class, player.E.b(32.0, 8.0, 32.0)).size()}。 */
	public static int nearbyHostiles(ServerLevel level, net.minecraft.world.entity.player.Player player) {
		int nearby = 0;

		for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(32.0, 8.0, 32.0))) {
			if (MiteWolfThreat.isMiteNative(mob)) {
				nearby++;
			}
		}

		return nearby;
	}

	/** canonical {@code aci:29-46}：密度上限（含月亮与要塞接近度）。 */
	public static int playerDensityLimit(ServerLevel level, net.minecraft.world.entity.player.Player player) {
		boolean overworld = level.dimension().equals(Level.OVERWORLD);
		long time = level.getOverworldClockTime();
		MiteStructurePreparationService service = MiteWorldBinding.structureService(level);
		float proximity = service == null ? 0.0F
				: MiteStrongholdProximity.proximity(service, player.getBlockX(), player.getBlockZ());

		return densityLimit(player.getBlockY(), overworld, MiteMoon.isDaytime(level), MiteMoon.isBloodMoon(time),
				MiteMoon.isFullMoon(time), proximity);
	}

	/**
	 * canonical {@code aci:121/142}：{@code y} 所在桶是否仍未达上限
	 * （{@code deep = y < 60} 用 {@code countMobs(true,false)} 与其 ×2 上限，否则 {@code countMobs(false,true)}）。
	 */
	public static boolean allowsBucketAt(ServerLevel level, int y) {
		boolean deep = y < 60;
		int limit = creatureLimit(HOSTILE_CHUNK_CAP, eligibleChunkCount(level), deep);
		return limit > 0 && countHostiles(level, deep, !deep, limit) < limit;
	}
}
