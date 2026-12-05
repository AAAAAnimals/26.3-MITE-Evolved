package com.mite.content;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * R196 {@code BlockRunestone}（{@code aqz.runestoneMithril} legacy id 247 / {@code aqz.runestoneAdamantium}
 * legacy id 198）：符文块，metadata 0..15 为符文图案，用作 runegate（符文传送门）边框四角。
 *
 * <p>canonical：{@code BlockRunestone.java:1-124}（{@code magic_names} 16 项、{@code isValidMetadata:106-108}
 * 允许 0..15、{@code getNameDisambiguationForReferenceFile:120-123} 以 {@code rune_metal.name} 区分
 * mithril/adamantium）。runegate 判定见 {@code aps.getRunegateType:305-339}：按传送门格范围取四角，四角均为
 * mithril（或 adamantium）符文块则该门为对应金属的 runegate。</p>
 */
public final class MiteRunestoneBlock extends Block {
	/** canonical {@code BlockRunestone.isValidMetadata:106-108}：metadata 0..15 为符文图案（Nul..Sanct）。 */
	public static final IntegerProperty RUNE = IntegerProperty.create("rune", 0, 15);

	private final boolean adamantium;

	public MiteRunestoneBlock(BlockBehaviour.Properties properties, boolean adamantium) {
		super(properties);
		this.adamantium = adamantium;
		this.registerDefaultState(this.stateDefinition.any().setValue(RUNE, 0));
	}

	/** canonical {@code aps.getRunegateType:319-337} 的 adamantium 变体判定。 */
	public boolean isAdamantium() {
		return this.adamantium;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(RUNE);
	}

	/**
	 * R196 {@code BlockRunestone.scheduleUpdatesForNearbyPortalBlocks:28-78}（由 {@code onBlockAdded:80-83} 与
	 * {@code onNeighborBlockChange:85-88} 调用）：检查 **8 个对角邻位**，若为传送门（{@code bj}）则以
	 * {@code world.a(x,y,z,block,1)} **调度该传送门的一次方块刻** —— 传送门的 {@code updateTick}（{@code aps:27-28}）
	 * 会跑 {@code updateType}（{@code aps:536-540}）重算 runegate 位。端口以现代 {@code level.scheduleTick(p, PORTAL, 1)}
	 * 等价（由 {@code MitePortalBlock.tick} → {@code MitePortalGate.updateType} 承接）。
	 */
	private static void scheduleUpdatesForNearbyPortalBlocks(net.minecraft.world.level.Level level,
			net.minecraft.core.BlockPos pos) {
		if (level.isClientSide()) {
			return;
		}

		int[][] offsets = { { -1, 1, 0 }, { 1, 1, 0 }, { -1, -1, 0 }, { 1, -1, 0 },
				{ 0, 1, -1 }, { 0, 1, 1 }, { 0, -1, -1 }, { 0, -1, 1 } };

		for (int[] o : offsets) {
			net.minecraft.core.BlockPos p = pos.offset(o[0], o[1], o[2]);

			if (level.getBlockState(p).is(MiteBlocks.PORTAL)) {
				level.scheduleTick(p, MiteBlocks.PORTAL, 1);
			}
		}
	}

	@Override
	protected void onPlace(BlockState state, net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos,
			BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		scheduleUpdatesForNearbyPortalBlocks(level, pos);
	}

	/** canonical {@code BlockRunestone.l(world,x,y,z,metadata):85-88}（onNeighborBlockChange）。 */
	@Override
	protected void neighborChanged(BlockState state, net.minecraft.world.level.Level level,
			net.minecraft.core.BlockPos pos, Block neighborBlock,
			net.minecraft.world.level.redstone.Orientation orientation, boolean movedByPiston) {
		super.neighborChanged(state, level, pos, neighborBlock, orientation, movedByPiston);
		scheduleUpdatesForNearbyPortalBlocks(level, pos);
	}

	/**
	 * canonical {@code BlockRunestone.a(abw,x,y,z):81-83} / {@code l(...):85-88} 在**方块被移除**时也调度
	 * （{@code adr.java:905-907} 旧方块非空气即回调）。符文石在门框四角，与传送门格是 (1,1,0) **对角**关系、
	 * 无面邻接 ⇒ 若只在 {@code onPlace}/{@code neighborChanged} 调度，拆掉角石后门永远不会降级。
	 */
	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level,
			net.minecraft.core.BlockPos pos, boolean movedByPiston) {
		super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
		scheduleUpdatesForNearbyPortalBlocks(level, pos);
	}
}
