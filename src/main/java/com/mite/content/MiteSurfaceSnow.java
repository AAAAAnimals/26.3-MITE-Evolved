package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/** R196 abw.x/z and placeNaturallyOccurringSnow; writes use flags 2. */
public final class MiteSurfaceSnow {
	private MiteSurfaceSnow() { }

	private static boolean coldAndDark(WorldGenLevel level, MiteLakeWorldAdapter world, int x, int y, int z) {
		return y >= 0 && y < 256 && y >= level.getMinY() && y <= level.getMaxY()
				&& world.isFreezing(x, z) && level.getBrightness(LightLayer.BLOCK, new BlockPos(x, y, z)) < 10;
	}

	/** abw.x -> d(...,false): source water, without the shore-only neighbour gate. */
	static boolean canFreeze(WorldGenLevel level, MiteLakeWorldAdapter world, int x, int y, int z) {
		if (!coldAndDark(level, world, x, y, z)) return false;
		var state = level.getBlockState(new BlockPos(x, y, z));
		return state.is(Blocks.WATER) && state.getValue(LiquidBlock.LEVEL) == 0;
	}

	/** abw.y -> d(...,true): ticking freezes only a shore source, unlike world generation. */
	public static boolean canFreezeAtShore(WorldGenLevel level, MiteLakeWorldAdapter world, int x, int y, int z) {
		if (!canFreeze(level, world, x, y, z)) return false;
		BlockPos pos = new BlockPos(x, y, z);
		return !level.getBlockState(pos.west()).is(Blocks.WATER)
				|| !level.getBlockState(pos.east()).is(Blocks.WATER)
				|| !level.getBlockState(pos.north()).is(Blocks.WATER)
				|| !level.getBlockState(pos.south()).is(Blocks.WATER);
	}

	/** abw.z: farmland exception precedes the air/flat support check. */
	public static boolean canSnow(WorldGenLevel level, MiteLakeWorldAdapter world, int x, int y, int z) {
		if (!coldAndDark(level, world, x, y, z)) return false;
		BlockPos pos = new BlockPos(x, y, z);
		var below = level.getBlockState(pos.below());
		var state = level.getBlockState(pos);
		if (below.is(Blocks.FARMLAND) && !state.is(Blocks.PUMPKIN_STEM)
				&& !state.is(Blocks.ATTACHED_PUMPKIN_STEM)) return true;
		return state.isAir() && !below.is(Blocks.ICE)
				&& supportsSnow(level, pos.below(), below);
	}

	private static boolean supportsSnow(WorldGenLevel level, BlockPos pos, BlockState state) {
		// aqz.java:1080-1081 default: a solid standard cube supports every face.
		// Explicit overrides (A-48): snow depth 8 only (arf.java:150-152),
		// bottom slab and closed lower trapdoor expose the top (BlockSlab.java:80-82,
		// ari.java:222-227), upside-down stairs expose the top (aqp.java:371-381).
		// Enchanting table, farmland, top slab, closed upper trapdoor and thin snow
		// only expose the bottom, so they reject snow.
		if (state.isAir()) return false;
		if (state.is(Blocks.SNOW)) return state.getValue(SnowLayerBlock.LAYERS) == 8;
		if (state.is(Blocks.OAK_SLAB) || state.is(Blocks.SPRUCE_SLAB) || state.is(Blocks.BIRCH_SLAB)
				|| state.is(Blocks.JUNGLE_SLAB) || state.is(Blocks.STONE_SLAB) || state.is(Blocks.SANDSTONE_SLAB)
				|| state.is(Blocks.COBBLESTONE_SLAB) || state.is(Blocks.BRICK_SLAB) || state.is(Blocks.STONE_BRICK_SLAB)
				|| state.is(Blocks.QUARTZ_SLAB) || state.is(Blocks.NETHER_BRICK_SLAB)) {
			return state.getValue(SlabBlock.TYPE) == SlabType.BOTTOM;
		}
		if (state.getBlock() instanceof TrapDoorBlock) {
			return !state.getValue(TrapDoorBlock.OPEN) && state.getValue(TrapDoorBlock.HALF) == Half.BOTTOM;
		}
		if (state.getBlock() instanceof StairBlock) {
			return state.getValue(StairBlock.HALF) == Half.TOP;
		}
		return state.isSolidRender();
	}

	/** abw:3560-3579, invoked after natural tree placement. */
	public static void coverTree(WorldGenLevel level, int minX, int minZ, int maxX, int maxZ) {
		var world = new MiteLakeWorldAdapter(level);
		if (!(world.isFreezing(minX, minZ) || world.isFreezing(minX, maxZ)
				|| world.isFreezing(maxX, minZ) || world.isFreezing(maxX, maxZ))) return;
		for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) {
			int y = world.getHeight(x, z);
			if (canSnow(level, world, x, y, z)
					&& level.setBlock(new BlockPos(x, y, z), Blocks.SNOW.defaultBlockState(), 2)) {
				while (--y > 62) {
					BlockPos pos = new BlockPos(x, y, z);
					if (level.getBlockState(pos).is(Blocks.SNOW)) {
						level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
						break;
					}
				}
			}
		}
	}

	/** aet:507-525, after biome decoration; no random consumption. */
	public static void finishChunk(WorldGenLevel level, int chunkX, int chunkZ) {
		var world = new MiteLakeWorldAdapter(level);
		int baseX = chunkX * 16 + 8, baseZ = chunkZ * 16 + 8;
		for (int dx = 0; dx < 16; dx++) for (int dz = 0; dz < 16; dz++) {
			int x = baseX + dx, z = baseZ + dz;
			int y = world.getHeight(x, z);
			if (canFreeze(level, world, x, y - 1, z))
				level.setBlock(new BlockPos(x, y - 1, z), Blocks.ICE.defaultBlockState(), 2);
			if (y > 63 && level.getBlockState(new BlockPos(x, 63, z)).isAir()
					&& canFreeze(level, world, x, 62, z))
				level.setBlock(new BlockPos(x, 62, z), Blocks.ICE.defaultBlockState(), 2);
			if (canSnow(level, world, x, y, z))
				level.setBlock(new BlockPos(x, y, z), Blocks.SNOW.defaultBlockState(), 2);
		}
	}
}
