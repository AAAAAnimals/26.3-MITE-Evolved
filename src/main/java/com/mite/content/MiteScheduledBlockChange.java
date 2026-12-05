package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * R196 {@code js.scheduleBlockChange:1528-1530} + {@code js.checkScheduledBlockChanges:1532-1572}
 * 的现代等价（服务端）：在 {@code ticks_from_now} tick 后，若当前方块匹配 {@code from}，则置为 {@code to}（含 metadata）。
 *
 * <p><b>from 匹配语义（canonical {@code js:1539-1547}）</b>：按**方块 id** 比较（不比较 metadata），并有两条别名：
 * {@code from=aqz.G}(still 水,id9) 亦匹配当前 {@code aqz.F}(flowing 水,id8)；
 * {@code from=aqz.H}(flowing 岩浆,id10) 亦匹配当前 {@code aqz.I}(still 岩浆,id11)。
 * 现代 {@code Blocks.WATER} 已把 G/F 合并为同一方块、{@code Blocks.LAVA} 已把 H/I 合并为同一方块，
 * 故以**方块类型匹配**（{@code state.is(fromBlock)}）即等价实现该 id+别名语义。
 * 注意：canonical 别名是**单向**的（G 接受 F、H 接受 I）；当前调用集合（水 from=WATER、岩浆 from=LAVA）
 * 允许这种合并适配，未来其它 from/to ID 调用须重新检查。
 *
 * <p><b>生命周期（canonical 对照）</b>：
 * <ul>
 *   <li>{@code js.instantiateScheduledBlockChangesList:1826-1831}：每个世界实例独立队列 → 本类按
 *       {@link ServerLevel} **实例**归属（{@code IdentityHashMap}），不同世界实例即使维度 key/坐标相同也不共享。</li>
 *   <li>{@code js:210 checkScheduledBlockChanges(false)}：每世界 tick，{@code --ticks_from_now <= 0} 时匹配并应用
 *       → {@link #tick(ServerLevel)} 每 tick 递减 1（不以世界时间差替代）。</li>
 *   <li>{@code js:1362 checkScheduledBlockChanges(true)}：**保存前 flush**（未到期也匹配并删除）
 *       → {@link #flush(ServerLevel)}，经 {@code ServerLifecycleEvents.BEFORE_SAVE} 在 chunk 写盘前调用。</li>
 *   <li>世界卸载/停服：{@link #clear(ServerLevel)}/{@link #clearAll()}，残留不交给下一个世界。</li>
 * </ul>
 */
public final class MiteScheduledBlockChange {
	private static final class Entry {
		final BlockPos pos;
		final Block fromBlock;
		final BlockState to;
		final int targetMetadata;
		final List<BlockPos> tWaterCenters;
		int ticksRemaining;

		Entry(BlockPos pos, Block fromBlock, BlockState to, int targetMetadata, int ticksRemaining,
				List<BlockPos> tWaterCenters) {
			this.pos = pos;
			this.fromBlock = fromBlock;
			this.to = to;
			this.targetMetadata = targetMetadata;
			this.ticksRemaining = ticksRemaining;
			this.tWaterCenters = tWaterCenters;
		}
	}

	/** 按 {@link ServerLevel} 实例归属（canonical js.instantiateScheduledBlockChangesList：每世界独立队列）。 */
	private static final Map<ServerLevel, List<Entry>> BY_LEVEL = new IdentityHashMap<>();

	private MiteScheduledBlockChange() {
	}

	public static void schedule(ServerLevel level, BlockPos pos, Block fromBlock, BlockState to, int ticksFromNow) {
		schedule(level, pos, fromBlock, to, -1, ticksFromNow);
	}

	/** R196 scheduleBlockChange preserves the destination metadata independently of block identity. */
	public static synchronized void schedule(ServerLevel level, BlockPos pos, Block fromBlock, BlockState to,
			int targetMetadata, int ticksFromNow) {
		BY_LEVEL.computeIfAbsent(level, k -> new ArrayList<>())
				.add(new Entry(pos.immutable(), fromBlock, to, targetMetadata, ticksFromNow, List.of()));
	}

	static synchronized void scheduleBucketWater(ServerLevel level, BlockPos pour, int ticksFromNow,
			List<BlockPos> tWaterCenters) {
		BY_LEVEL.computeIfAbsent(level, k -> new ArrayList<>())
				.add(new Entry(pour.immutable(), Blocks.WATER, Blocks.WATER.defaultBlockState(), 1,
						ticksFromNow, List.copyOf(tWaterCenters)));
	}

	private static void apply(ServerLevel level, Entry entry) {
		BlockState current = level.getBlockState(entry.pos);
		if (!fromMatches(current, entry.fromBlock)) return;
		// The temporary bucket source still decays. Retention belongs to the wet pit, not the pour cell.
		boolean wasSource = !entry.tWaterCenters.isEmpty() && current.getFluidState().isSource();
		BlockState next = withMetadata(entry.to, entry.targetMetadata);
		if (!level.setBlock(entry.pos, next, 3)) return;
		if (entry.fromBlock == Blocks.WATER && next.is(Blocks.WATER) && !next.getFluidState().isSource()) {
			// A LEVEL-only mutation keeps the same block; explicitly tick the new fluid type.
			var fluid = next.getFluidState().getType();
			level.scheduleTick(entry.pos, fluid, fluid.getTickDelay(level));
		}
		if (wasSource) {
			for (BlockPos center : entry.tWaterCenters) {
				if (R196TWaterPit.canRetainWater(level, entry.pos, center)) {
					BlockState source = Blocks.WATER.defaultBlockState();
					if (level.setBlock(center, source, 3)) {
						// The pit center was also WATER already; tick after promoting it to a source.
						var fluid = source.getFluidState().getType();
						level.scheduleTick(center, fluid, fluid.getTickDelay(level));
					}
				}
			}
		}
	}

	/** canonical {@code js:1540-1547}：from 方块 id 或别名匹配（现代以方块类型匹配，见类注释）。 */
	public static boolean fromMatches(BlockState current, Block fromBlock) {
		if (current.is(fromBlock)) return true;
		return fromBlock == MiteBlocks.NETHER_LAVA_FLOW && current.is(MiteBlocks.NETHER_LAVA_STILL);
	}

	/** canonical {@code js:210 + checkScheduledBlockChanges(false):1532-1572}：每世界 tick 递减 1，到期匹配则应用并删除。 */
	public static synchronized void tick(ServerLevel level) {
		List<Entry> list = BY_LEVEL.get(level);
		if (list == null || list.isEmpty()) {
			return;
		}
		// Applying a change can schedule another change through onPlace. Remove
		// before invoking world callbacks, so recursive additions cannot invalidate
		// an iterator or execute an already-applied entry twice.
		for (int index = 0; index < list.size();) {
			Entry e = list.get(index);
			if (--e.ticksRemaining <= 0) {
				list.remove(index);
				apply(level, e);
			} else index++;
		}
		if (list.isEmpty()) {
			BY_LEVEL.remove(level);
		}
	}

	/** canonical {@code js:1362}：保存前 flush（未到期也匹配并删除）；由 {@code BEFORE_SAVE} 对所有已加载世界调用。 */
	public static void flushAll(MinecraftServer server) {
		for (ServerLevel level : server.getAllLevels()) {
			flush(level);
		}
	}

	public static synchronized void flush(ServerLevel level) {
		List<Entry> list = BY_LEVEL.remove(level);
		if (list == null) {
			return;
		}
		for (Entry e : list) {
			apply(level, e);
		}
	}

	/** 世界卸载清理：残留不交给下一个世界。 */
	public static synchronized void clear(ServerLevel level) {
		BY_LEVEL.remove(level);
	}

	/** 停服清理：所有世界的残留任务丢弃。 */
	public static synchronized void clearAll() {
		BY_LEVEL.clear();
	}

	/**
	 * 与 {@code MinecraftServer.saveAllChunks:591} 一致的“本次是否跳过保存该 level”：
	 * {@code DEBUG_DONT_SAVE_WORLD || level.noSave && !force}。纯逻辑，便于离线用例。
	 */
	public static boolean skipSave(boolean debugDontSave, boolean levelNoSave, boolean force) {
		return debugDontSave || (levelNoSave && !force);
	}

	/**
	 * canonical {@code js.isBlockScheduledToBecome:1578-1591}：该位置是否有“计划变为 {@code toBlock}”的条目；
	 * {@code metadata < 0} 为通配（不校验目标等级）。查询同世界实例队列。
	 */
	public static synchronized boolean isScheduledToBecome(Level level, BlockPos pos, Block toBlock, int metadata) {
		List<Entry> list = BY_LEVEL.get(level);
		if (list == null) {
			return false;
		}
		for (Entry e : list) {
			if (!e.pos.equals(pos)) {
				continue;
			}
			if (targetMatches(withMetadata(e.to, e.targetMetadata), toBlock, metadata)) {
				return true;
			}
		}
		return false;
	}

	/** 纯逻辑：目标状态是否匹配查询的 {@code toBlock}+{@code metadata}（{@code metadata<0} 通配）。 */
	public static boolean targetMatches(BlockState to, Block toBlock, int metadata) {
		if (!to.is(toBlock)) {
			return false;
		}
		return metadata < 0 || levelOf(to) == metadata;
	}

	/** 目标状态等级（{@code LiquidBlock.LEVEL}；非液体方块返回 -1）。 */
	private static int levelOf(BlockState state) {
		return state.hasProperty(LiquidBlock.LEVEL) ? state.getValue(LiquidBlock.LEVEL) : -1;
	}

	private static BlockState withMetadata(BlockState state, int metadata) {
		return metadata >= 0 && state.hasProperty(LiquidBlock.LEVEL)
				? state.setValue(LiquidBlock.LEVEL, Math.max(0, Math.min(15, metadata))) : state;
	}
}
