package com.mite.content;

import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;

/** acu.a:104-125: one biome decorator, continuing the ore/sediment Random. */
public final class MiteNaturalTrees {
	private static final MiteBigOakTree.NaturalState[] BIG_OAKS = new MiteBigOakTree.NaturalState[256];

	static {
		// acq:52-59: each biome owns one reusable aew P, including the default
		// a(Random) selector and the temporarily height-limited plains branch.
		for (int id = 0; id < BIG_OAKS.length; id++) BIG_OAKS[id] = new MiteBigOakTree.NaturalState();
	}

	private MiteNaturalTrees() { }

	public static void decorate(WorldGenLevel level, Random random, int originX, int originZ) {
		decorate(level, random, originX, originZ, false);
	}

	/**
	 * canonical {@code acu.a:104-126} 树木段 + {@code acq.a:230-232} 主世界追加 + 各群系覆写，
	 * 与矿脉/沉积共用同一个 Random（不可重新播种）。
	 *
	 * <p>{@code underworld=true}（canonical {@code BiomeGenUnderworld.a} → {@code super.a}）：群系恒为
	 * {@code acq.underworld}(26)；地下世界区块不携带 {@code MiteBiomeColumns} ⇒ 不走列群系采样；
	 * 且不执行主世界独有的蠹虫石追加（{@code acq.a:230-232} 的 {@code isOverworld()} 门）。
	 */
	public static void decorate(WorldGenLevel level, Random random, int originX, int originZ, boolean underworld) {
		MiteLeafDecay.beginDecoration();
		try {
			decorateScoped(level, random, originX, originZ, underworld);
		} finally {
			MiteLeafDecay.endDecoration();
		}
	}

	private static void decorateScoped(WorldGenLevel level, Random random, int originX, int originZ, boolean underworld) {
		MiteLakeWorldAdapter world = new MiteLakeWorldAdapter(level);
		int biome;
		if (underworld) {
			biome = MiteBiomeSampler.UNDERWORLD;
		} else {
			Integer canonical = world.canonicalBiomeId(originX + 16, originZ + 16); // aet:455
			if (canonical == null) return; // missing persisted R196 column: do not substitute a modern biome
			biome = canonical;
		}
		int attempts = switch (biome) {
			case MiteBiomeSampler.FOREST, MiteBiomeSampler.FOREST_HILLS,
					MiteBiomeSampler.TAIGA, MiteBiomeSampler.TAIGA_HILLS -> 10;
			case MiteBiomeSampler.JUNGLE, MiteBiomeSampler.JUNGLE_HILLS -> 50; // adc:6 this.I.z = 50
			case MiteBiomeSampler.SWAMPLAND -> 2;
			case MiteBiomeSampler.PLAINS, MiteBiomeSampler.DESERT,
					MiteBiomeSampler.DESERT_HILLS, MiteBiomeSampler.BEACH -> -999;
			default -> 0;
		};
		// Even with zero baseline trees, acu:104-107 consumes this draw.
		if (random.nextInt(10) == 0) attempts++;
		MiteBigOakTree.NaturalState bigOak = BIG_OAKS[biome];
		// The canonical biome's aew is mutable, and is shared across chunks.
		// Serialization excludes this process-local state; worker scheduling order
		// remains a live-world equivalence boundary.
		synchronized (bigOak) {
			for (int i = 0; i < attempts; i++) {
				int x = originX + random.nextInt(16) + 8;
				int z = originZ + random.nextInt(16) + 8;
				// acu:112 selects the generator BEFORE abw.f(x,z) scans terrain.
				int type = select(biome, random);
				int y = world.getHeight(x, z);
				BlockPos pos = new BlockPos(x, y, z);
				switch (type) {
					case 1 -> bigOak.generate(level, pos, random);
					case 2 -> MiteBirchTree.generateNatural(level, pos, random);
					case 3 -> MiteNaturalSpruce.generate(level, random, x, y, z, true);
					case 4 -> MiteNaturalSpruce.generate(level, random, x, y, z, false);
					case 5 -> MiteNaturalSwampTree.generate(level, random, x, y, z);
					case 6 -> MiteJungleShrub.generate(level, random, x, y, z); // afg(3,0)
					case 7 -> MiteJungleTree.generateNatural(level, pos, random, 10 + random.nextInt(20)); // afo(false,...)
					case 8 -> MiteOakTree.generateNaturalJungle(level, pos, random, 4 + random.nextInt(7)); // aga(false,...,true)
					default -> MiteOakTree.generateNatural(level, pos, random);
				}
			}
			if (biome == MiteBiomeSampler.PLAINS && random.nextInt(400) == 0) {
				int previousHeight = bigOak.height();
				int x = originX + random.nextInt(16) + 8;
				int z = originZ + random.nextInt(16) + 8;
				bigOak.height(10 + random.nextInt(5)); // acu:118-125
				try {
					bigOak.generate(level, new BlockPos(x, world.getHeight(x, z), z), random);
				} finally {
					bigOak.height(previousHeight);
				}
			}
		}
		// acu.a:128-218: biome vegetation features continue after the tree phase.
		MiteBiomeDecorator.decorate(level, random, biome, originX, originZ, underworld);
		// acq.a:230-232 overworld infested-stone (silverfish) veins（仅主世界；BiomeGenUnderworld.a 覆写不进此分支）。
		if (!underworld) silverfishBlocks(level, random, originX, originZ);
		// acx:8-22 ExtremeHills / ExtremeHillsEdge extra emerald ore.
		if (biome == MiteBiomeSampler.EXTREME_HILLS || biome == MiteBiomeSampler.EXTREME_HILLS_EDGE) {
			extremeHillsEmerald(level, random, originX, originZ);
		}
		// acw:15-24 Desert / DesertHills 1/1000 desert well.
		if (biome == MiteBiomeSampler.DESERT || biome == MiteBiomeSampler.DESERT_HILLS) {
			if (random.nextInt(1000) == 0) {
				int x = originX + random.nextInt(16) + 8;
				int z = originZ + random.nextInt(16) + 8;
				desertWell(level, x, world.getHeight(x, z) + 1, z);
			}
		}
		// adc:30-40: after the base decorator, 50 vine features starting at y=64.
		if (biome == MiteBiomeSampler.JUNGLE || biome == MiteBiomeSampler.JUNGLE_HILLS) {
			for (int i = 0; i < 50; i++) {
				int x = originX + random.nextInt(16) + 8;
				int z = originZ + random.nextInt(16) + 8;
				MiteJungleVines.generate(level, random, x, 64, z);
			}
		}
	}

	/** acq.a:201-225: overworld infested-stone veins sized by the 16x16 surface-height sum. */
	private static void silverfishBlocks(WorldGenLevel level, Random random, int originX, int originZ) {
		MiteLakeWorldAdapter height = new MiteLakeWorldAdapter(level);
		int maxHeight = 64, sumHeight = 0;
		for (int dx = 0; dx < 16; dx++) for (int dz = 0; dz < 16; dz++) {
			int h = height.getHeight(originX + dx, originZ + dz);
			if (h > maxHeight) maxHeight = h;
			sumHeight += h;
		}
		int veinSize = Math.max((sumHeight - 8192) / 256 / 8, 2);
		int attempts = veinSize - 1;
		MiteOreWorldAdapter world = new MiteOreWorldAdapter(level);
		var def = new MiteOreGenerator.OreDef(
				net.minecraft.core.registries.BuiltInRegistries.BLOCK.getId(net.minecraft.world.level.block.Blocks.INFESTED_STONE),
				net.minecraft.core.registries.BuiltInRegistries.BLOCK.getId(net.minecraft.world.level.block.Blocks.STONE),
				veinSize, MiteOreGenerator.Kind.SILVERFISH);
		for (int i = 0; i < attempts; i++) {
			int x = originX + random.nextInt(16);
			int y = random.nextInt(maxHeight);
			int z = originZ + random.nextInt(16);
			MiteOreGenerator.placeVein(world, random, def, x, y, z);
		}
	}

	/** acx:8-22: 3 + nextInt(6) single emerald ore blocks replacing stone. */
	private static void extremeHillsEmerald(WorldGenLevel level, Random random, int originX, int originZ) {
		MiteOreWorldAdapter world = new MiteOreWorldAdapter(level);
		int stone = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getId(net.minecraft.world.level.block.Blocks.STONE);
		int emerald = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getId(net.minecraft.world.level.block.Blocks.EMERALD_ORE);
		int count = 3 + random.nextInt(6);
		for (int i = 0; i < count; i++) {
			int x = originX + random.nextInt(16);
			int y = random.nextInt(28) + 4;
			int z = originZ + random.nextInt(16);
			if (world.getBlockId(x, y, z) == stone) world.setBlock(x, y, z, emerald);
		}
	}

	/** afd: desert well on sand. */
	private static void desertWell(WorldGenLevel level, int x, int y, int z) {
		while (level.getBlockState(new BlockPos(x, y, z)).isAir() && y > 2) y--;
		if (!level.getBlockState(new BlockPos(x, y, z)).is(Blocks.SAND)) return;
		for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
			if (level.getBlockState(new BlockPos(x + dx, y - 1, z + dz)).isAir()
					&& level.getBlockState(new BlockPos(x + dx, y - 2, z + dz)).isAir()) return;
		}
		for (int dy = -1; dy <= 0; dy++) for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
			level.setBlock(new BlockPos(x + dx, y + dy, z + dz), Blocks.SANDSTONE.defaultBlockState(), 2);
		}
		for (int[] d : new int[][]{{0, 0}, {-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
			level.setBlock(new BlockPos(x + d[0], y, z + d[1]), Blocks.WATER.defaultBlockState(), 2);
		}
		for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
			if (dx == -2 || dx == 2 || dz == -2 || dz == 2) {
				level.setBlock(new BlockPos(x + dx, y + 1, z + dz), Blocks.SANDSTONE.defaultBlockState(), 2);
			}
		}
		// afd:45-48：四边是 aqz.ap meta 1 = **砂岩半砖**（不是石半砖）。
		for (int[] d : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
			level.setBlock(new BlockPos(x + d[0], y + 1, z + d[1]), Blocks.SANDSTONE_SLAB.defaultBlockState(), 2);
		}
		for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
			level.setBlock(new BlockPos(x + dx, y + 4, z + dz),
					dx == 0 && dz == 0 ? Blocks.SANDSTONE.defaultBlockState() : Blocks.SANDSTONE_SLAB.defaultBlockState(), 2);
		}
		for (int dy = 1; dy <= 3; dy++) {
			level.setBlock(new BlockPos(x - 1, y + dy, z - 1), Blocks.SANDSTONE.defaultBlockState(), 2);
			level.setBlock(new BlockPos(x - 1, y + dy, z + 1), Blocks.SANDSTONE.defaultBlockState(), 2);
			level.setBlock(new BlockPos(x + 1, y + dy, z - 1), Blocks.SANDSTONE.defaultBlockState(), 2);
			level.setBlock(new BlockPos(x + 1, y + dy, z + 1), Blocks.SANDSTONE.defaultBlockState(), 2);
		}
	}

	private static int select(int biome, Random random) {
		return switch (biome) {
			case MiteBiomeSampler.FOREST, MiteBiomeSampler.FOREST_HILLS ->
					random.nextInt(5) == 0 ? 2 : random.nextInt(10) == 0 ? 1 : 0; // acz:14-15
			case MiteBiomeSampler.TAIGA, MiteBiomeSampler.TAIGA_HILLS,
					MiteBiomeSampler.ICE_PLAINS, MiteBiomeSampler.ICE_MOUNTAINS ->
					random.nextInt(3) == 0 ? 3 : 4; // adj:13-14, adb:11-12
			case MiteBiomeSampler.SWAMPLAND -> 5; // adi:17-20; no selection draw
			case MiteBiomeSampler.JUNGLE, MiteBiomeSampler.JUNGLE_HILLS -> {
				// adc:15-22: P (big oak) -> afg(3,0) -> afo(false,10+nextInt(20)) -> aga(false,4+nextInt(7),3,3,true)
				if (random.nextInt(10) == 0) yield 1;
				else if (random.nextInt(2) == 0) yield 6;
				else if (random.nextInt(3) == 0) yield 7;
				else yield 8;
			}
			default -> random.nextInt(10) == 0 ? 1 : 0; // acq:122-124
		};
	}
}
