package com.mite.content;

import java.util.List;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * R196 {@code abw:2749-2752} + {@code og:743-765}：对**已加载但不在 entity-ticking 带内**的 mob
 * 执行消失计数与 {@code tryDespawnEntity} 判定。
 *
 * <p>canonical 每 tick 对全部已加载实体走一次 {@code a(entity, true)}
 * （{@code abw:2554-2592} 的循环 + {@code abw:2663-2665} 的 {@code g(e) → a(e, true)}）：
 * 先测实体所在 ±32 区块带是否全部加载（{@code abw:977-1006}），带内走完整 tick（其中
 * {@code despawn_counter++} 由 {@link com.mite.mixin.R196DespawnMixin} 在 {@code Mob.tick} HEAD 完成，
 * 消失判定走 {@code checkDespawn}）；**带外**走 {@code abw:2749-2752} 的 else 分支——该分支仍然
 * 递增 {@code despawn_counter} 并调用 {@code tryDespawnEntity()}，但不做完整 tick、也没有 Peaceful 清除
 * （Peaceful 清除只发生在 {@code checkDespawn} 路径）。
 *
 * <p>宿主把未 tick 的已加载实体只放在 {@code ServerLevel.getEntities().getAll()}
 * （{@code reference/mc-26.3-src/net/minecraft/server/level/ServerLevel.java:1799}）里，所以由本类补这条路。
 * 带内判定用 {@code ServerLevel.isPositionEntityTicking}
 * （{@code reference/mc-26.3-src/net/minecraft/server/level/ServerLevel.java:1929}），带内实体直接跳过，
 * 避免与 {@code checkDespawn} 双计。
 *
 * <p>注册点（主窗独占文件）：{@code mite-mod/src/main/java/com/mite/MiteMod.java:311-312} 之后一行
 * {@code ServerTickEvents.END_LEVEL_TICK.register(level -> MiteLoadedMobDespawnSweep.sweep(level));}。
 * 调用时机必须与 canonical 的 {@code updateEntities} 同 tick 相（END_LEVEL_TICK 与实体 tick 同相）。
 */
public final class MiteLoadedMobDespawnSweep {
	/** 仅服务端主线程（END_LEVEL_TICK）使用的复用快照。 */
	private static final List<Mob> SNAPSHOT = new java.util.ArrayList<>();

	private MiteLoadedMobDespawnSweep() {
	}

	/** 每 level tick 调用一次。 */
	public static void sweep(ServerLevel level) {
		// 宿主实现：ServerLevel.getAllEntities()（ServerLevel.java:1798）→ EntityLookup.getAllEntities()
		// 返回 Iterables.unmodifiableIterable(byId.values())（EntityLookup.java:32-34），而 byId 是 fastutil
		// Int2ObjectLinkedOpenHashMap（EntityLookup.java:17）。本循环内会调用 mob.discard() → remove，
		// 属于「迭代期间结构性修改」：fastutil 的 values() 迭代器对被删槽位会吐出 null，且后续行为不作保证。
		// canonical abw:2554-2592 是按实体表索引遍历、不会遇到此情形 ⇒ 这是纯宿主实现细节。
		// 因此先做快照再遍历，既避开 null 解引用（2026-10-28 实机 crash-...18.01.47-server 的
		// NullPointerException at entity.isRemoved()），也避开并发修改异常。
		// 2026-11-11 OPT-02：快照只收非 Boss 的 Mob（其余实体原本就被跳过，遍历相对顺序不变），
		// 并复用列表，避免每 tick 拷贝全部已加载实体。
		List<Mob> snapshot = SNAPSHOT;
		snapshot.clear();
		for (Entity e : level.getAllEntities()) {
			// canonical：sk:508（末影龙）与 sm:397（Boss）把 tryDespawnEntity 覆写为「永不消失」
			// （空实现 / 计数器置 0），故 sweep 必须先跳过它们，否则会走 og:743-765 的通用门。
			if (e instanceof Mob m
					&& !(m instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon)
					&& !(m instanceof net.minecraft.world.entity.boss.wither.WitherBoss)) {
				snapshot.add(m);
			}
		}

		try {
			sweepSnapshot(level, snapshot);
		} finally {
			snapshot.clear();
		}
	}

	private static void sweepSnapshot(ServerLevel level, List<Mob> snapshot) {
		for (int i = 0, n = snapshot.size(); i < n; i++) {
			Mob mob = snapshot.get(i);
			if (mob.isRemoved()) {
				continue;
			}

			// 带内：完整 tick（含 despawn_counter++ 与 checkDespawn），本 sweep 不参与。
			if (level.isPositionEntityTicking(mob.blockPosition())) {
				continue;
			}

			// abw:2515 `despawn_counter++`：未 tick 的实体同样每 tick 递增一次。
			MiteDespawnCounter.set(mob, MiteDespawnCounter.get(mob) + 1);
			tryDespawnEntity(level, mob);
		}
	}

	/** R196 {@code og:743-765} {@code tryDespawnEntity()}，逐行对应。 */
	private static void tryDespawnEntity(ServerLevel level, Mob mob) {
		if (mob.isPersistenceRequired()) {
			// og:744-745
			MiteDespawnCounter.set(mob, 0);
			return;
		}

		if (MiteDespawnCounter.get(mob) < 200) {
			// og:746
			return;
		}

		// og:747 `getClosestPlayerToEntity(this, -1.0, false)`
		Player player = level.getNearestPlayer(mob, -1.0);

		if (player == null) {
			return;
		}

		double dx = player.getX() - mob.getX();
		double dy = player.getY() - mob.getY();
		double dz = player.getZ() - mob.getZ();
		// og:752 `this.q.getHourOfDay() == 5`（abw:2494-2496 = adjustedTimeOfDay/1000）
		boolean hourOfGrace = hourOfDay(level) == 5;

		if (!hourOfGrace) {
			// og:753-755
			dy *= 2.0;
		}

		double distanceSq = dx * dx + dy * dy + dz * dz;

		// og:758 —— 注意 canonical 两个分支都是 256（宽限小时不改变阈值，只免除 dy*2）
		if (distanceSq > 256.0 && containedItemsEmpty(mob) && MiteDespawnCounter.isDespawnPermitted(mob)) {
			// og:759 `this.x()`
			mob.discard();
		} else {
			// og:761 —— 全局 java.lang.Math.random()，不是实体 RNG
			MiteDespawnCounter.set(mob, (int) (Math.random() * 100.0) - 50);
		}
	}

	/**
	 * R196 {@code og:758 this.contained_items.isEmpty()}。
	 *
	 * <p>与 {@code com.mite.mixin.R196DespawnMixin} 的同名私有助手一致（该处注释含完整出处）：
	 * 两个写入点是末影人的末影珍珠/之眼（端口 {@link MiteAttachments#ENDERMAN_ITEMS}）与箭回收
	 * （端口用 {@code getArrowCount() > 0} 表达）。此处复制同一判定，因为 mixin 的 {@code @Unique}
	 * 私有方法无法从普通类调用。
	 */
	private static boolean containedItemsEmpty(Mob mob) {
		List<?> carried = mob.getAttached(MiteAttachments.ENDERMAN_ITEMS);
		boolean noValuables = carried == null || carried.isEmpty();

		return noValuables && mob.getArrowCount() <= 0;
	}

	/** R196 {@code abw.getHourOfDay:2494-2496} = {@code (unadjusted_time_of_day + 6000) % 24000 / 1000}。 */
	private static int hourOfDay(Level level) {
		return (int) (((level.getOverworldClockTime() + 6000L) % 24000L) / 1000L);
	}
}
