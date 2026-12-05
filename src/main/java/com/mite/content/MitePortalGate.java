package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196 {@code aps} 的「位置 → 传送门类型」判定与「符文石 → 邻接传送门」调度链（实机问题 ⑧ 符文石链）。
 *
 * <ul>
 *   <li>{@code aps.getPortalTypeBasedOnLocation:406-416}：runegate（四角同金属符文石）→ {@code 8 | destinationBit}；
 *       下界 → {@code 1}；贴底岩 → {@code 主世界?1:2}；否则 {@code 0}；</li>
 *   <li>{@code aps.isTouchingBottomBedrock:363-382}：{@code frame_min_y <= 8} 且整框为黑曜石且框下为基岩；</li>
 *   <li>{@code aps.updateType:536-540}：{@code new != old && isRunegate(new) != isRunegate(old)} 时
 *       {@code world.b(x,y,z,new,3)} 改写传送门 metadata；</li>
 *   <li>{@code aps.updateTick:27-28}：传送门**被调度的方块刻**会先跑 {@code updateType}
 *       —— 这正是 {@code BlockRunestone.scheduleUpdatesForNearbyPortalBlocks:28-78} 向 8 邻位传送门
 *       {@code world.a(x,y,z,block,1)}（调度更新）的目的。</li>
 * </ul>
 *
 * <p>本类由 {@code MiteFirePortalMixin}（点火激活时的类型判定）与 {@code MitePortalBlock.tick}
 * （被调度刻时的重判定）共用，避免两处语义漂移。
 */
public final class MitePortalGate {
	private MitePortalGate() {
	}

	/** canonical {@code aps.getPortalTypeBasedOnLocation:406-416}。 */
	public static int portalType(Level level, int x, int y, int z, boolean testRunegate) {
		if (testRunegate && MitePortalContract.isRunegate(frame(level), x, y, z)) {
			// aps:407-408: isRunegate(world,x,y,z,true) → 8 | getDestinationBit(world)。
			return MitePortalContract.RUNEGATE_BIT | MitePortalContract.destinationBitForDimension(MiteRunegate.dimensionId(level));
		}

		if (level.dimension() == Level.NETHER) {
			return 1;
		}

		if (touchingBottomBedrock(level, x, y, z)) {
			// aps:412 原文是 `world.isOverworld() ? 1 : 2`（**只判主世界**，不是「isUnderworld ? 2 : 1」）。
			// 旧写法对既非主世界也非 Underworld 的维度会错返 1；这里按 canonical 原式改写。
			return level.dimension() == Level.OVERWORLD ? 1 : 2;
		}

		return 0;
	}

	/** canonical {@code aps.updateType:536-540}——仅当 runegate-ness 变化时改写 metadata（flags 3）。 */
	public static boolean updateType(Level level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);

		if (!state.is(MiteBlocks.PORTAL)) {
			return false;
		}

		int metadata = state.getValue(MitePortalBlock.DESTINATION);
		int newMetadata = portalType(level, pos.getX(), pos.getY(), pos.getZ(), true);

		if (newMetadata != metadata && isRunegate(newMetadata) != isRunegate(metadata)) {
			level.setBlock(pos, state.setValue(MitePortalBlock.DESTINATION, newMetadata), 3);
			return true;
		}

		return false;
	}

	/**
	 * canonical {@code aps.updateTick:27-41}：随机刻 = {@code updateType}，随后**按门类型消耗世界 RNG**。
	 *
	 * <p>源码里那两次抽样看起来服务于"生成生物"，但 {@code flag=true} 紧跟着把
	 * {@code entity_class} 置空（{@code aps:38-41}），生成分支是死代码；**RNG 调用本身仍发生**，
	 * 且发生在世界随机流上（{@code js.java:857-872} 传入同一 {@code world.random}），
	 * 后续逻辑会读到不同的后续样本。所以这里必须原样消耗：
	 * <ul>
	 *   <li>Overworld 且 metadata==1（普通门→Underworld）：{@code nextInt(100)==0}，
	 *       命中再 {@code nextBoolean()}（{@code aps:30-33}；谓词第二个参数 false ⇒ 用原始 metadata）；</li>
	 *   <li>Underworld 且 metadata==2（普通门→Nether）：{@code nextInt(100)==0}（{@code aps:34-36}）；</li>
	 *   <li>其它维度/目的地：一次都不抽。</li>
	 * </ul>
	 * 短路顺序与 canonical 一致：先判维度、再判 metadata、最后才 nextInt。
	 */
	public static void updateTick(ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
		updateType(level, pos);

		BlockState state = level.getBlockState(pos);
		int metadata = state.is(MiteBlocks.PORTAL) ? state.getValue(MitePortalBlock.DESTINATION) : -1;

		if (metadata < 0) {
			return;
		}

		if (level.dimension() == Level.OVERWORLD) {
			if (metadata == 1 && random.nextInt(100) == 0) {
				random.nextBoolean();
			}
		} else if (level.dimension() == MitePortalContract.UNDERWORLD_KEY) {
			if (metadata == 2 && random.nextInt(100) == 0) {
				// aps:35 `entity_class = tn.class`，随即被 aps:38-41 的 flag 置空：无额外 RNG，也无生成。
			}
		}
	}

	/** canonical {@code aps.isRunegate(int):297-299} = bit 8。 */
	public static boolean isRunegate(int metadata) {
		return (metadata & MitePortalContract.RUNEGATE_BIT) != 0;
	}

	/**
	 * canonical {@code aps.isTouchingBottomBedrock(abw,int,int,int):363-383} —— **只有两步**：
	 * <pre>
	 * int frame_min_y = this.getFrameMinY(world, x, y, z);            // aps:364
	 * if (frame_min_y &gt; 8) { return false; }                          // aps:365-367
	 * int frame_min_x / max_x / min_z / max_z = getFrame*;            // aps:369-372
	 * for (frame_x = min_x..max_x) for (frame_z = min_z..max_z)       // aps:374-375
	 *    if (world.isBottomBlock(frame_x, frame_min_y - 1, frame_z)) return true;   // aps:376-378
	 * return false;                                                   // aps:382
	 * </pre>
	 * canonical **没有任何「整框黑曜石」检查**（旧端口自创的环检已删，见 FIX-167）。
	 *
	 * <p>{@code abw.isBottomBlock(int,int,int):6788-6790} = {@code isBottomBlock(getBlock(x,y,z), h(x,y,z)):6780-6786}
	 * = {@code block == this.bottom_block && (bottom_block_metadata &lt; 0 || metadata == bottom_block_metadata)}
	 * ⇒ 端口以「世界底块 = {@code Blocks.BEDROCK}」表达（26.3 的基岩无 metadata，canonical 的
	 * {@code bottom_block_metadata} 判定恒成立）。
	 */
	public static boolean touchingBottomBedrock(Level level, int x, int y, int z) {
		MitePortalContract.FrameWorld world = frame(level);
		int frameMinY = MitePortalContract.frameMinY(world, x, y, z);

		if (frameMinY > 8) {
			return false;
		}

		int frameMinX = MitePortalContract.frameMinX(world, x, y, z);
		int frameMaxX = MitePortalContract.frameMaxX(world, x, y, z);
		int frameMinZ = MitePortalContract.frameMinZ(world, x, y, z);
		int frameMaxZ = MitePortalContract.frameMaxZ(world, x, y, z);

		for (int frameX = frameMinX; frameX <= frameMaxX; frameX++) {
			for (int frameZ = frameMinZ; frameZ <= frameMaxZ; frameZ++) {
				if (isBottomBlock(level, frameX, frameMinY - 1, frameZ)) {
					return true;
				}
			}
		}

		return false;
	}

	/**
	 * canonical {@code abw.isBottomBlock(int,int,int):6788-6790} = {@code isBottomBlock(getBlock, h):6780-6786}。
	 * canonical 的 {@code bottom_block} **随维度而变**（{@code abw:152-153}/{@code :212-213}）：
	 * <ul>
	 *   <li>主世界：{@code aqz.E}（bedrock），{@code bottom_block_metadata = -1} ⇒ 任意 metadata 都匹配；</li>
	 *   <li>地下世界：{@code aqz.mantleOrCore}，{@code bottom_block_metadata = 0} ⇒ 只匹配 mantle；</li>
	 *   <li>下界：{@code aqz.mantleOrCore}，{@code bottom_block_metadata = 1} ⇒ 只匹配 core；</li>
	 *   <li>其它维度：{@code bottom_block = null} ⇒ 恒 false。</li>
	 * </ul>
	 * 端口把 {@code aqz.mantleOrCore} 拆为 {@link MiteBlocks#MANTLE}（meta 0）与 {@link MiteBlocks#CORE}（meta 1）。
	 * 旧实现只判 {@code Blocks.BEDROCK} ⇒ 地下世界贴地幔的传送门永远不判「贴底」，
	 * 于是 {@link #portalType} 落下 {@code return 0}（回主世界）而非 canonical 的 {@code 2}（通往下界）。
	 */
	private static boolean isBottomBlock(Level level, int x, int y, int z) {
		BlockState state = level.getBlockState(new BlockPos(x, y, z));

		if (level.dimension() == Level.OVERWORLD) {
			return state.is(Blocks.BEDROCK);
		}

		if (level.dimension() == MitePortalContract.UNDERWORLD_KEY) {
			// abw:152 bottom_block_metadata = 0 ⇒ mantleOrCore metadata 0（mantle）。
			return state.is(MiteBlocks.MANTLE);
		}

		if (level.dimension() == Level.NETHER) {
			// abw:153 bottom_block_metadata = 1 ⇒ mantleOrCore metadata 1（core）。
			return state.is(MiteBlocks.CORE);
		}

		return false;
	}

	/** R196 {@code aps world.h(x,y,z)}：符文石取符文（0..15），传送门取 destination 位，其余 0。 */
	public static MitePortalContract.FrameWorld frame(Level level) {
		return new MitePortalContract.FrameWorld() {
			@Override
			public boolean portal(int x, int y, int z) {
				return level.getBlockState(new BlockPos(x, y, z)).is(MiteBlocks.PORTAL);
			}

			@Override
			public int metadata(int x, int y, int z) {
				BlockState state = level.getBlockState(new BlockPos(x, y, z));

				if (state.getBlock() instanceof MiteRunestoneBlock) {
					return state.getValue(MiteRunestoneBlock.RUNE);
				}

				if (state.is(MiteBlocks.PORTAL)) {
					return state.getValue(MitePortalBlock.DESTINATION);
				}

				return 0;
			}

			@Override
			public net.minecraft.world.level.block.Block block(int x, int y, int z) {
				return level.getBlockState(new BlockPos(x, y, z)).getBlock();
			}
		};
	}
}
