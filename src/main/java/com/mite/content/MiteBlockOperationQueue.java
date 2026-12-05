package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * R196 {@code BlockOperation.java:1-53} + {@code js.java:47/224/242-269/271-279/1766-1780}
 * 的现代等价（服务端）：「到某个世界总时间 tick 才执行一次」的世界级操作队列。
 *
 * <p><b>为什么与 {@link MiteScheduledBlockChange} 分开</b>：canonical 是两个**独立**结构 ——
 * {@code scheduled_block_changes}（{@code js:1528-1572}，按「剩余 tick 递减 + from 匹配后换方块」）与
 * {@code queued_block_operations}（{@code js:242-256}，按「世界总时间 tick 绝对比较 + perform 回调」）。
 * 前者的时间是**相对延迟**且每 tick 递减，后者是**绝对时刻**且只在 {@code tick == total_world_time} 那一 tick 执行、
 * {@code tick < total_world_time} 的条目**直接丢弃不执行**（{@code js:248-253}）。混在一个结构里会改掉这个丢弃语义。
 *
 * <p><b>canonical 对照</b>：
 * <ul>
 *   <li>{@code js:47 private List queued_block_operations = new ArrayList()}：每世界实例一个队列
 *       ⇒ 本类按 {@link ServerLevel} **实例**归属（{@code IdentityHashMap}）。</li>
 *   <li>{@code js:224 performQueuedBlockOperations()} 在 {@code js:221-229} 的「主世界 tick 顺序」里位于
 *       {@code tickTiles} 之后、chunkMap 之前 ⇒ 端口挂 {@code ServerTickEvents.END_LEVEL_TICK}（与 canonical 同 tick 位置）。</li>
 *   <li>{@code js:242-256}：{@code if (op.tick <= now) { if (op.tick == now) op.perform(world); remove; }}</li>
 *   <li>{@code js:258-269 flushQueuedBlockOperations()}：只在 {@code isFlushedOnExit()}（仅 {@code spawn_silverfish}）
 *       且 {@code tick >= now} 时执行并移除；由 {@code js:1363} 在保存前调用。</li>
 *   <li>{@code js:1766-1780 addScheduledBlockOperation(type,x,y,z,tick,allow_duplicates,object)}：
 *       {@code allow_duplicates=false} 时按 {@code BlockOperation.isDuplicate:22-24}（type+xyz+tick 全等）去重。</li>
 * </ul>
 *
 * <p><b>当前已接线的 type</b>：只有 {@code try_extinguish_by_items}（{@code ss:424-435} 的物品着火时把周围 3×3 火块排程）。
 * {@code pumpkin_lantern_flooded} 与 {@code spawn_silverfish} 尚未有端口调用点，{@code perform} 里如实登记为未接线而不假装执行。
 */
public final class MiteBlockOperationQueue {

	/** canonical {@code EnumBlockOperation.java:1-5}，顺序与名字一致。 */
	public enum Type {
		/** {@code BlockOperation:28-31}：{@code ((aoi)block).tryExtinguishByItems(world,x,y,z)}。 */
		try_extinguish_by_items,
		/** {@code BlockOperation:32-37}：南瓜灯被淹 ⇒ 掉落 + 置南瓜。 */
		pumpkin_lantern_flooded,
		/** {@code BlockOperation:38-47}：蠹虫块破坏 + 生成蠹虫 + 上方"不可破坏块"下落。 */
		spawn_silverfish
	}

	private static final class Operation {
		final Type type;
		final int x;
		final int y;
		final int z;
		final long tick;
		final Object object;

		Operation(Type type, int x, int y, int z, long tick, Object object) {
			this.type = type;
			this.x = x;
			this.y = y;
			this.z = z;
			this.tick = tick;
			this.object = object;
		}

		/** canonical {@code BlockOperation:22-24}。 */
		boolean isDuplicate(Type otherType, int ox, int oy, int oz, long otherTick) {
			return otherType == this.type && ox == this.x && oy == this.y && oz == this.z && otherTick == this.tick;
		}

		/** canonical {@code BlockOperation:50-52}：只有 spawn_silverfish 会在保存前被 flush。 */
		boolean isFlushedOnExit() {
			return this.type == Type.spawn_silverfish;
		}

		/** canonical {@code BlockOperation:26-48}。 */
		void perform(ServerLevel level) {
			BlockPos pos = new BlockPos(this.x, this.y, this.z);
			switch (this.type) {
				case try_extinguish_by_items -> {
					// canonical :29 `if (block == aqz.aw)` = 火方块；现代 `Blocks.FIRE` 即 aqz.aw（aw 有两格高？R196 只有一格，
					// 现代 fire 也有 UP 状态但仍是同一方块）⇒ 用 `state.is(Blocks.FIRE)` 等价。
					if (level.getBlockState(pos).is(Blocks.FIRE)) {
						MiteFireSpread.performTryExtinguishByItems(level, pos);
					}
				}
				case pumpkin_lantern_flooded -> {
					// BlockOperation:32-37: only recheck lit identity, not current flooding.
					MiteJackOLantern.extinguishIfFlooded(level.getBlockState(pos), level, pos);
				}
				case spawn_silverfish -> {
					// canonical :38-46：重新验证方块仍是宿主，再走「清除裂纹动画 → 无掉落破坏 → 出虫 → 上方可掏空方块下落」。
					// 玩家探索触发的调用点见 `MiteSilverfishReveal`（A-97）。
					MiteSilverfishReveal.perform(level, pos, this.object);
				}
			}
		}
	}

	/** 按 {@link ServerLevel} 实例归属（canonical {@code js:47}：每世界一个 List）。 */
	private static final Map<ServerLevel, List<Operation>> BY_LEVEL = new IdentityHashMap<>();

	private MiteBlockOperationQueue() {
	}

	/** canonical {@code js:1766-1780}（{@code allow_duplicates=false} ⇒ type+xyz+tick 全等去重）。 */
	public static synchronized void add(ServerLevel level, Type type, int x, int y, int z, long tick,
			boolean allowDuplicates, Object object) {
		List<Operation> list = BY_LEVEL.computeIfAbsent(level, k -> new ArrayList<>());
		if (!allowDuplicates) {
			for (Operation op : list) {
				if (op.isDuplicate(type, x, y, z, tick)) return;
			}
		}
		list.add(new Operation(type, x, y, z, tick, object));
	}

	public static void add(ServerLevel level, Type type, int x, int y, int z, long tick, boolean allowDuplicates) {
		add(level, type, x, y, z, tick, allowDuplicates, null);
	}

	/** canonical {@code js:242-256}：{@code tick == now} 才执行；{@code tick < now} 直接丢弃。 */
	public static synchronized void performQueued(ServerLevel level) {
		List<Operation> list = BY_LEVEL.get(level);
		if (list == null || list.isEmpty()) return;
		long now = level.getGameTime();
		// 先收集再执行：perform 里可能再次 add（例如 tryExtinguishByItems 触发新的排程），
		// 用 Iterator.remove 在回调前移除，避免递归修改导致 ConcurrentModificationException 或条目被执行两次。
		for (Iterator<Operation> it = list.iterator(); it.hasNext(); ) {
			Operation op = it.next();
			if (op.tick <= now) {
				it.remove();
				if (op.tick == now) {
					op.perform(level);
				}
			}
		}
		if (list.isEmpty()) BY_LEVEL.remove(level);
	}

	/** canonical {@code js:258-269}：保存前只 flush {@code spawn_silverfish}（{@code tick >= now}）。 */
	public static synchronized void flushQueued(ServerLevel level) {
		List<Operation> list = BY_LEVEL.get(level);
		if (list == null || list.isEmpty()) return;
		long now = level.getGameTime();
		for (Iterator<Operation> it = list.iterator(); it.hasNext(); ) {
			Operation op = it.next();
			if (op.isFlushedOnExit() && op.tick >= now) {
				it.remove();
				op.perform(level);
			}
		}
		if (list.isEmpty()) BY_LEVEL.remove(level);
	}

	/** canonical {@code js:271-279}：按 type+xyz 判存在（**不含** tick）。 */
	public static synchronized boolean doesQueuedOperationExist(ServerLevel level, int x, int y, int z, Type type) {
		List<Operation> list = BY_LEVEL.get(level);
		if (list == null) return false;
		for (Operation op : list) {
			if (op.type == type && op.x == x && op.y == y && op.z == z) return true;
		}
		return false;
	}

	public static synchronized void clear(ServerLevel level) {
		BY_LEVEL.remove(level);
	}

	public static synchronized void clearAll() {
		BY_LEVEL.clear();
	}
}
