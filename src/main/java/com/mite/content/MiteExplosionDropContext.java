package com.mite.content;

/**
 * R196 {@code BlockBreakInfo.wasExploded()} 的现代等价信号。
 *
 * <p>canonical：R196 每个方块的破坏都携带一个干净的布尔 {@code wasExploded}（由爆炸触发时置真），
 * 所有掉落分支（{@code aqz.dropBlockAsEntityItem:1285}、{@code anb:271}、{@code anz:416}、
 * {@code aor:20}、{@code aoo}、{@code aok:44} 等）据此二选一。
 *
 * <p>现代战利品表的 {@code minecraft:survives_explosion} 并**不是**该布尔：{@code ExplosionCondition.test}
 * 在爆炸时返回 {@code nextFloat() <= 1.0F/radius}（概率），无爆炸时恒真——无法表达 R196 的干净二分支。
 *
 * <p>本上下文由 {@code R196ExplosionDropContextMixin} 在
 * {@code BlockBehaviour.onExplosionHit}（爆炸破坏方块、构建掉落 LootParams 的唯一入口）期间置位，
 * 使自定义战利品条件 {@code mite:was_exploded} 在掉落求值时能读到 R196 语义的布尔。
 *
 * <p>用深度计数（而非布尔）以容忍潜在嵌套（如爆炸内再触发掉落求值），线程本地以避免并发世界串扰。
 */
public final class MiteExplosionDropContext {
	private static final ThreadLocal<int[]> DEPTH = ThreadLocal.withInitial(() -> new int[1]);
	private static final ThreadLocal<int[]> PENDING_WINDOW = ThreadLocal.withInitial(() -> new int[1]);

	private MiteExplosionDropContext() {
	}

	public record Motion(double x, double y, double z, float blocks) { }
	private static final ThreadLocal<Motion> MOTION = new ThreadLocal<>();

	/** Scope caller restores the returned value in finally, including nested explosions. */
	public static Motion setMotion(Motion motion) {
		Motion previous = MOTION.get();
		if (motion == null) MOTION.remove(); else MOTION.set(motion);
		return previous;
	}

	/** ss:752-773, called after pending-list insertion (aqz:1380-1387). */
	public static void applyMotion(net.minecraft.world.entity.item.ItemEntity item) {
		Motion explosion = MOTION.get();
		if (explosion == null) return;
		// ss:756-773: three draws belong to this entity, never level.getRandom().
		MiteItemExplosion.applyMotion(item, explosion.x(), explosion.y(), explosion.z(), explosion.blocks());
		item.needsSync = true;
	}

	public static void enter() {
		DEPTH.get()[0]++;
	}

	public static void exit() {
		int[] depth = DEPTH.get();
		if (depth[0] > 0) {
			depth[0]--;
		}
	}

	/** R196 {@code info.wasExploded()} 的等价：当前掉落求值是否发生在爆炸破坏方块期间。 */
	/** R196 {@code abw.pending_entity_spawns} 的入队窗口（{@code ServerExplosion.interactWithBlocks} 全程）。 */
	public static void enterPendingSpawnWindow() {
		PENDING_WINDOW.get()[0]++;
	}

	public static void exitPendingSpawnWindow() {
		int[] depth = PENDING_WINDOW.get();
		if (depth[0] > 0) {
			depth[0]--;
		}
	}

	public static boolean inPendingSpawnWindow() {
		return PENDING_WINDOW.get()[0] > 0;
	}

	public static boolean wasExploded() {
		return DEPTH.get()[0] > 0;
	}
}
