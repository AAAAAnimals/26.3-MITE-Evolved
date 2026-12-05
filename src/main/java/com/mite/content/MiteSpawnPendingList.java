package com.mite.content;

import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;

/**
 * R196 {@code abw.pending_entity_spawns}（{@code abw.java:3298-3310 checkPendingEntitySpawns}，
 * 入队点 {@code aqz.java:1380-1383 addToSpawnPendingList(entity, world.I() + 1)}）：
 *
 * <pre>
 * aqz dropBlockAsItem_do:1380-1384
 *   if (info.wasExploded()) world.addToSpawnPendingList(entity_item, world.I() + 1L);
 *   else                    world.d(entity_item);                      // 普通掉落立即入世
 * abw checkPendingEntitySpawns:3298-3310（每 world tick）
 *   for entry in pending: if (entry.scheduled_spawn_time &lt;= world.I()) { world.d(entry.entity); remove; }
 * </pre>
 *
 * <p>现代等价：爆炸掉落由 {@code ServerExplosion.interactWithBlocks:214-225} 在方块阶段结束后统一
 * {@code Block.popResource(...)}；{@link MiteExplosionDropContext#inPendingSpawnWindow()} 在该方法全程为真，
 * 此时 {@link #enqueue} 取代 {@code Level.addFreshEntity}，下一 tick 由 {@link #flush} 按插入序补入。
 * 时间基准 = {@code ServerLevel.getOverworldClockTime()}（= R196 {@code world.I()} 的端口载体，与睡眠快进同源）。
 */
public final class MiteSpawnPendingList {
	private static final Map<ServerLevel, ArrayDeque<Entry>> QUEUES = new WeakHashMap<>();

	private MiteSpawnPendingList() {
	}

	public record Entry(ItemEntity entity, long scheduledSpawnTime) {
	}

	/** R196 {@code world.addToSpawnPendingList(entity, spawn_time)}。 */
	public static void enqueue(ServerLevel level, ItemEntity entity, long scheduledSpawnTime) {
		synchronized (QUEUES) {
			QUEUES.computeIfAbsent(level, ignored -> new ArrayDeque<>()).addLast(new Entry(entity, scheduledSpawnTime));
		}
	}

	/** R196 {@code checkPendingEntitySpawns}：按插入序，「到点」者立即入世并从队列移除。 */
	public static void flush(ServerLevel level) {
		ArrayDeque<Entry> queue;

		synchronized (QUEUES) {
			queue = QUEUES.get(level);
		}

		if (queue == null) {
			return;
		}

		long now = level.getOverworldClockTime();
		Iterator<Entry> iterator = queue.iterator();

		while (iterator.hasNext()) {
			Entry entry = iterator.next();

			if (entry.scheduledSpawnTime() <= now) {
				level.addFreshEntity(entry.entity());
				iterator.remove();
			}
		}
	}

	public static int pendingCount(ServerLevel level) {
		synchronized (QUEUES) {
			ArrayDeque<Entry> queue = QUEUES.get(level);
			return queue == null ? 0 : queue.size();
		}
	}
}
