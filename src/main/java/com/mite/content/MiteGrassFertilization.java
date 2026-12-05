package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** aon.fertilize:265-304; modern mapping of R196 tallgrass/flower subtypes. */
public final class MiteGrassFertilization {
	// aon uses yc.f for the walk, and world.s only for multi-flower selection.
	private static final java.util.Random ITEM_RANDOM = MiteR196ItemRandom.RANDOM;
	private MiteGrassFertilization() {}

	public static boolean fertilize(ServerLevel level, BlockPos origin) {
		// aon:251-262: emit before the 128 attempts, one silent particle per air-over-grass.
		for (int dx = -2; dx <= 2; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				for (int dz = -2; dz <= 2; dz++) {
					BlockPos ground = origin.offset(dx, dy, dz);
					if (level.getBlockState(ground).is(Blocks.GRASS_BLOCK) && level.isEmptyBlock(ground.above())) {
						level.levelEvent(2005, ground.above(), 1);
					}
				}
			}
		}
		java.util.Random random = ITEM_RANDOM;
		attempts:
		for (int attempt = 0; attempt < 128; attempt++) {
			BlockPos candidate = origin.above();
			for (int step = 0; step < attempt / 16; step++) {
				candidate = candidate.offset(random.nextInt(3) - 1,
						(random.nextInt(3) - 1) * random.nextInt(3) / 2,
						random.nextInt(3) - 1);
				if (!level.getBlockState(candidate.below()).is(Blocks.GRASS_BLOCK)
						|| level.getBlockState(candidate).isSolidRender()) continue attempts;
			}
			if (!level.isEmptyBlock(candidate) || random.nextInt(2) != 0) continue;

			BlockState result;
			if (random.nextInt(10) != 0) {
				// aon:281-285 -> aqz.ac (the single R196 tall-grass block).  The
				// original does not consume a subtype/random choice here.
				result = Blocks.SHORT_GRASS.defaultBlockState();
			} else if (random.nextInt(3) != 0) {
				result = MiteBlocks.flower("dandelion").defaultBlockState(); // aqz.ai
			} else {
				int subtype = flowerSubtype(level, candidate);
				if (subtype == 2 && random.nextFloat() < 0.8F) subtype = -1;
				if (subtype < 0) continue;
				result = flowerState(subtype);
			}
			if (legalPlant(level, candidate)) level.setBlock(candidate, result, 3);
		}
		return true;
	}

	private static boolean legalPlant(ServerLevel level, BlockPos pos) {
		BlockState below = level.getBlockState(pos.below());
		return (below.is(Blocks.GRASS_BLOCK) || below.is(Blocks.DIRT) || below.is(Blocks.FARMLAND))
				&& (level.canSeeSky(pos) || level.getRawBrightness(pos, 0) >= 8);
	}

	/** BlockFlowerMulti:82-136; biome carriers use MiteBiomeSource's canonical names. */
	private static int flowerSubtype(ServerLevel level, BlockPos pos) {
		int subtype = subtypeForBiome(level, pos);
		if (subtype < 0) return -1;
		while (!legalPlant(level, pos)) subtype = subtypeForBiome(level, pos);
		return subtype;
	}

	private static int subtypeForBiome(ServerLevel level, BlockPos pos) {
		String biome = level.getBiome(pos).unwrapKey().map(key -> key.identifier().getPath()).orElse("");
		RandomSource random = level.getRandom();
		// canonical acq.isJungleBiome:251-253 / isSwampBiome:259-261：用 R196 群系身份，
		// 优先逐列 id（MiteBiomeColumns）；无逐列数据时回退现代群系名（登记近似）。
		int id = MiteAgricultureClimate.biomeId(level, pos);
		if (id >= 0 ? id == MiteBiomeSampler.PLAINS : biome.equals("plains")) {
			if (random.nextInt(2) == 0) return 8;
		}
		boolean swamp = id >= 0 ? MiteBiomeCatalog.isSwamp(id) : biome.equals("swampland") || biome.equals("swamp_river") || biome.equals("swamp");
		boolean jungle = id >= 0 ? MiteBiomeCatalog.isJungle(id) : biome.contains("jungle");
		float temperature = com.mite.content.MiteAgricultureClimate.temperature(level, pos);
		int[] candidates = new int[6];
		int count = 0;
		for (int subtype : new int[]{0, 1, 2, 5, 7, 8}) {
			if (subtype == 2 && !swamp || swamp && subtype != 2) continue;
			if (subtype == 1 && temperature <= 0.8F) continue;
			if ((subtype == 5 || subtype == 7) && temperature < 0.7F) continue;
			if (jungle && subtype == 8) continue;
			candidates[count++] = subtype;
		}
		return count == 0 ? -1 : candidates[random.nextInt(count)];
	}

	private static BlockState flowerState(int subtype) {
		String name = switch (subtype) {
			case 0 -> "rose";
			case 1 -> "orchid";
			case 2 -> "allium";
			case 5 -> "tulip";
			case 7 -> "dahlia";
			default -> "daisy";
		};
		return MiteBlocks.flower(name).defaultBlockState();
	}
}
