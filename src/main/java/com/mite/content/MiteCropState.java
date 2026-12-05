package com.mite.content;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Functional adapter for BlockCropsDead and its root-crop subclasses. */
public final class MiteCropState {
	public static final BooleanProperty DEAD = BooleanProperty.create("mite_dead");
	public static final BooleanProperty BLIGHTED = BooleanProperty.create("mite_blighted");
	private MiteCropState() {}
	public static boolean isDead(BlockState state) {
		return state.getBlock() instanceof MiteDeadCropBlock || state.hasProperty(DEAD) && state.getValue(DEAD);
	}
	/** anr.getDeadCropBlockId preserves age and clears blight on conversion. */
	public static BlockState deadState(BlockState state) {
		net.minecraft.world.level.block.Block dead = state.is(MiteBlocks.ONIONS) ? MiteBlocks.ONIONS_DEAD
				: state.is(net.minecraft.world.level.block.Blocks.WHEAT) ? MiteBlocks.WHEAT_DEAD
				: state.is(net.minecraft.world.level.block.Blocks.CARROTS) ? MiteBlocks.CARROTS_DEAD
				: state.is(net.minecraft.world.level.block.Blocks.POTATOES) ? MiteBlocks.POTATOES_DEAD : null;
		if (dead != null) {
			return dead.defaultBlockState()
					.setValue(net.minecraft.world.level.block.CropBlock.AGE,
							state.getValue(net.minecraft.world.level.block.CropBlock.AGE));
		}
		return state.setValue(DEAD, true).setValue(BLIGHTED, false);
	}
	public static boolean isBlighted(BlockState state) {
		return state.hasProperty(BLIGHTED) && state.getValue(BLIGHTED);
	}
	/** anr compares independent live/dead block IDs; a dead crop is not a live neighbor. */
	public static boolean isLiveType(BlockState state, net.minecraft.world.level.block.Block type) {
		return state.is(type) && !isDead(state);
	}
	public static BlockState migrate(net.minecraft.server.level.ServerLevel level,
			net.minecraft.core.BlockPos pos, BlockState state) {
		return migrate(level, null, pos, state);
	}
	/**
	 * Chunk-load variant. The chunk-load callback runs on the server main thread inside
	 * {@code ChunkStatusTasks.full}; calling {@link net.minecraft.world.level.Level#setBlock}
	 * there re-enters {@code ServerChunkCache.getChunk} and blocks forever waiting for the
	 * very future it is executing (world stuck at "loading terrain"). The chunk instance is
	 * already available, so write through it instead of the level.
	 */
	public static BlockState migrate(net.minecraft.server.level.ServerLevel level,
			net.minecraft.world.level.chunk.LevelChunk chunk,
			net.minecraft.core.BlockPos pos, BlockState state) {
		if (state.hasProperty(DEAD) && state.getValue(DEAD)
				&& !(state.getBlock() instanceof MiteDeadCropBlock)) {
			BlockState migrated = deadState(state);
			if (migrated.getBlock() != state.getBlock()) {
				apply(level, chunk, pos, migrated);
				state = migrated;
				MiteCropBlight legacy = level.getDataStorage().get(MiteCropBlight.TYPE);
				if (legacy != null && legacy.isBlighted(pos)) legacy.setBlighted(pos, false);
			}
		}
		if (!state.hasProperty(BLIGHTED)) return state;
		MiteCropBlight legacy = level.getDataStorage().get(MiteCropBlight.TYPE);
		if (legacy != null && legacy.isBlighted(pos)) {
			state = state.setValue(BLIGHTED, !isDead(state));
			apply(level, chunk, pos, state);
			legacy.setBlighted(pos, false);
		}
		return state;
	}
	private static void apply(net.minecraft.server.level.ServerLevel level,
			net.minecraft.world.level.chunk.LevelChunk chunk,
			net.minecraft.core.BlockPos pos, BlockState state) {
		if (chunk != null) {
			chunk.setBlockState(pos, state, 2);
		} else {
			level.setBlock(pos, state, 2);
		}
	}
	/** Compatibility conversion for previously saved mite_dead states; consumes no gameplay RNG. */
	public static void migrateChunk(net.minecraft.server.level.ServerLevel level,
			net.minecraft.world.level.chunk.LevelChunk chunk) {
		var sections = chunk.getSections();
		int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
		for (int index = 0; index < sections.length; index++) {
			var section = sections[index];
			if (!section.maybeHas(MiteCropState::isLegacyDead)) continue;
			int minY = chunk.getSectionYFromSectionIndex(index) << 4;
			for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
				BlockState state = section.getBlockState(x, y, z);
				if (isLegacyDead(state)) migrate(level, chunk,
						new net.minecraft.core.BlockPos(minX + x, minY + y, minZ + z), state);
			}
		}
	}
	private static boolean isLegacyDead(BlockState state) {
		return state.hasProperty(DEAD) && state.getValue(DEAD)
				&& (state.is(net.minecraft.world.level.block.Blocks.WHEAT)
				|| state.is(net.minecraft.world.level.block.Blocks.CARROTS)
				|| state.is(net.minecraft.world.level.block.Blocks.POTATOES) || state.is(MiteBlocks.ONIONS));
	}
}
